package com.SnapToonAI.tahir.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ObsidianBg = Color(0xFF070B12)
val MatteCard = Color(0xFF0E1522)
val ElevatedCard = Color(0xFF141E30)
val HairlineBorder = Color(0xFF1C2A3E)
val CyanAccent = Color(0xFF06B6D4)
val VioletAccent = Color(0xFF8B5CF6)
val TextPrimary = Color(0xFFF1F5F9)
val TextSecondary = Color(0xFF94A3B8)
val SuccessGreen = Color(0xFF10B981)
val ErrorRed = Color(0xFFEF4444)

private val SnapToonColorScheme = darkColorScheme(
    primary = CyanAccent,
    secondary = VioletAccent,
    background = ObsidianBg,
    surface = MatteCard,
    surfaceVariant = ElevatedCard,
    outline = HairlineBorder,
    onPrimary = Color(0xFF041017),
    onSecondary = Color.White,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary,
    error = ErrorRed
)

@Composable
fun SnapToonTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SnapToonColorScheme,
        content = content
    )
}
