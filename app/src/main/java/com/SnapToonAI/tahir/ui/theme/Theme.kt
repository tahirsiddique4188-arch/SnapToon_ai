package com.SnapToonAI.tahir.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val LightBg = Color(0xFFF8FAFC)
val PureWhite = Color(0xFFFFFFFF)
val SoftSurface = Color(0xFFF1F5F9)
val LightBorder = Color(0xFFE2E8F0)

val IndigoBrand = Color(0xFF5B5CE6)
val CoralBrand = Color(0xFFF43F5E)
val AmberBrand = Color(0xFFF59E0B)
val MintBrand = Color(0xFF10B981)
val SkyBrand = Color(0xFF0EA5E9)

// Pastel Bento Card Fills
val PastelCream = Color(0xFFFEF3C7)
val PastelLavender = Color(0xFFEEF2FF)
val PastelRose = Color(0xFFFFE4E6)
val PastelSky = Color(0xFFE0F2FE)
val PastelMint = Color(0xFFDCFCE7)

val InkPrimary = Color(0xFF0F172A)
val InkSecondary = Color(0xFF64748B)
val ErrorCoral = Color(0xFFE11D48)

private val SnapToonLightScheme = lightColorScheme(
    primary = IndigoBrand,
    secondary = CoralBrand,
    tertiary = AmberBrand,
    background = LightBg,
    surface = PureWhite,
    surfaceVariant = SoftSurface,
    outline = LightBorder,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = InkPrimary,
    onSurface = InkPrimary,
    onSurfaceVariant = InkSecondary,
    error = ErrorCoral
)

@Composable
fun SnapToonTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SnapToonLightScheme,
        content = content
    )
}
