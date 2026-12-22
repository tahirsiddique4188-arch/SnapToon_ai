package com.SnapToonAI.tahir.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.SnapToonAI.tahir.engine.Cartoon2DRenderer
import com.SnapToonAI.tahir.model.CartoonCharacter
import com.SnapToonAI.tahir.model.CartoonScene
import com.SnapToonAI.tahir.model.VideoFormat
import com.SnapToonAI.tahir.ui.theme.HairlineBorder
import com.SnapToonAI.tahir.ui.theme.ObsidianBg
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun CartoonLivePreview(
    scene: CartoonScene,
    characters: List<CartoonCharacter>,
    format: VideoFormat,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val renderer = remember { Cartoon2DRenderer() }
    var timeSec by remember { mutableFloatStateOf(0f) }

    val uploadedBmp: Bitmap? = remember(scene.uploadedImageUri) {
        scene.uploadedImageUri?.let { uriStr ->
            try {
                context.contentResolver.openInputStream(Uri.parse(uriStr))?.use {
                    BitmapFactory.decodeStream(it)
                }
            } catch (_: Exception) { null }
        }
    }

    LaunchedEffect(scene.sceneNumber) {
        while (true) {
            delay(33L)
            timeSec += 0.033f
        }
    }

    val ratio = if (format == VideoFormat.SHORTS) 9f / 16f else 16f / 9f
    val activeLine = scene.lines.firstOrNull()

    Box(
        modifier = modifier
            .fillMaxWidth(if (format == VideoFormat.SHORTS) 0.62f else 1f)
            .aspectRatio(ratio)
            .clip(RoundedCornerShape(16.dp))
            .background(ObsidianBg)
            .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawIntoCanvas { canvas ->
                val progress = (timeSec % 5f) / 5f
                val mouth = abs(sin(timeSec * 11f)).toFloat() * 0.85f
                renderer.renderFrame(
                    canvas = canvas.nativeCanvas,
                    width = size.width.toInt().coerceAtLeast(1),
                    height = size.height.toInt().coerceAtLeast(1),
                    scene = scene,
                    characters = characters,
                    activeLine = activeLine,
                    sceneProgress = progress,
                    timeSec = timeSec,
                    mouthOpen = mouth,
                    uploadedBitmap = uploadedBmp
                )
            }
        }
    }
}
