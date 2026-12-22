package com.SnapToonAI.tahir.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.SnapToonAI.tahir.BuildConfig
import com.SnapToonAI.tahir.model.CreationMode
import com.SnapToonAI.tahir.model.GeminiVoices
import com.SnapToonAI.tahir.model.VideoFormat
import com.SnapToonAI.tahir.ui.components.CartoonLivePreview
import com.SnapToonAI.tahir.ui.theme.CyanAccent
import com.SnapToonAI.tahir.ui.theme.ElevatedCard
import com.SnapToonAI.tahir.ui.theme.ErrorRed
import com.SnapToonAI.tahir.ui.theme.HairlineBorder
import com.SnapToonAI.tahir.ui.theme.MatteCard
import com.SnapToonAI.tahir.ui.theme.ObsidianBg
import com.SnapToonAI.tahir.ui.theme.SuccessGreen
import com.SnapToonAI.tahir.ui.theme.TextPrimary
import com.SnapToonAI.tahir.ui.theme.TextSecondary
import com.SnapToonAI.tahir.ui.theme.VioletAccent

@Composable
fun SnapToonApp(viewModel: SnapToonViewModel) {
    val state by viewModel.state.collectAsState()

    Scaffold(
        containerColor = ObsidianBg
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(ObsidianBg)
        ) {
            when (state.screen) {
                AppScreen.HOME -> HomeStudioScreen(state, viewModel)
                AppScreen.CREATOR -> CreatorScreen(state, viewModel)
                AppScreen.SCENE_EDITOR -> SceneEditorScreen(state, viewModel)
                AppScreen.EXPORT -> ExportScreen(state, viewModel)
                AppScreen.SETTINGS -> SettingsScreen(state, viewModel)
            }
        }
    }

    // 1-Click Zero-Uninstall OTA Update Dialog
    state.availableUpdate?.let { rel ->
        AlertDialog(
            onDismissRequest = { if (!state.isDownloadingUpdate) viewModel.dismissUpdateDialog() },
            containerColor = MatteCard,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = CyanAccent)
                    Spacer(Modifier.width(8.dp))
                    Text("Update Available v${rel.versionName}", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column {
                    Text("A new release of SnapToon AI is ready. Updates install in place without uninstalling your app or data.")
                    Spacer(Modifier.height(8.dp))
                    Text(rel.releaseNotes.take(280), fontSize = 12.sp, color = TextSecondary)
                    if (state.isDownloadingUpdate) {
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { state.updateProgress },
                            modifier = Modifier.fillMaxWidth(),
                            color = CyanAccent
                        )
                        Spacer(Modifier.height(4.dp))
                        Text("Downloading APK: ${(state.updateProgress * 100).toInt()}%", fontSize = 12.sp, color = CyanAccent)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.startOtaInstall() },
                    enabled = !state.isDownloadingUpdate,
                    colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = Color(0xFF041017))
                ) {
                    Text("Update Now", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                if (!state.isDownloadingUpdate) {
                    TextButton(onClick = { viewModel.dismissUpdateDialog() }) {
                        Text("Later", color = TextSecondary)
                    }
                }
            }
        )
    }
}

@Composable
private fun HomeStudioScreen(state: StudioUiState, vm: SnapToonViewModel) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("SnapToon AI", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Text("2D Cartoon & Shorts Studio", fontSize = 12.sp, color = TextSecondary)
                }
                Row {
                    IconButton(onClick = { vm.checkOtaSilently(manual = true) }) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = "Check Update", tint = CyanAccent)
                    }
                    IconButton(onClick = { vm.navigate(AppScreen.SETTINGS) }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = TextPrimary)
                    }
                }
            }
        }

        // Format Selector: Shorts (9:16) vs Long Video (16:9)
        item {
            FormatSelectorRow(
                selected = state.selectedFormat,
                onSelect = { vm.setFormat(it) }
            )
        }

        // Primary Studio Action 1: New Story Cartoon
        item {
            StudioActionCard(
                title = "New Story Cartoon",
                subtitle = "Generate story, multi-voice Gemini 3.8 acting & 2D motion",
                accent = CyanAccent,
                icon = Icons.Default.Movie,
                onClick = { vm.openCreator(CreationMode.STORY_TO_CARTOON) }
            )
        }

        // Primary Studio Action 2: Image to Video
        item {
            StudioActionCard(
                title = "Image to Video",
                subtitle = "Upload artwork or photos for Gemini Vision story & animation",
                accent = VioletAccent,
                icon = Icons.Default.AddPhotoAlternate,
                onClick = { vm.openCreator(CreationMode.IMAGE_TO_VIDEO) }
            )
        }

        if (state.apiKey.isBlank()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ElevatedCard)
                        .border(1.dp, CyanAccent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .clickable { vm.navigate(AppScreen.SETTINGS) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, tint = CyanAccent)
                    Spacer(Modifier.width(10.dp))
                    Text("Add your free Gemini API Key in Settings to start creating.", fontSize = 13.sp, color = TextPrimary)
                }
            }
        }

        item {
            Text("Recent Projects", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
        }

        if (state.recentProjects.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MatteCard)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No projects yet. Tap New Story Cartoon or Image to Video above.", color = TextSecondary, fontSize = 13.sp)
                }
            }
        } else {
            items(state.recentProjects) { proj ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MatteCard)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                        .clickable { vm.openProject(proj) }
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(proj.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${proj.format.label} (${proj.format.aspectLabel})  |  ${proj.scenes.size} Scenes  |  ${proj.language}",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = CyanAccent)
                }
            }
        }
    }
}

@Composable
private fun FormatSelectorRow(selected: VideoFormat, onSelect: (VideoFormat) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        VideoFormat.entries.forEach { fmt ->
            val active = fmt == selected
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) ElevatedCard else MatteCard)
                    .border(
                        1.dp,
                        if (active) CyanAccent else HairlineBorder,
                        RoundedCornerShape(12.dp)
                    )
                    .clickable { onSelect(fmt) }
                    .padding(vertical = 12.dp, horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = if (fmt == VideoFormat.SHORTS) Icons.Default.Smartphone else Icons.Default.Tv,
                    contentDescription = null,
                    tint = if (active) CyanAccent else TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(fmt.label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (active) TextPrimary else TextSecondary)
                    Text(fmt.aspectLabel, fontSize = 11.sp, color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun StudioActionCard(
    title: String,
    subtitle: String,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(accent.copy(alpha = 0.16f), MatteCard)
                )
            )
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Spacer(Modifier.height(3.dp))
            Text(subtitle, fontSize = 12.sp, color = TextSecondary)
        }
    }
}

@Composable
private fun CreatorScreen(state: StudioUiState, vm: SnapToonViewModel) {
    var prompt by remember { mutableStateOf("") }
    var language by remember { mutableStateOf("Bengali") }
    var sceneCount by remember { mutableIntStateOf(if (state.selectedFormat == VideoFormat.SHORTS) 4 else 6) }
    var pickedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
    ) { uris ->
        if (uris.isNotEmpty()) pickedUris = uris
    }

    val isImageMode = state.creationMode == CreationMode.IMAGE_TO_VIDEO

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.navigate(AppScreen.HOME) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Text(
                    if (isImageMode) "Image to Video Studio" else "New Story Cartoon",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            }
        }

        item {
            FormatSelectorRow(
                selected = state.selectedFormat,
                onSelect = {
                    vm.setFormat(it)
                    sceneCount = if (it == VideoFormat.SHORTS) 4 else 6
                }
            )
        }

        if (isImageMode) {
            item {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = VioletAccent)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (pickedUris.isEmpty()) "Select 1 to 8 Images" else "${pickedUris.size} Images Selected (Tap to Change)",
                        color = TextPrimary
                    )
                }
            }

            if (pickedUris.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(pickedUris) { uri ->
                            AsyncImage(
                                model = uri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(86.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                            )
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text(if (isImageMode) "Story direction (optional)" else "Write your story idea or full script") },
                placeholder = { Text("Example: Two best friends discover a hidden glowing robot in the city park...") },
                modifier = Modifier.fillMaxWidth().height(140.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanAccent,
                    unfocusedBorderColor = HairlineBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )
        }

        item {
            Text("Voice & Dialogue Language", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Bengali", "Hindi", "English").forEach { lang ->
                    FilterChip(
                        selected = language == lang,
                        onClick = { language = lang },
                        label = { Text(lang) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanAccent.copy(alpha = 0.22f),
                            selectedLabelColor = CyanAccent
                        )
                    )
                }
            }
        }

        if (!isImageMode) {
            item {
                Text("Scene Count: $sceneCount", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 4, 6, 8).forEach { cnt ->
                        FilterChip(
                            selected = sceneCount == cnt,
                            onClick = { sceneCount = cnt },
                            label = { Text("$cnt Scenes") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VioletAccent.copy(alpha = 0.22f),
                                selectedLabelColor = VioletAccent
                            )
                        )
                    }
                }
            }
        }

        state.errorMessage?.let { err ->
            item {
                Text(err, color = ErrorRed, fontSize = 13.sp)
            }
        }

        item {
            Button(
                onClick = {
                    vm.generateProject(
                        prompt = prompt,
                        language = language,
                        sceneCount = sceneCount,
                        imageUris = pickedUris.map { it.toString() }
                    )
                },
                enabled = !state.isBusy && (if (isImageMode) pickedUris.isNotEmpty() else prompt.isNotBlank()),
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = Color(0xFF041017))
            ) {
                if (state.isBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color(0xFF041017), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(state.statusMessage, fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Generate Story & Scenes", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }
}

@Composable
private fun SceneEditorScreen(state: StudioUiState, vm: SnapToonViewModel) {
    val project = state.activeProject ?: return
    var selectedSceneIdx by remember { mutableIntStateOf(0) }
    val currentScene = project.scenes.getOrNull(selectedSceneIdx) ?: project.scenes.firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { vm.navigate(AppScreen.HOME) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    Column {
                        Text(project.title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        Text("${project.format.label} (${project.format.width}x${project.format.height})", fontSize = 11.sp, color = CyanAccent)
                    }
                }
                FilterChip(
                    selected = true,
                    onClick = {
                        val next = if (project.format == VideoFormat.SHORTS) VideoFormat.LONG else VideoFormat.SHORTS
                        vm.setFormat(next)
                    },
                    label = { Text(if (project.format == VideoFormat.SHORTS) "Switch 16:9" else "Switch 9:16") }
                )
            }
        }

        if (currentScene != null) {
            item {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CartoonLivePreview(
                        scene = currentScene,
                        characters = project.characters,
                        format = project.format
                    )
                }
            }

            // Scene switcher tabs
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(project.scenes.indices.toList()) { idx ->
                        val sc = project.scenes[idx]
                        FilterChip(
                            selected = idx == selectedSceneIdx,
                            onClick = { selectedSceneIdx = idx },
                            label = { Text("Scene ${sc.sceneNumber}") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanAccent.copy(alpha = 0.22f),
                                selectedLabelColor = CyanAccent
                            )
                        )
                    }
                }
            }

            // Cast & Voices (Gemini 3.8)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MatteCard)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = CyanAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Cast & Voices (Gemini 3.8)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    }
                    project.characters.forEach { ch ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ch.name, fontWeight = FontWeight.SemiBold, color = TextPrimary, fontSize = 14.sp)
                                Text(ch.voiceStyle, color = TextSecondary, fontSize = 11.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    val voiceNames = GeminiVoices.presets.map { it.first }
                                    val nextIdx = (voiceNames.indexOf(ch.voiceName) + 1) % voiceNames.size
                                    vm.updateCharacterVoice(ch.id, voiceNames[nextIdx], ch.voiceStyle)
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(ch.voiceName, color = CyanAccent, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // Scene Motion & Effect Chips
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = true,
                        onClick = {
                            val bgs = GeminiVoices.backgrounds
                            val next = bgs[(bgs.indexOf(currentScene.backgroundType) + 1) % bgs.size]
                            vm.updateSceneBackground(currentScene.sceneNumber, next, currentScene.cameraMotion, currentScene.particleEffect)
                        },
                        label = { Text("BG: ${currentScene.backgroundType}") }
                    )
                    FilterChip(
                        selected = true,
                        onClick = {
                            val ms = GeminiVoices.cameraMotions
                            val next = ms[(ms.indexOf(currentScene.cameraMotion) + 1) % ms.size]
                            vm.updateSceneBackground(currentScene.sceneNumber, currentScene.backgroundType, next, currentScene.particleEffect)
                        },
                        label = { Text("Cam: ${currentScene.cameraMotion}") }
                    )
                    FilterChip(
                        selected = true,
                        onClick = {
                            val ps = GeminiVoices.particles
                            val next = ps[(ps.indexOf(currentScene.particleEffect) + 1) % ps.size]
                            vm.updateSceneBackground(currentScene.sceneNumber, currentScene.backgroundType, currentScene.cameraMotion, next)
                        },
                        label = { Text("FX: ${currentScene.particleEffect}") }
                    )
                }
            }

            // Dialogue lines preview
            items(currentScene.lines) { line ->
                val spk = project.characters.firstOrNull { it.id == line.speakerId }?.name ?: "Speaker"
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ElevatedCard)
                        .padding(12.dp)
                ) {
                    Text("$spk  [${line.emotion}]", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CyanAccent)
                    Spacer(Modifier.height(3.dp))
                    Text(line.text, fontSize = 13.sp, color = TextPrimary)
                }
            }
        }

        // Primary Create Cartoon CTA
        item {
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = { vm.createCartoonAndExport() },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = Color(0xFF041017))
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Create Cartoon (${project.format.label})", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}

@Composable
private fun ExportScreen(state: StudioUiState, vm: SnapToonViewModel) {
    val project = state.activeProject
    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (!state.isBusy) vm.navigate(AppScreen.SCENE_EDITOR) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
            Text("Export Studio", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MatteCard)
                .border(1.dp, HairlineBorder, RoundedCornerShape(18.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (state.isBusy) {
                CircularProgressIndicator(color = CyanAccent, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(16.dp))
                Text(
                    "Rendering ${project?.format?.width ?: 1080}x${project?.format?.height ?: 1920} MP4",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { state.exportProgress },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                    color = CyanAccent
                )
                Spacer(Modifier.height(8.dp))
                Text("${(state.exportProgress * 100).toInt()}%  -  ${state.statusMessage}", fontSize = 12.sp, color = TextSecondary)
            } else if (state.exportedVideoFile != null) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(12.dp))
                Text("Cartoon Ready", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                Text(state.statusMessage, fontSize = 13.sp, color = TextSecondary)
            } else {
                Text(state.errorMessage ?: "Export did not complete.", color = ErrorRed, fontSize = 14.sp)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { vm.shareExportedVideo() },
                enabled = !state.isBusy && state.exportedVideoFile != null,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = Color(0xFF041017))
            ) {
                Icon(Icons.Default.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Share Video", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { vm.navigate(AppScreen.HOME) },
                enabled = !state.isBusy,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Back to Studio Home", color = TextPrimary)
            }
        }
    }
}

@Composable
private fun SettingsScreen(state: StudioUiState, vm: SnapToonViewModel) {
    var apiKey by remember { mutableStateOf(state.apiKey) }
    var storyModel by remember { mutableStateOf(state.storyModel) }
    var ttsModel by remember { mutableStateOf(state.ttsModel) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.navigate(AppScreen.HOME) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Text("Studio Settings", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
        }

        item {
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text("Gemini API Key (BYOK)") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanAccent,
                    unfocusedBorderColor = HairlineBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )
        }

        item {
            OutlinedTextField(
                value = storyModel,
                onValueChange = { storyModel = it },
                label = { Text("Story & Vision Model") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyanAccent,
                    unfocusedBorderColor = HairlineBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )
        }

        item {
            Text("Gemini 3.8 Acting Voice Model", fontSize = 13.sp, color = TextSecondary)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("gemini-3.8-flash-tts", "gemini-3.8-flash-lite-tts").forEach { m ->
                    FilterChip(
                        selected = ttsModel == m,
                        onClick = { ttsModel = m },
                        label = { Text(m) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanAccent.copy(alpha = 0.2f),
                            selectedLabelColor = CyanAccent
                        )
                    )
                }
            }
        }

        item {
            Button(
                onClick = { vm.saveSettings(apiKey, storyModel, ttsModel) },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = Color(0xFF041017))
            ) {
                Text("Save Settings", fontWeight = FontWeight.Bold)
            }
        }

        if (state.statusMessage.isNotBlank()) {
            item {
                Text(state.statusMessage, color = SuccessGreen, fontSize = 13.sp)
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MatteCard)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("App Version & OTA Updates", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Text("Version: v${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE})", fontSize = 12.sp, color = TextSecondary)
                Text("Package: ${BuildConfig.APPLICATION_ID}", fontSize = 12.sp, color = TextSecondary)
                Text("Repo: ${BuildConfig.GITHUB_REPO}", fontSize = 12.sp, color = TextSecondary)
                OutlinedButton(
                    onClick = { vm.checkOtaSilently(manual = true) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = CyanAccent)
                    Spacer(Modifier.width(8.dp))
                    Text("Check for OTA Update", color = TextPrimary)
                }
            }
        }
    }
}
