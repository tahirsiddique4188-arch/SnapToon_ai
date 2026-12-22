package com.SnapToonAI.tahir.ui

import android.app.Application
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.SnapToonAI.tahir.data.SettingsRepository
import com.SnapToonAI.tahir.engine.VideoExportEngine
import com.SnapToonAI.tahir.model.CartoonProject
import com.SnapToonAI.tahir.model.CreationMode
import com.SnapToonAI.tahir.model.OtaReleaseInfo
import com.SnapToonAI.tahir.model.VideoFormat
import com.SnapToonAI.tahir.network.GeminiStoryClient
import com.SnapToonAI.tahir.network.GeminiTtsClient
import com.SnapToonAI.tahir.update.OtaUpdateManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

enum class AppScreen {
    HOME,
    CREATOR,
    SCENE_EDITOR,
    EXPORT,
    SETTINGS
}

data class StudioUiState(
    val screen: AppScreen = AppScreen.HOME,
    val selectedFormat: VideoFormat = VideoFormat.SHORTS,
    val creationMode: CreationMode = CreationMode.STORY_TO_CARTOON,
    val recentProjects: List<CartoonProject> = emptyList(),
    val activeProject: CartoonProject? = null,
    val isBusy: Boolean = false,
    val statusMessage: String = "",
    val errorMessage: String? = null,
    val exportProgress: Float = 0f,
    val exportedVideoFile: File? = null,
    val apiKey: String = "",
    val storyModel: String = "gemini-2.5-flash",
    val ttsModel: String = "gemini-3.8-flash-tts",
    val availableUpdate: OtaReleaseInfo? = null,
    val isDownloadingUpdate: Boolean = false,
    val updateProgress: Float = 0f
)

class SnapToonViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = SettingsRepository(application)
    private val storyClient = GeminiStoryClient(application)
    private val ttsClient = GeminiTtsClient(application)
    private val exportEngine = VideoExportEngine(application)
    val otaManager = OtaUpdateManager(application)

    private val _state = MutableStateFlow(
        StudioUiState(
            recentProjects = repo.loadProjects(),
            apiKey = repo.getApiKey(),
            storyModel = repo.getStoryModel(),
            ttsModel = repo.getTtsModel()
        )
    )
    val state: StateFlow<StudioUiState> = _state.asStateFlow()

    init {
        checkOtaSilently()
    }

    fun navigate(screen: AppScreen) {
        _state.value = _state.value.copy(screen = screen, errorMessage = null)
    }

    fun openCreator(mode: CreationMode) {
        _state.value = _state.value.copy(
            creationMode = mode,
            screen = AppScreen.CREATOR,
            errorMessage = null
        )
    }

    fun setFormat(format: VideoFormat) {
        val updatedActive = _state.value.activeProject?.copy(format = format)
        if (updatedActive != null) repo.saveProject(updatedActive)
        _state.value = _state.value.copy(
            selectedFormat = format,
            activeProject = updatedActive,
            recentProjects = repo.loadProjects()
        )
    }

    fun openProject(project: CartoonProject) {
        _state.value = _state.value.copy(
            activeProject = project,
            selectedFormat = project.format,
            screen = AppScreen.SCENE_EDITOR,
            errorMessage = null
        )
    }

    fun saveSettings(apiKey: String, storyModel: String, ttsModel: String) {
        repo.saveApiKey(apiKey)
        repo.saveStoryModel(storyModel)
        repo.saveTtsModel(ttsModel)
        _state.value = _state.value.copy(
            apiKey = apiKey.trim(),
            storyModel = storyModel.trim(),
            ttsModel = ttsModel.trim(),
            statusMessage = "Settings saved",
            errorMessage = null
        )
    }

    fun generateProject(
        prompt: String,
        language: String,
        sceneCount: Int,
        imageUris: List<String>
    ) {
        viewModelScope.launch {
            _state.value = _state.value.copy(
                isBusy = true,
                statusMessage = "Generating cartoon story and scenes with Gemini...",
                errorMessage = null
            )
            val result = storyClient.generateCartoonScript(
                apiKey = _state.value.apiKey,
                model = _state.value.storyModel,
                storyPrompt = prompt,
                language = language,
                format = _state.value.selectedFormat,
                sceneCount = sceneCount,
                uploadedImageUris = imageUris
            )
            result.onSuccess { project ->
                repo.saveProject(project)
                _state.value = _state.value.copy(
                    isBusy = false,
                    activeProject = project,
                    recentProjects = repo.loadProjects(),
                    screen = AppScreen.SCENE_EDITOR,
                    statusMessage = ""
                )
            }.onFailure { err ->
                _state.value = _state.value.copy(
                    isBusy = false,
                    errorMessage = err.message ?: "Failed to generate cartoon script."
                )
            }
        }
    }

    fun updateCharacterVoice(charId: String, newVoice: String, newStyle: String) {
        val proj = _state.value.activeProject ?: return
        val updated = proj.copy(
            characters = proj.characters.map {
                if (it.id == charId) it.copy(voiceName = newVoice, voiceStyle = newStyle) else it
            }
        )
        repo.saveProject(updated)
        _state.value = _state.value.copy(activeProject = updated, recentProjects = repo.loadProjects())
    }

    fun updateSceneBackground(sceneNum: Int, background: String, motion: String, particles: String) {
        val proj = _state.value.activeProject ?: return
        val updated = proj.copy(
            scenes = proj.scenes.map {
                if (it.sceneNumber == sceneNum) {
                    it.copy(backgroundType = background, cameraMotion = motion, particleEffect = particles)
                } else it
            }
        )
        repo.saveProject(updated)
        _state.value = _state.value.copy(activeProject = updated, recentProjects = repo.loadProjects())
    }

    fun createCartoonAndExport() {
        val proj = _state.value.activeProject ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(
                screen = AppScreen.EXPORT,
                isBusy = true,
                exportProgress = 0.02f,
                exportedVideoFile = null,
                statusMessage = "Generating Gemini 3.8 acting voices...",
                errorMessage = null
            )

            // Step 1: Synthesize all dialogue lines with Gemini 3.8 TTS
            val totalLines = proj.scenes.sumOf { it.lines.size }.coerceAtLeast(1)
            var doneLines = 0
            val updatedScenes = proj.scenes.map { scene ->
                val updatedLines = scene.lines.map { line ->
                    val speaker = proj.characters.firstOrNull { it.id == line.speakerId }
                    val voiceName = speaker?.voiceName ?: "Kore"
                    val style = "${speaker?.voiceStyle ?: "Expressive"}. ${line.actingDirection}"

                    _state.value = _state.value.copy(
                        statusMessage = "Voice ${doneLines + 1}/$totalLines (${speaker?.name ?: "Cast"} - $voiceName)...",
                        exportProgress = 0.02f + 0.30f * (doneLines.toFloat() / totalLines)
                    )

                    val clipResult = ttsClient.synthesizeLine(
                        apiKey = _state.value.apiKey,
                        ttsModel = _state.value.ttsModel,
                        projectId = proj.id,
                        lineId = line.id,
                        text = line.text,
                        voiceName = voiceName,
                        actingStyle = style
                    )
                    doneLines++

                    val clip = clipResult.getOrNull()
                    if (clip != null) {
                        line.copy(audioFilePath = clip.wavFile.absolutePath, durationMs = clip.durationMs)
                    } else {
                        line
                    }
                }
                scene.copy(lines = updatedLines)
            }

            val voicedProject = proj.copy(scenes = updatedScenes)
            repo.saveProject(voicedProject)
            _state.value = _state.value.copy(activeProject = voicedProject, recentProjects = repo.loadProjects())

            // Step 2: Hardware 1080x1920 (Shorts) or 1920x1080 (Long) MP4 Export
            val exportRes = exportEngine.exportProjectToMp4(voicedProject) { pct, msg ->
                _state.value = _state.value.copy(
                    exportProgress = 0.32f + pct * 0.68f,
                    statusMessage = msg
                )
            }

            exportRes.onSuccess { mp4File ->
                val finalProj = voicedProject.copy(lastExportedPath = mp4File.absolutePath)
                repo.saveProject(finalProj)
                _state.value = _state.value.copy(
                    isBusy = false,
                    exportProgress = 1f,
                    activeProject = finalProj,
                    recentProjects = repo.loadProjects(),
                    exportedVideoFile = mp4File,
                    statusMessage = "Saved to Movies/SnapToonAI (${voicedProject.format.width}x${voicedProject.format.height} MP4)"
                )
            }.onFailure { err ->
                _state.value = _state.value.copy(
                    isBusy = false,
                    errorMessage = err.message ?: "Video export failed."
                )
            }
        }
    }

    fun shareExportedVideo() {
        val file = _state.value.exportedVideoFile ?: return
        val ctx = getApplication<Application>()
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(Intent.createChooser(intent, "Share SnapToon Video").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun checkOtaSilently(manual: Boolean = false) {
        viewModelScope.launch {
            if (manual) {
                _state.value = _state.value.copy(statusMessage = "Checking GitHub Releases...")
            }
            val rel = otaManager.checkForUpdate()
            _state.value = _state.value.copy(
                availableUpdate = rel,
                statusMessage = if (manual && rel == null) "You are on the latest version." else ""
            )
        }
    }

    fun dismissUpdateDialog() {
        _state.value = _state.value.copy(availableUpdate = null)
    }

    fun startOtaInstall() {
        val release = _state.value.availableUpdate ?: return
        if (!otaManager.canInstallPackages()) {
            otaManager.openUnknownAppsPermissionSettings()
            _state.value = _state.value.copy(
                statusMessage = "Enable 'Allow from this source' and tap Update Now again."
            )
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(isDownloadingUpdate = true, updateProgress = 0f)
            val res = otaManager.downloadAndInstallApk(release) { p ->
                _state.value = _state.value.copy(updateProgress = p)
            }
            res.onSuccess {
                _state.value = _state.value.copy(isDownloadingUpdate = false)
            }.onFailure { err ->
                _state.value = _state.value.copy(
                    isDownloadingUpdate = false,
                    errorMessage = err.message ?: "OTA download failed."
                )
            }
        }
    }
}
