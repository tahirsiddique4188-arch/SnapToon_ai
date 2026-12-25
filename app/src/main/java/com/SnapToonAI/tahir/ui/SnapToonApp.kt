package com.SnapToonAI.tahir.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.SystemUpdate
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.SnapToonAI.tahir.BuildConfig
import com.SnapToonAI.tahir.R
import com.SnapToonAI.tahir.data.SettingsRepository
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ViewInAr
import com.SnapToonAI.tahir.model.CartoonCharacter
import com.SnapToonAI.tahir.model.CharacterComponents
import com.SnapToonAI.tahir.model.DialogueLine
import com.SnapToonAI.tahir.model.GeminiVoices
import com.SnapToonAI.tahir.model.VideoFormat
import com.SnapToonAI.tahir.model.VideoStyleMode
import com.SnapToonAI.tahir.ui.components.DynamicStagePreview
import com.SnapToonAI.tahir.ui.theme.AmberBrand
import com.SnapToonAI.tahir.ui.theme.CoralBrand
import com.SnapToonAI.tahir.ui.theme.ErrorCoral
import com.SnapToonAI.tahir.ui.theme.IndigoBrand
import com.SnapToonAI.tahir.ui.theme.InkPrimary
import com.SnapToonAI.tahir.ui.theme.InkSecondary
import com.SnapToonAI.tahir.ui.theme.LightBg
import com.SnapToonAI.tahir.ui.theme.LightBorder
import com.SnapToonAI.tahir.ui.theme.MintBrand
import com.SnapToonAI.tahir.ui.theme.PastelCream
import com.SnapToonAI.tahir.ui.theme.PastelLavender
import com.SnapToonAI.tahir.ui.theme.PastelMint
import com.SnapToonAI.tahir.ui.theme.PastelRose
import com.SnapToonAI.tahir.ui.theme.PastelSky
import com.SnapToonAI.tahir.ui.theme.PureWhite
import com.SnapToonAI.tahir.ui.theme.SkyBrand
import com.SnapToonAI.tahir.ui.theme.SoftSurface

@Composable
fun SnapToonApp(viewModel: SnapToonViewModel) {
    val state by viewModel.state.collectAsState()

    Scaffold(containerColor = LightBg) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(LightBg)
        ) {
            when (state.screen) {
                AppScreen.HOME -> HomeStudioScreen(state, viewModel)
                AppScreen.CREATOR -> CreatorScreen(state, viewModel)
                AppScreen.STUDIO_EDITOR -> AutoDirectorEditorScreen(state, viewModel)
                AppScreen.EXPORT -> ExportScreen(state, viewModel)
                AppScreen.SETTINGS -> SettingsScreen(state, viewModel)
            }
        }
    }

    state.availableUpdate?.let { rel ->
        AlertDialog(
            onDismissRequest = { if (!state.isDownloadingUpdate) viewModel.dismissUpdateDialog() },
            containerColor = PureWhite,
            titleContentColor = InkPrimary,
            textContentColor = InkSecondary,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = IndigoBrand)
                    Spacer(Modifier.width(8.dp))
                    Text("Update Available v${rel.versionName}", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column {
                    Text("Install v${rel.versionName} directly without uninstalling SnapToon AI.")
                    Spacer(Modifier.height(8.dp))
                    Text(rel.releaseNotes.take(260), fontSize = 12.sp)
                    if (state.isDownloadingUpdate) {
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { state.updateProgress },
                            modifier = Modifier.fillMaxWidth(),
                            color = IndigoBrand
                        )
                        Spacer(Modifier.height(4.dp))
                        Text("Downloading APK: ${(state.updateProgress * 100).toInt()}%", fontSize = 12.sp, color = IndigoBrand)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.startOtaInstall() },
                    enabled = !state.isDownloadingUpdate,
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand, contentColor = Color.White)
                ) { Text("Update Now", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                if (!state.isDownloadingUpdate) {
                    TextButton(onClick = { viewModel.dismissUpdateDialog() }) { Text("Later", color = InkSecondary) }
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
        // Top Header with Official Cartoon Logo
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.snaptoon_logo),
                        contentDescription = "SnapToon AI",
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, LightBorder, RoundedCornerShape(12.dp))
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("SnapToon AI", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = InkPrimary)
                        Text("6-Mode 3D/2D Studio  |  v${BuildConfig.VERSION_NAME}", fontSize = 11.sp, color = InkSecondary)
                    }
                }
                Row {
                    IconButton(onClick = { vm.checkOtaSilently(manual = true) }) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = "OTA Update", tint = IndigoBrand)
                    }
                    IconButton(onClick = { vm.navigate(AppScreen.SETTINGS) }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = InkPrimary)
                    }
                }
            }
        }

        // Clean Light Segmented Pill: Shorts 9:16 vs Long 16:9
        item {
            FormatPillToggle(selected = state.selectedFormat, onSelect = { vm.setFormat(it) })
        }

        // NEW v3.0 Featured Full-Width Card: 3D WebGL Cartoon Mode (Phone GPU, Zero Server!)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(PastelLavender)
                    .border(1.5.dp, IndigoBrand.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                    .clickable { vm.openCreator(VideoStyleMode.THREE_D_WEBGL) }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(IndigoBrand),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.ViewInAr, contentDescription = null, tint = Color.White)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("3D WebGL Cartoon (v3.0)", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = InkPrimary)
                    Text("Articulated 3D rigs, hand sockets & live GPU render", fontSize = 12.sp, color = InkSecondary)
                }
            }
        }

        // 2x2 Pastel Bento Grid + 6th Full-Width Card
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PastelBentoCard(
                    modifier = Modifier.weight(1f),
                    title = VideoStyleMode.PENCIL_SKETCH.title,
                    subtitle = VideoStyleMode.PENCIL_SKETCH.subtitle,
                    bg = PastelCream,
                    accent = AmberBrand,
                    icon = Icons.Default.Create,
                    onClick = { vm.openCreator(VideoStyleMode.PENCIL_SKETCH) }
                )
                PastelBentoCard(
                    modifier = Modifier.weight(1f),
                    title = VideoStyleMode.CARTOON_2D.title,
                    subtitle = VideoStyleMode.CARTOON_2D.subtitle,
                    bg = PastelLavender,
                    accent = IndigoBrand,
                    icon = Icons.Default.Movie,
                    onClick = { vm.openCreator(VideoStyleMode.CARTOON_2D) }
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PastelBentoCard(
                    modifier = Modifier.weight(1f),
                    title = VideoStyleMode.MOTION_EXPLAINER.title,
                    subtitle = VideoStyleMode.MOTION_EXPLAINER.subtitle,
                    bg = PastelRose,
                    accent = CoralBrand,
                    icon = Icons.Default.GraphicEq,
                    onClick = { vm.openCreator(VideoStyleMode.MOTION_EXPLAINER) }
                )
                PastelBentoCard(
                    modifier = Modifier.weight(1f),
                    title = VideoStyleMode.IMAGE_TO_VIDEO.title,
                    subtitle = VideoStyleMode.IMAGE_TO_VIDEO.subtitle,
                    bg = PastelSky,
                    accent = SkyBrand,
                    icon = Icons.Default.AddPhotoAlternate,
                    onClick = { vm.openCreator(VideoStyleMode.IMAGE_TO_VIDEO) }
                )
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(PastelMint)
                    .border(1.dp, MintBrand.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                    .clickable { vm.openCreator(VideoStyleMode.CHROMA_STUDIO) }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(PureWhite),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Layers, contentDescription = null, tint = MintBrand)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(VideoStyleMode.CHROMA_STUDIO.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = InkPrimary)
                    Text(VideoStyleMode.CHROMA_STUDIO.subtitle, fontSize = 12.sp, color = InkSecondary)
                }
            }
        }

        if (state.apiKey.isBlank()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(PureWhite)
                        .border(1.dp, IndigoBrand.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .clickable { vm.navigate(AppScreen.SETTINGS) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, tint = IndigoBrand)
                    Spacer(Modifier.width(10.dp))
                    Text("Tap here to add your free Gemini API Key in Settings.", fontSize = 13.sp, color = InkPrimary)
                }
            }
        }

        item {
            Text("Recent Cartoons", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = InkPrimary)
        }

        if (state.recentProjects.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(PureWhite)
                        .border(1.dp, LightBorder, RoundedCornerShape(16.dp))
                        .padding(22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Pick any mode above to speak or write your first story.", color = InkSecondary, fontSize = 13.sp)
                }
            }
        } else {
            items(state.recentProjects) { proj ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(PureWhite)
                        .border(1.dp, LightBorder, RoundedCornerShape(16.dp))
                        .clickable { vm.openProject(proj) }
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(proj.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = InkPrimary)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${proj.mode.title}  |  ${proj.format.label}  |  ${proj.scenes.size} Scenes  |  ${proj.language}",
                            fontSize = 11.sp,
                            color = InkSecondary
                        )
                    }
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = IndigoBrand)
                }
            }
        }
    }
}

@Composable
private fun FormatPillToggle(selected: VideoFormat, onSelect: (VideoFormat) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(SoftSurface)
            .padding(4.dp)
    ) {
        VideoFormat.entries.forEach { fmt ->
            val active = fmt == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (active) IndigoBrand else Color.Transparent)
                    .clickable { onSelect(fmt) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    fmt.label,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (active) Color.White else InkSecondary
                )
            }
        }
    }
}

@Composable
private fun PastelBentoCard(
    modifier: Modifier,
    title: String,
    subtitle: String,
    bg: Color,
    accent: Color,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .height(136.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .border(1.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(PureWhite),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        }
        Column {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = InkPrimary)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, fontSize = 11.sp, color = InkSecondary, lineHeight = 14.sp)
        }
    }
}

@Composable
private fun CreatorScreen(state: StudioUiState, vm: SnapToonViewModel) {
    var language by remember { mutableStateOf("Hindi") }
    var pickedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris -> if (uris.isNotEmpty()) pickedUris = uris }

    // Voice-to-Story Android Speech Recognizer (Hindi / Bengali / English!)
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                val combined = if (state.draftStoryText.isBlank()) spoken else "${state.draftStoryText} $spoken"
                vm.updateDraftStory(combined)
            }
        }
    }

    val needsImages = state.selectedMode == VideoStyleMode.IMAGE_TO_VIDEO || state.selectedMode == VideoStyleMode.CHROMA_STUDIO

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.navigate(AppScreen.HOME) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = InkPrimary)
                }
                Column {
                    Text(state.selectedMode.title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = InkPrimary)
                    Text("No scene limit  |  AI Auto-Director", fontSize = 11.sp, color = IndigoBrand)
                }
            }
        }

        item {
            FormatPillToggle(selected = state.selectedFormat, onSelect = { vm.setFormat(it) })
        }

        item {
            Text("Voice & Script Language", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = InkSecondary)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("Hindi", "Bengali", "English")) { lang ->
                    FilterChip(
                        selected = language == lang,
                        onClick = { language = lang },
                        label = { Text(lang) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = IndigoBrand,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        if (needsImages) {
            item {
                OutlinedButton(
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = IndigoBrand)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (pickedUris.isEmpty()) "Upload Images / PNG Cast" else "${pickedUris.size} Images Selected",
                        color = InkPrimary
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
                                modifier = Modifier.size(84.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, LightBorder, RoundedCornerShape(12.dp))
                            )
                        }
                    }
                }
            }
        }

        // Story Input + Speak Story Mic Button + AI Write Full Story Button
        item {
            OutlinedTextField(
                value = state.draftStoryText,
                onValueChange = { vm.updateDraftStory(it) },
                label = { Text("Speak or type your story idea / full script") },
                placeholder = { Text("Tap the Mic to speak in $language, or type an idea and tap AI Write Story...") },
                modifier = Modifier.fillMaxWidth().height(165.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = IndigoBrand,
                    unfocusedBorderColor = LightBorder,
                    focusedContainerColor = PureWhite,
                    unfocusedContainerColor = PureWhite,
                    focusedTextColor = InkPrimary,
                    unfocusedTextColor = InkPrimary
                )
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        val localeTag = when (language) {
                            "Hindi" -> "hi-IN"
                            "Bengali" -> "bn-IN"
                            else -> "en-IN"
                        }
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your story in $language")
                        }
                        try { voiceLauncher.launch(intent) } catch (_: Exception) {}
                    },
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null, tint = CoralBrand, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Speak Story", color = InkPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = { vm.aiExpandStory(state.draftStoryText, language) },
                    enabled = !state.isBusy && state.draftStoryText.isNotBlank(),
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Create, contentDescription = null, tint = IndigoBrand, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("AI Write Story", color = InkPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        state.errorMessage?.let { err -> item { Text(err, color = ErrorCoral, fontSize = 13.sp) } }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        vm.createFullVideoNow(
                            prompt = state.draftStoryText,
                            language = language,
                            imageUris = pickedUris.map { it.toString() }
                        )
                    },
                    enabled = !state.isBusy && (state.draftStoryText.isNotBlank() || pickedUris.isNotEmpty()),
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand, contentColor = Color.White)
                ) {
                    if (state.isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(state.statusMessage, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    } else {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Create Full Video (Live Frames)", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
                OutlinedButton(
                    onClick = {
                        vm.autoDirectProject(
                            prompt = state.draftStoryText,
                            language = language,
                            imageUris = pickedUris.map { it.toString() }
                        )
                    },
                    enabled = !state.isBusy && (state.draftStoryText.isNotBlank() || pickedUris.isNotEmpty()),
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = IndigoBrand, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Edit Scenes & Voices First", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = InkPrimary)
                }
                Text(
                    "Design & Story: ${state.activeDirectorLabel}  |  Voice: Gemini TTS (+ Offline Fallback)",
                    fontSize = 11.sp,
                    color = InkSecondary
                )
            }
        }
    }
}

@Composable
private fun AutoDirectorEditorScreen(state: StudioUiState, vm: SnapToonViewModel) {
    val project = state.activeProject ?: return
    var selectedSceneIdx by remember { mutableIntStateOf(0) }
    val currentScene = project.scenes.getOrNull(selectedSceneIdx) ?: project.scenes.firstOrNull()
    var editingChar by remember { mutableStateOf<CartoonCharacter?>(null) }
    var editingLine by remember { mutableStateOf<DialogueLine?>(null) }
    var showAddLineDialog by remember { mutableStateOf(false) }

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
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = { vm.navigate(AppScreen.HOME) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = InkPrimary)
                    }
                    Column {
                        Text("Pro Timeline Studio", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = InkPrimary)
                        Text("${project.title}  |  ${project.scenes.size} Scenes", fontSize = 11.sp, color = InkSecondary, maxLines = 1)
                    }
                }
                FilterChip(
                    selected = true,
                    onClick = {
                        val next = if (project.format == VideoFormat.SHORTS) VideoFormat.LONG else VideoFormat.SHORTS
                        vm.setFormat(next)
                    },
                    label = { Text(if (project.format == VideoFormat.SHORTS) "9:16" else "16:9") }
                )
            }
        }

        // Production Ready Status Bar
        item {
            val steps = listOf("Script", "Rig 3D", "Voice", "Production Ready")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                steps.forEachIndexed { idx, label ->
                    val active = idx <= state.pipelineStep
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .background(if (active) (if (idx == 3) MintBrand else IndigoBrand) else SoftSurface)
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (active) Color.White else InkSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (currentScene != null) {
            item {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    DynamicStagePreview(
                        project = project,
                        selectedSceneIndex = selectedSceneIdx,
                        revision = state.stageRevision
                    )
                }
            }

            // KineMaster-Style 3-Track Timeline (Video Scenes / Voice Waveform / Script Subtitles)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(PureWhite)
                        .border(1.dp, LightBorder, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Multi-Track Timeline", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = InkSecondary)
                        Text("${project.mode.title}", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = IndigoBrand)
                    }
                    // Track 1: Scenes / Video Track
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(project.scenes.indices.toList()) { idx ->
                            val sc = project.scenes[idx]
                            val sel = idx == selectedSceneIdx
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) IndigoBrand else PastelLavender)
                                    .clickable { selectedSceneIdx = idx }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    "S${sc.sceneNumber}: ${sc.title.take(14)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (sel) Color.White else IndigoBrand
                                )
                            }
                        }
                    }
                    // Track 2: Voice Waveform Track
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(PastelRose)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = CoralBrand, modifier = Modifier.size(16.dp))
                        Text("Voice Track (${currentScene.lines.size} lines)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = CoralBrand)
                        Spacer(Modifier.width(6.dp))
                        currentScene.lines.take(8).forEach { ln ->
                            val barW = ((ln.durationMs / 1000f).coerceIn(1.5f, 8f) * 8f).dp
                            Box(
                                modifier = Modifier
                                    .width(barW)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(CoralBrand.copy(alpha = 0.65f))
                            )
                        }
                    }
                }
            }

            // Modular Cast & 3D Character Component Editor
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(PureWhite)
                        .border(1.dp, LightBorder, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = IndigoBrand, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Cast, 3D Rig & Voices (${project.characters.size})", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = InkPrimary)
                    }
                    project.characters.forEach { ch ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SoftSurface)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${ch.name} (${ch.species})", fontWeight = FontWeight.Bold, color = InkPrimary, fontSize = 13.sp)
                                    Text("${ch.outfit} | ${ch.pose} | Prop: ${ch.handProp}", color = InkSecondary, fontSize = 11.sp)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    OutlinedButton(
                                        onClick = { editingChar = ch },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) { Text("Rig", fontSize = 11.sp, color = IndigoBrand) }
                                    OutlinedButton(
                                        onClick = {
                                            val voiceNames = GeminiVoices.presets.map { it.first }
                                            val nextIdx = (voiceNames.indexOf(ch.voiceName) + 1) % voiceNames.size
                                            vm.updateCharacterVoice(ch.id, voiceNames[nextIdx], ch.voiceStyle)
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) { Text(ch.voiceName, color = CoralBrand, fontSize = 11.sp) }
                                }
                            }
                        }
                    }
                }
            }

            // Track 3: Editable Line-by-Line Script & Subtitle Track
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Script / Subtitle Track (Line by Line)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = InkPrimary)
                    OutlinedButton(
                        onClick = { showAddLineDialog = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = IndigoBrand, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Line", fontSize = 12.sp, color = IndigoBrand)
                    }
                }
            }

            items(currentScene.lines.indices.toList()) { lIdx ->
                val line = currentScene.lines[lIdx]
                val spk = project.characters.firstOrNull { it.id == line.speakerId }?.name ?: "Narrator"
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(PureWhite)
                        .border(1.dp, LightBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${lIdx + 1}. $spk  [${line.emotion}]", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = CoralBrand)
                        Row {
                            IconButton(
                                onClick = { vm.moveDialogueLine(selectedSceneIdx, line.id, -1) },
                                enabled = lIdx > 0,
                                modifier = Modifier.size(28.dp)
                            ) { Icon(Icons.Default.ArrowUpward, contentDescription = "Up", tint = InkSecondary, modifier = Modifier.size(16.dp)) }
                            IconButton(
                                onClick = { vm.moveDialogueLine(selectedSceneIdx, line.id, 1) },
                                enabled = lIdx < currentScene.lines.lastIndex,
                                modifier = Modifier.size(28.dp)
                            ) { Icon(Icons.Default.ArrowDownward, contentDescription = "Down", tint = InkSecondary, modifier = Modifier.size(16.dp)) }
                            IconButton(
                                onClick = { editingLine = line },
                                modifier = Modifier.size(28.dp)
                            ) { Icon(Icons.Default.Edit, contentDescription = "Edit", tint = IndigoBrand, modifier = Modifier.size(16.dp)) }
                            IconButton(
                                onClick = { vm.deleteDialogueLine(selectedSceneIdx, line.id) },
                                modifier = Modifier.size(28.dp)
                            ) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ErrorCoral, modifier = Modifier.size(16.dp)) }
                        }
                    }
                    Text(line.text, fontSize = 13.sp, color = InkPrimary)
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = { vm.renderAndExportVideo() },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CoralBrand, contentColor = Color.White)
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Render & Export HD (${project.format.label})", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }

    // Character Modular 3D Component Editor Dialog
    editingChar?.let { ch ->
        var sp by remember(ch.id) { mutableStateOf(ch.species) }
        var ag by remember(ch.id) { mutableStateOf(ch.ageGroup) }
        var hs by remember(ch.id) { mutableStateOf(ch.hairStyle) }
        var of by remember(ch.id) { mutableStateOf(ch.outfit) }
        var ht by remember(ch.id) { mutableStateOf(ch.hatType) }
        var hp by remember(ch.id) { mutableStateOf(ch.handProp) }
        var po by remember(ch.id) { mutableStateOf(ch.pose) }

        AlertDialog(
            onDismissRequest = { editingChar = null },
            containerColor = PureWhite,
            title = { Text("3D Character Rig: ${ch.name}", fontWeight = FontWeight.Bold, color = InkPrimary) },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(340.dp)) {
                    item { ComponentChipRow("Species", CharacterComponents.species, sp) { sp = it } }
                    item { ComponentChipRow("Age Group", CharacterComponents.ageGroups, ag) { ag = it } }
                    item { ComponentChipRow("Hair Style", CharacterComponents.hairStyles, hs) { hs = it } }
                    item { ComponentChipRow("Outfit", CharacterComponents.outfits, of) { of = it } }
                    item { ComponentChipRow("Hat / Gear", CharacterComponents.hats, ht) { ht = it } }
                    item { ComponentChipRow("Hand Socket Prop", CharacterComponents.handProps, hp) { hp = it } }
                    item { ComponentChipRow("Pose", CharacterComponents.poses, po) { po = it } }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.updateCharacterComponent(ch.id, sp, ag, hs, of, ht, hp, po)
                        editingChar = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand, contentColor = Color.White)
                ) { Text("Apply Rig") }
            },
            dismissButton = {
                TextButton(onClick = { editingChar = null }) { Text("Cancel", color = InkSecondary) }
            }
        )
    }

    // Line-by-Line Dialogue Editor Dialog
    editingLine?.let { ln ->
        var text by remember(ln.id) { mutableStateOf(ln.text) }
        var spkId by remember(ln.id) { mutableStateOf(ln.speakerId) }
        var emo by remember(ln.id) { mutableStateOf(ln.emotion) }
        AlertDialog(
            onDismissRequest = { editingLine = null },
            containerColor = PureWhite,
            title = { Text("Edit Dialogue Line", fontWeight = FontWeight.Bold, color = InkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Script / Subtitle Text") }, modifier = Modifier.fillMaxWidth())
                    ComponentChipRow("Speaker", project.characters.map { it.id }, spkId) { spkId = it }
                    ComponentChipRow("Emotion", CharacterComponents.emotions, emo) { emo = it }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.updateDialogueLine(selectedSceneIdx, ln.id, text, spkId, emo)
                        editingLine = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand, contentColor = Color.White)
                ) { Text("Save Line") }
            },
            dismissButton = {
                TextButton(onClick = { editingLine = null }) { Text("Cancel", color = InkSecondary) }
            }
        )
    }

    if (showAddLineDialog) {
        var newText by remember { mutableStateOf("") }
        var spkId by remember { mutableStateOf(project.characters.firstOrNull()?.id ?: "char_1") }
        AlertDialog(
            onDismissRequest = { showAddLineDialog = false },
            containerColor = PureWhite,
            title = { Text("Add New Script Line", fontWeight = FontWeight.Bold, color = InkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newText, onValueChange = { newText = it }, label = { Text("Line Text") }, modifier = Modifier.fillMaxWidth())
                    ComponentChipRow("Speaker", project.characters.map { it.id }, spkId) { spkId = it }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.addDialogueLine(selectedSceneIdx, spkId, newText)
                        showAddLineDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand, contentColor = Color.White)
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddLineDialog = false }) { Text("Cancel", color = InkSecondary) }
            }
        )
    }
}

@Composable
private fun ComponentChipRow(title: String, options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = InkSecondary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(options) { opt ->
                FilterChip(
                    selected = opt == selected,
                    onClick = { onSelect(opt) },
                    label = { Text(opt.replace("_", " "), fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = IndigoBrand,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }
    }
}

@Composable
private fun ExportScreen(state: StudioUiState, vm: SnapToonViewModel) {
    val activeProj = state.activeProject
    val outFile = state.exportedVideoFile
    val motionLabels = listOf("Zoom-In", "Parallax", "Pan Drift", "Line Boil", "Pop-Cut")
    val stepLabels = listOf("Plan", "Frames", "Voice", "Play")

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { vm.navigate(AppScreen.HOME) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = InkPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (state.isBusy) "Creating Your Video..." else if (outFile != null) "Video Ready!" else "Live Video Studio",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = InkPrimary
                )
                Text(
                    if (state.isBusy) "${(state.exportProgress * 100).toInt()}%  |  ${state.statusMessage}" else "Instant Preview & In-App Player",
                    fontSize = 11.sp,
                    color = InkSecondary,
                    maxLines = 1
                )
            }
        }

        // 4-Step Live Pipeline Bar
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            stepLabels.forEachIndexed { idx, label ->
                val done = state.pipelineStep > idx || (!state.isBusy && outFile != null)
                val active = state.pipelineStep == idx && state.isBusy
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            when {
                                done -> MintBrand
                                active -> IndigoBrand
                                else -> PureWhite
                            }
                        )
                        .border(1.dp, if (done || active) Color.Transparent else LightBorder, RoundedCornerShape(12.dp))
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "${idx + 1}. $label",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (done || active) Color.White else InkSecondary
                    )
                }
            }
        }

        // Frame Count Summary Strip (shows exact scenes, frames & duration!)
        if (activeProj != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(PastelLavender)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${activeProj.scenes.size} Scenes  |  ~${state.estimatedFrames} Frames  |  ${state.estimatedSeconds}s",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkPrimary
                )
                Text(
                    "${state.activeDirectorLabel} + Gemini Voice",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = IndigoBrand
                )
            }
        }

        // LIVE MAIN STAGE / AUTO-PLAYING VIDEO PLAYER BOX
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(22.dp))
                .background(if (outFile != null) Color.Black else PureWhite)
                .border(1.5.dp, if (outFile != null) MintBrand else IndigoBrand, RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (outFile != null && outFile.exists()) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            val mc = MediaController(ctx)
                            mc.setAnchorView(this)
                            setMediaController(mc)
                            setVideoPath(outFile.absolutePath)
                            setOnPreparedListener { mp ->
                                mp.isLooping = true
                                start()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp))
                )
            } else if (activeProj != null) {
                val liveIdx = (state.revealedSceneCount - 1).coerceIn(0, (activeProj.scenes.size - 1).coerceAtLeast(0))
                DynamicStagePreview(
                    project = activeProj,
                    selectedSceneIndex = liveIdx,
                    modifier = Modifier.fillMaxSize(),
                    fillParent = true
                )
                if (state.isBusy) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xCC0F172A))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            "${(state.exportProgress * 100).toInt()}%",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CircularProgressIndicator(color = IndigoBrand)
                    Text(state.statusMessage.ifBlank { "Planning scenes..." }, fontSize = 12.sp, color = InkSecondary)
                }
            }
        }

        // MINI FRAME-BY-FRAME STORYBOARD WEBVIEW STRIP
        if (activeProj != null && activeProj.scenes.isNotEmpty()) {
            val count = state.revealedSceneCount.coerceIn(1, activeProj.scenes.size)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(count) { idx ->
                    val sc = activeProj.scenes[idx]
                    val motion = if (activeProj.mode == VideoStyleMode.PENCIL_SKETCH) "Line Boil" else motionLabels[idx % motionLabels.size]
                    Column(
                        modifier = Modifier
                            .width(86.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(PureWhite)
                            .border(1.dp, LightBorder, RoundedCornerShape(12.dp))
                            .padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxWidth().height(98.dp).clip(RoundedCornerShape(8.dp))) {
                            DynamicStagePreview(
                                project = activeProj,
                                selectedSceneIndex = idx,
                                modifier = Modifier.fillMaxSize(),
                                fillParent = true
                            )
                        }
                        Text(
                            "F${idx + 1}: $motion",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = IndigoBrand,
                            maxLines = 1
                        )
                        Text(
                            sc.title,
                            fontSize = 9.sp,
                            color = InkSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (state.isBusy) {
            LinearProgressIndicator(
                progress = { state.exportProgress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = IndigoBrand
            )
        }

        state.voiceWarning?.let { warn ->
            Text(
                warn,
                fontSize = 11.sp,
                color = AmberBrand,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(PastelCream)
                    .padding(8.dp)
            )
        }

        state.errorMessage?.let { err ->
            Text(err, color = ErrorCoral, fontSize = 12.sp)
        }

        if (outFile != null && !state.isBusy) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { vm.playVideoPath(outFile.absolutePath) },
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand, contentColor = Color.White)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Full Screen", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Button(
                    onClick = { vm.shareVideoFile(outFile) },
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MintBrand, contentColor = Color.White)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Download/Share", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
            if (activeProj != null) {
                OutlinedButton(
                    onClick = { vm.navigate(AppScreen.STUDIO_EDITOR) },
                    modifier = Modifier.fillMaxWidth().height(42.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Open Scene & Voice Editor", fontSize = 12.sp, color = InkPrimary)
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(state: StudioUiState, vm: SnapToonViewModel) {
    var apiKey by remember { mutableStateOf(state.apiKey) }
    var ttsModel by remember { mutableStateOf(state.ttsModel) }
    var directorProvider by remember { mutableStateOf(state.directorProvider) }
    var directorBaseUrl by remember { mutableStateOf(state.directorBaseUrl) }
    var directorApiKey by remember { mutableStateOf(state.directorApiKey) }
    var directorModel by remember { mutableStateOf(state.directorModel) }
    var omniVoiceUrl by remember { mutableStateOf(state.omniVoiceUrl) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = IndigoBrand,
        unfocusedBorderColor = LightBorder,
        focusedContainerColor = PureWhite,
        unfocusedContainerColor = PureWhite,
        focusedTextColor = InkPrimary,
        unfocusedTextColor = InkPrimary
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
        contentPadding = PaddingValues(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.navigate(AppScreen.HOME) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = InkPrimary)
                }
                Text("Dual-Engine Settings", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = InkPrimary)
            }
        }

        // Card 1: Design & Story Engine (Grok / Groq / OpenRouter / Custom)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(PureWhite)
                    .border(1.dp, LightBorder, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("1. Design & Story Engine (No Gemini Quota Used)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = IndigoBrand)
                Text("Generates scripts, scenes, characters, species & custom backgrounds.", fontSize = 11.sp, color = InkSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val presets = listOf(
                        Triple("groq", "Groq", SettingsRepository.PRESET_GROQ_URL to SettingsRepository.PRESET_GROQ_MODEL),
                        Triple("grok", "Grok (xAI)", SettingsRepository.PRESET_GROK_URL to SettingsRepository.PRESET_GROK_MODEL),
                        Triple("openrouter", "OpenRouter", SettingsRepository.PRESET_OPENROUTER_URL to SettingsRepository.PRESET_OPENROUTER_MODEL),
                        Triple("custom", "Custom", directorBaseUrl to directorModel)
                    )
                    items(presets) { (id, label, pair) ->
                        FilterChip(
                            selected = directorProvider == id,
                            onClick = {
                                directorProvider = id
                                if (id != "custom") {
                                    directorBaseUrl = pair.first
                                    directorModel = pair.second
                                }
                            },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = IndigoBrand,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = directorApiKey,
                    onValueChange = { directorApiKey = it },
                    label = { Text("${directorProvider.uppercase()} API Key (BYOK)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors
                )
                OutlinedTextField(
                    value = directorModel,
                    onValueChange = { directorModel = it },
                    label = { Text("Director Model") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors
                )
                OutlinedTextField(
                    value = directorBaseUrl,
                    onValueChange = { directorBaseUrl = it },
                    label = { Text("OpenAI-Compatible Base URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors
                )
            }
        }

        // Card 2: Voice Engine (Gemini API STRICTLY for Voice/TTS + Optional OmniVoice)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(PureWhite)
                    .border(1.dp, LightBorder, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("2. Voice Engine (Gemini API Reserved for Voice)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CoralBrand)
                Text("Uses Gemini key for acting voices only (falls back to Offline Voice if unavailable).", fontSize = 11.sp, color = InkSecondary)
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("Gemini API Key (Voice / TTS)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(GeminiVoices.ttsModels) { m ->
                        FilterChip(
                            selected = ttsModel == m,
                            onClick = { ttsModel = m },
                            label = { Text(m) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CoralBrand,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = omniVoiceUrl,
                    onValueChange = { omniVoiceUrl = it },
                    label = { Text("OmniVoice Server URL (Optional)") },
                    placeholder = { Text("https://xxxx.gradio.live") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors
                )
            }
        }

        item {
            Button(
                onClick = {
                    vm.saveSettings(
                        apiKey = apiKey,
                        ttsModel = ttsModel,
                        directorProvider = directorProvider,
                        directorBaseUrl = directorBaseUrl,
                        directorApiKey = directorApiKey,
                        directorModel = directorModel,
                        omniVoiceUrl = omniVoiceUrl
                    )
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = IndigoBrand, contentColor = Color.White)
            ) { Text("Save Dual-Engine Settings", fontWeight = FontWeight.Bold) }
        }

        if (state.statusMessage.isNotBlank()) {
            item { Text(state.statusMessage, color = MintBrand, fontSize = 13.sp) }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(PureWhite)
                    .border(1.dp, LightBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("App Version & OTA Updates", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = InkPrimary)
                Text("Version: v${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE})", fontSize = 12.sp, color = InkSecondary)
                Text("Package: ${BuildConfig.APPLICATION_ID}", fontSize = 12.sp, color = InkSecondary)
                OutlinedButton(onClick = { vm.checkOtaSilently() }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = IndigoBrand)
                    Spacer(Modifier.width(8.dp))
                    Text("Check for OTA Update", color = InkPrimary)
                }
            }
        }
    }
}
