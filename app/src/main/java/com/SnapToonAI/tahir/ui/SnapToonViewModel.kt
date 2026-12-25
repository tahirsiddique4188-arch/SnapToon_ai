package com.SnapToonAI.tahir.ui

import android.app.Application
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.SnapToonAI.tahir.data.SettingsRepository
import com.SnapToonAI.tahir.engine.VideoExportEngine
import com.SnapToonAI.tahir.model.CartoonProject
import com.SnapToonAI.tahir.model.DialogueLine
import com.SnapToonAI.tahir.model.OtaReleaseInfo
import com.SnapToonAI.tahir.model.VideoFormat
import com.SnapToonAI.tahir.model.VideoStyleMode
import com.SnapToonAI.tahir.network.DirectorStoryClient
import com.SnapToonAI.tahir.network.GeminiStoryClient
import com.SnapToonAI.tahir.network.GeminiTtsClient
import com.SnapToonAI.tahir.network.GeneratedVoiceClip
import com.SnapToonAI.tahir.network.OfflineAndroidTtsFallback
import com.SnapToonAI.tahir.network.OmniVoiceClient
import com.SnapToonAI.tahir.update.OtaUpdateManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

enum class AppScreen {
    HOME,
    CREATOR,
    STUDIO_EDITOR,
    EXPORT,
    SETTINGS
}

data class StudioUiState(
    val screen: AppScreen = AppScreen.HOME,
    val selectedFormat: VideoFormat = VideoFormat.SHORTS,
    val selectedMode: VideoStyleMode = VideoStyleMode.CARTOON_2D,
    val recentProjects: List<CartoonProject> = emptyList(),
    val activeProject: CartoonProject? = null,
    val draftStoryText: String = "",
    val isBusy: Boolean = false,
    val pipelineStep: Int = 0, // 0=Plan, 1=Frames, 2=Voice, 3=Ready
    val stageRevision: Int = 0,
    val revealedSceneCount: Int = 0,
    val estimatedFrames: Int = 0,
    val estimatedSeconds: Int = 0,
    val activeDirectorLabel: String = "Groq",
    val statusMessage: String = "",
    val errorMessage: String? = null,
    val exportProgress: Float = 0f,
    val exportedVideoFile: File? = null,
    // Dual-Engine settings
    val apiKey: String = "", // Gemini API Key (strictly for Voice/TTS, fallback for Story if Director key blank)
    val storyModel: String = "gemini-3.5-flash-lite",
    val ttsModel: String = "gemini-3.8-flash-tts",
    val directorProvider: String = "groq",
    val directorBaseUrl: String = SettingsRepository.PRESET_GROQ_URL,
    val directorApiKey: String = "",
    val directorModel: String = SettingsRepository.PRESET_GROQ_MODEL,
    val omniVoiceUrl: String = "",
    val voiceWarning: String? = null,
    // OTA
    val availableUpdate: OtaReleaseInfo? = null,
    val isDownloadingUpdate: Boolean = false,
    val updateProgress: Float = 0f
)

class SnapToonViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = SettingsRepository(application)
    private val directorClient = DirectorStoryClient(application)
    private val geminiStoryFallback = GeminiStoryClient(application)
    private val ttsClient = GeminiTtsClient(application)
    private val omniVoiceClient = OmniVoiceClient(application)
    private val offlineTts = OfflineAndroidTtsFallback(application)
    private val exportEngine = VideoExportEngine(application)
    val otaManager = OtaUpdateManager(application)

    private val _state = MutableStateFlow(
        StudioUiState(
            recentProjects = repo.loadProjects(),
            apiKey = repo.getApiKey(),
            storyModel = repo.getStoryModel(),
            ttsModel = repo.getTtsModel(),
            directorProvider = repo.getDirectorProvider(),
            directorBaseUrl = repo.getDirectorBaseUrl(),
            directorApiKey = repo.getDirectorApiKey(),
            directorModel = repo.getDirectorModel(),
            omniVoiceUrl = repo.getOmniVoiceUrl(),
            activeDirectorLabel = if (repo.getDirectorApiKey().isNotBlank()) repo.getDirectorProvider().uppercase() else "GEMINI"
        )
    )
    val state: StateFlow<StudioUiState> = _state.asStateFlow()

    init {
        checkOtaSilently()
    }

    fun navigate(screen: AppScreen) {
        _state.value = _state.value.copy(screen = screen, errorMessage = null)
    }

    fun openCreator(mode: VideoStyleMode) {
        _state.value = _state.value.copy(
            selectedMode = mode,
            screen = AppScreen.CREATOR,
            errorMessage = null
        )
    }

    fun updateDraftStory(text: String) {
        _state.value = _state.value.copy(draftStoryText = text)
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
        val estSec = (project.scenes.sumOf { sc -> sc.lines.sumOf { it.durationMs }.coerceAtLeast(3000L) } / 1000L).toInt()
        _state.value = _state.value.copy(
            activeProject = project,
            selectedFormat = project.format,
            selectedMode = project.mode,
            revealedSceneCount = project.scenes.size,
            estimatedSeconds = estSec,
            estimatedFrames = estSec * 24,
            pipelineStep = 2,
            screen = AppScreen.STUDIO_EDITOR,
            errorMessage = null
        )
    }

    fun saveSettings(
        apiKey: String,
        ttsModel: String,
        directorProvider: String,
        directorBaseUrl: String,
        directorApiKey: String,
        directorModel: String,
        omniVoiceUrl: String
    ) {
        repo.saveApiKey(apiKey)
        repo.saveTtsModel(ttsModel)
        repo.saveDirectorProvider(directorProvider)
        repo.saveDirectorBaseUrl(directorBaseUrl)
        repo.saveDirectorApiKey(directorApiKey)
        repo.saveDirectorModel(directorModel)
        repo.saveOmniVoiceUrl(omniVoiceUrl)
        val label = if (directorApiKey.trim().isNotBlank()) directorProvider.trim().uppercase() else "GEMINI"
        _state.value = _state.value.copy(
            apiKey = apiKey.trim(),
            ttsModel = ttsModel.trim(),
            directorProvider = directorProvider.trim().lowercase(),
            directorBaseUrl = directorBaseUrl.trim().trimEnd('/'),
            directorApiKey = directorApiKey.trim(),
            directorModel = directorModel.trim(),
            omniVoiceUrl = omniVoiceUrl.trim(),
            activeDirectorLabel = label,
            statusMessage = "Settings saved ($label for Design · Gemini for Voice)",
            errorMessage = null
        )
    }

    fun playVideoPath(path: String) {
        val file = File(path)
        if (!file.exists()) {
            _state.value = _state.value.copy(errorMessage = "Video file not found on device.")
            return
        }
        val ctx = getApplication<Application>()
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/mp4")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
    }

    fun shareVideoFile(file: File) {
        val ctx = getApplication<Application>()
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(Intent.createChooser(intent, "Share SnapToon Video").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    private suspend fun runDirector(
        prompt: String,
        language: String,
        imageUris: List<String>
    ): Result<CartoonProject> {
        val st = _state.value
        return if (st.directorApiKey.isNotBlank()) {
            directorClient.autoDirectCartoon(
                baseUrl = st.directorBaseUrl,
                apiKey = st.directorApiKey,
                model = st.directorModel,
                storyPrompt = prompt,
                language = language,
                format = st.selectedFormat,
                mode = st.selectedMode,
                uploadedImageUris = imageUris
            )
        } else {
            geminiStoryFallback.autoDirectCartoon(
                apiKey = st.apiKey,
                model = st.storyModel,
                storyPrompt = prompt,
                language = language,
                format = st.selectedFormat,
                mode = st.selectedMode,
                uploadedImageUris = imageUris
            )
        }
    }

    fun aiExpandStory(idea: String, language: String) {
        viewModelScope.launch {
            val st = _state.value
            val useDirector = st.directorApiKey.isNotBlank()
            val label = if (useDirector) st.directorProvider.uppercase() else "Gemini"
            _state.value = _state.value.copy(
                isBusy = true,
                statusMessage = "Writing full $language story with $label...",
                errorMessage = null
            )
            val res = if (useDirector) {
                directorClient.writeStoryFromIdea(
                    baseUrl = st.directorBaseUrl,
                    apiKey = st.directorApiKey,
                    model = st.directorModel,
                    idea = idea,
                    language = language,
                    format = st.selectedFormat
                )
            } else {
                geminiStoryFallback.writeStoryFromIdea(
                    apiKey = st.apiKey,
                    model = st.storyModel,
                    idea = idea,
                    language = language,
                    format = st.selectedFormat
                )
            }
            res.onSuccess { fullStory ->
                _state.value = _state.value.copy(
                    isBusy = false,
                    draftStoryText = fullStory,
                    statusMessage = "Story ready! Tap Create Full Video."
                )
            }.onFailure { err ->
                _state.value = _state.value.copy(
                    isBusy = false,
                    errorMessage = err.message ?: "Failed to write story."
                )
            }
        }
    }

    fun autoDirectProject(prompt: String, language: String, imageUris: List<String>) {
        viewModelScope.launch {
            val label = _state.value.activeDirectorLabel
            _state.value = _state.value.copy(
                isBusy = true,
                pipelineStep = 0,
                statusMessage = "$label designing scenes, characters & $language script...",
                errorMessage = null
            )
            val result = runDirector(prompt, language, imageUris)
            result.onSuccess { project ->
                repo.saveProject(project)
                val estSec = (project.scenes.sumOf { sc -> sc.lines.sumOf { it.durationMs }.coerceAtLeast(3000L) } / 1000L).toInt()
                _state.value = _state.value.copy(
                    isBusy = false,
                    pipelineStep = 2,
                    activeProject = project,
                    revealedSceneCount = project.scenes.size,
                    estimatedSeconds = estSec,
                    estimatedFrames = estSec * 24,
                    recentProjects = repo.loadProjects(),
                    screen = AppScreen.STUDIO_EDITOR,
                    statusMessage = ""
                )
            }.onFailure { err ->
                _state.value = _state.value.copy(
                    isBusy = false,
                    errorMessage = err.message ?: "Auto-Director failed."
                )
            }
        }
    }

    // NEW v2.6.0: One-Tap Live Frame-by-Frame Studio!
    // Plan scenes & frames -> reveal mini live WebView frames -> synthesize voices -> render MP4 -> auto-play!
    fun createFullVideoNow(prompt: String, language: String, imageUris: List<String>) {
        viewModelScope.launch {
            val label = _state.value.activeDirectorLabel
            _state.value = _state.value.copy(
                screen = AppScreen.EXPORT,
                isBusy = true,
                pipelineStep = 0,
                revealedSceneCount = 0,
                estimatedFrames = 0,
                estimatedSeconds = 0,
                exportProgress = 0.04f,
                exportedVideoFile = null,
                voiceWarning = null,
                errorMessage = null,
                statusMessage = "Step 1/4: $label planning scenes, frames & cast..."
            )

            val dirRes = runDirector(prompt, language, imageUris)
            val project = dirRes.getOrElse { err ->
                _state.value = _state.value.copy(
                    isBusy = false,
                    errorMessage = err.message ?: "Auto-Director failed."
                )
                return@launch
            }

            repo.saveProject(project)
            val estSec = (project.scenes.sumOf { sc -> sc.lines.sumOf { it.durationMs }.coerceAtLeast(3000L) } / 1000L).toInt().coerceAtLeast(4)
            val estFrames = estSec * 24

            _state.value = _state.value.copy(
                activeProject = project,
                recentProjects = repo.loadProjects(),
                estimatedSeconds = estSec,
                estimatedFrames = estFrames,
                pipelineStep = 1,
                exportProgress = 0.12f,
                statusMessage = "Step 2/4: Generating ${project.scenes.size} scenes (~$estFrames frames)..."
            )

            // Sequentially reveal live mini WebView storyboard frames on screen!
            for (i in 1..project.scenes.size) {
                _state.value = _state.value.copy(
                    revealedSceneCount = i,
                    exportProgress = 0.12f + 0.12f * (i.toFloat() / project.scenes.size.coerceAtLeast(1)),
                    statusMessage = "Frame ${i}/${project.scenes.size}: ${project.scenes[i - 1].title}"
                )
                delay(320L)
            }

            // Continue immediately into Voice Synthesis + Final MP4 Render & Auto-Play!
            synthesizeAndRenderProject(project, startProgress = 0.25f)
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
        _state.value = _state.value.copy(
            activeProject = updated,
            recentProjects = repo.loadProjects(),
            stageRevision = _state.value.stageRevision + 1
        )
    }

    fun updateCharacterComponent(
        charId: String,
        species: String,
        ageGroup: String,
        hairStyle: String,
        outfit: String,
        hatType: String,
        handProp: String,
        pose: String
    ) {
        val proj = _state.value.activeProject ?: return
        val updated = proj.copy(
            characters = proj.characters.map {
                if (it.id == charId) it.copy(
                    species = species,
                    ageGroup = ageGroup,
                    hairStyle = hairStyle,
                    outfit = outfit,
                    hatType = hatType,
                    handProp = handProp,
                    pose = pose
                ) else it
            }
        )
        repo.saveProject(updated)
        _state.value = _state.value.copy(
            activeProject = updated,
            recentProjects = repo.loadProjects(),
            stageRevision = _state.value.stageRevision + 1
        )
    }

    fun updateDialogueLine(sceneIdx: Int, lineId: String, newText: String, newSpeakerId: String, newEmotion: String) {
        val proj = _state.value.activeProject ?: return
        val updatedScenes = proj.scenes.mapIndexed { idx, sc ->
            if (idx != sceneIdx) sc else sc.copy(
                lines = sc.lines.map { ln ->
                    if (ln.id == lineId) ln.copy(
                        text = newText,
                        speakerId = newSpeakerId,
                        emotion = newEmotion,
                        durationMs = (newText.length * 75L).coerceIn(2000L, 12000L)
                    ) else ln
                }
            )
        }
        val updated = proj.copy(scenes = updatedScenes)
        repo.saveProject(updated)
        val estSec = (updated.scenes.sumOf { s -> s.lines.sumOf { it.durationMs }.coerceAtLeast(2500L) } / 1000L).toInt()
        _state.value = _state.value.copy(
            activeProject = updated,
            recentProjects = repo.loadProjects(),
            estimatedSeconds = estSec,
            estimatedFrames = estSec * 24,
            stageRevision = _state.value.stageRevision + 1
        )
    }

    fun deleteDialogueLine(sceneIdx: Int, lineId: String) {
        val proj = _state.value.activeProject ?: return
        val updatedScenes = proj.scenes.mapIndexed { idx, sc ->
            if (idx != sceneIdx) sc else sc.copy(lines = sc.lines.filterNot { it.id == lineId })
        }
        val updated = proj.copy(scenes = updatedScenes)
        repo.saveProject(updated)
        val estSec = (updated.scenes.sumOf { s -> s.lines.sumOf { it.durationMs }.coerceAtLeast(2500L) } / 1000L).toInt()
        _state.value = _state.value.copy(
            activeProject = updated,
            recentProjects = repo.loadProjects(),
            estimatedSeconds = estSec,
            estimatedFrames = estSec * 24,
            stageRevision = _state.value.stageRevision + 1
        )
    }

    fun moveDialogueLine(sceneIdx: Int, lineId: String, delta: Int) {
        val proj = _state.value.activeProject ?: return
        val updatedScenes = proj.scenes.mapIndexed { idx, sc ->
            if (idx != sceneIdx) sc else {
                val list = sc.lines.toMutableList()
                val cur = list.indexOfFirst { it.id == lineId }
                val target = cur + delta
                if (cur >= 0 && target in list.indices) {
                    val item = list.removeAt(cur)
                    list.add(target, item)
                }
                sc.copy(lines = list)
            }
        }
        val updated = proj.copy(scenes = updatedScenes)
        repo.saveProject(updated)
        _state.value = _state.value.copy(
            activeProject = updated,
            recentProjects = repo.loadProjects(),
            stageRevision = _state.value.stageRevision + 1
        )
    }

    fun addDialogueLine(sceneIdx: Int, speakerId: String, text: String) {
        val proj = _state.value.activeProject ?: return
        val clean = text.trim()
        if (clean.isBlank()) return
        val newLine = DialogueLine(
            id = UUID.randomUUID().toString(),
            speakerId = speakerId.ifBlank { proj.characters.firstOrNull()?.id ?: "char_1" },
            text = clean,
            emotion = "happy",
            durationMs = (clean.length * 75L).coerceIn(2200L, 10000L)
        )
        val updatedScenes = proj.scenes.mapIndexed { idx, sc ->
            if (idx != sceneIdx) sc else sc.copy(lines = sc.lines + newLine)
        }
        val updated = proj.copy(scenes = updatedScenes)
        repo.saveProject(updated)
        val estSec = (updated.scenes.sumOf { s -> s.lines.sumOf { it.durationMs }.coerceAtLeast(2500L) } / 1000L).toInt()
        _state.value = _state.value.copy(
            activeProject = updated,
            recentProjects = repo.loadProjects(),
            estimatedSeconds = estSec,
            estimatedFrames = estSec * 24,
            stageRevision = _state.value.stageRevision + 1
        )
    }

    private suspend fun synthesizeWithFallback(
        projectId: String,
        lineId: String,
        text: String,
        language: String,
        voiceName: String,
        actingStyle: String
    ): GeneratedVoiceClip? {
        // Layer 1: Optional OmniVoice server
        val omniUrl = _state.value.omniVoiceUrl
        if (omniUrl.isNotBlank()) {
            val omniRes = omniVoiceClient.synthesizeLine(omniUrl, projectId, lineId, text, language, actingStyle)
            omniRes.getOrNull()?.let { return it }
            _state.value = _state.value.copy(voiceWarning = "OmniVoice unavailable — switching to Gemini Voice.")
        }

        // Layer 2: Gemini 3.8 Acting TTS (Gemini API Key reserved strictly for Voice!)
        val gemRes = ttsClient.synthesizeLine(
            apiKey = _state.value.apiKey,
            ttsModel = _state.value.ttsModel,
            projectId = projectId,
            lineId = lineId,
            text = text,
            language = language,
            voiceName = voiceName,
            actingStyle = actingStyle
        )
        gemRes.getOrNull()?.let { return it }

        val gemErr = gemRes.exceptionOrNull()?.message ?: "Gemini TTS error"
        _state.value = _state.value.copy(voiceWarning = "Gemini Voice error ($gemErr) — using Device Voice.")

        // Layer 3: Offline Android TTS fallback
        return offlineTts.synthesizeLine(projectId, lineId, text, language).getOrNull()
    }

    fun renderAndExportVideo() {
        val proj = _state.value.activeProject ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(
                screen = AppScreen.EXPORT,
                isBusy = true,
                pipelineStep = 2,
                revealedSceneCount = proj.scenes.size,
                exportProgress = 0.04f,
                exportedVideoFile = null,
                voiceWarning = null,
                errorMessage = null,
                statusMessage = "Step 3/4: Generating Gemini ${proj.language} voices..."
            )
            synthesizeAndRenderProject(proj, startProgress = 0.05f)
        }
    }

    private suspend fun synthesizeAndRenderProject(proj: CartoonProject, startProgress: Float) {
        val totalLines = proj.scenes.sumOf { it.lines.size }.coerceAtLeast(1)
        var doneLines = 0
        val voiceSpan = 0.25f
        val updatedScenes = proj.scenes.map { scene ->
            val updatedLines = scene.lines.map { line ->
                val speaker = proj.characters.firstOrNull { it.id == line.speakerId }
                val voiceName = speaker?.voiceName ?: "Kore"
                val style = "${speaker?.voiceStyle ?: "Expressive"}. ${line.actingDirection}"

                _state.value = _state.value.copy(
                    pipelineStep = 2,
                    statusMessage = "Step 3/4: Voice ${doneLines + 1}/$totalLines (${speaker?.name ?: "Cast"} - $voiceName)",
                    exportProgress = startProgress + voiceSpan * (doneLines.toFloat() / totalLines)
                )

                val clip = synthesizeWithFallback(
                    projectId = proj.id,
                    lineId = line.id,
                    text = line.text,
                    language = proj.language,
                    voiceName = voiceName,
                    actingStyle = style
                )
                doneLines++
                if (clip != null) line.copy(audioFilePath = clip.wavFile.absolutePath, durationMs = clip.durationMs) else line
            }
            scene.copy(lines = updatedLines)
        }

        val voicedProject = proj.copy(scenes = updatedScenes)
        repo.saveProject(voicedProject)
        val exactSec = (voicedProject.scenes.sumOf { sc -> sc.lines.sumOf { it.durationMs }.coerceAtLeast(3000L) } / 1000L).toInt().coerceAtLeast(3)
        _state.value = _state.value.copy(
            activeProject = voicedProject,
            recentProjects = repo.loadProjects(),
            estimatedSeconds = exactSec,
            estimatedFrames = exactSec * 24,
            pipelineStep = 3
        )

        val renderStart = startProgress + voiceSpan
        val renderSpan = (1f - renderStart).coerceAtLeast(0.1f)
        val exportRes = exportEngine.exportProjectToMp4(voicedProject) { pct, msg ->
            _state.value = _state.value.copy(
                exportProgress = (renderStart + pct * renderSpan).coerceIn(0f, 1f),
                statusMessage = "Step 4/4: $msg"
            )
        }

        exportRes.onSuccess { mp4File ->
            val finalProj = voicedProject.copy(lastExportedPath = mp4File.absolutePath)
            repo.saveProject(finalProj)
            _state.value = _state.value.copy(
                isBusy = false,
                pipelineStep = 3,
                exportProgress = 1f,
                activeProject = finalProj,
                recentProjects = repo.loadProjects(),
                exportedVideoFile = mp4File,
                statusMessage = "Video ready! Saved to Movies/SnapToonAI/${mp4File.name}"
            )
        }.onFailure { err ->
            _state.value = _state.value.copy(
                isBusy = false,
                errorMessage = err.message ?: "Video build failed."
            )
        }
    }

    fun checkOtaSilently(manual: Boolean = false) {
        viewModelScope.launch {
            val info = otaManager.checkForUpdate()
            if (info != null) {
                _state.value = _state.value.copy(availableUpdate = info)
            } else if (manual) {
                _state.value = _state.value.copy(statusMessage = "You are on the latest version.")
            }
        }
    }

    fun dismissUpdateDialog() {
        _state.value = _state.value.copy(availableUpdate = null)
    }

    fun startOtaInstall() {
        downloadAndInstallUpdate()
    }

    fun downloadAndInstallUpdate() {
        val info = _state.value.availableUpdate ?: return
        if (!otaManager.canInstallPackages()) {
            otaManager.openUnknownAppsPermissionSettings()
            _state.value = _state.value.copy(statusMessage = "Please allow Install Unknown Apps, then tap Update Now again.")
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(isDownloadingUpdate = true, updateProgress = 0.05f, errorMessage = null)
            val result = otaManager.downloadAndInstallApk(info) { pct ->
                _state.value = _state.value.copy(updateProgress = pct)
            }
            result.onSuccess {
                _state.value = _state.value.copy(isDownloadingUpdate = false, updateProgress = 1f, availableUpdate = null)
            }.onFailure { err ->
                _state.value = _state.value.copy(
                    isDownloadingUpdate = false,
                    errorMessage = err.message ?: "Update download failed."
                )
            }
        }
    }

    fun dismissError() {
        _state.value = _state.value.copy(errorMessage = null)
    }
}
