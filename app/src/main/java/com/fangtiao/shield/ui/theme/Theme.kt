package com.fangtiao.shield.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Luminous pearl-opal Liquid Glass palette inspired by modern spatial glass interfaces.
 */
object GlassPalette {
    // Atmospheric background base
    val CanvasTop = Color(0xFFECF2F9)
    val CanvasMid = Color(0xFFF3F6FB)
    val CanvasBottom = Color(0xFFEAF0F7)

    // Drifting ambient refractive orbs (active protection state: glacial aqua / emerald / sapphire)
    val OrbAqua = Color(0xFF7FD9D2)
    val OrbEmerald = Color(0xFF69CFAF)
    val OrbSky = Color(0xFF8CBDF8)
    val OrbLavender = Color(0xFFCBBBF7)
    val OrbPearl = Color(0xFFFAE8D4)

    // Attention orbs (when accessibility service is not yet enabled)
    val OrbCoral = Color(0xFFF2A58E)
    val OrbAmber = Color(0xFFF6C69C)

    // Crisp typography inks on light glass
    val Ink = Color(0xFF142030)
    val InkSecondary = Color(0xFF4B5B70)
    val InkMuted = Color(0xFF78889D)

    // Semantic accents
    val AccentActiveStart = Color(0xFF149E8B)
    val AccentActiveEnd = Color(0xFF2882D8)
    val AccentActiveText = Color(0xFF0E7C71)

    val AccentIdleStart = Color(0xFFD96D54)
    val AccentIdleEnd = Color(0xFFCC8548)
    val AccentIdleText = Color(0xFFBA5139)

    // Glass structural tokens
    val GlassWhiteHigh = Color(0xFFFFFFFF)
    val GlassBorderTint = Color(0xFFCDE2FA)
    val GlassSeamDark = Color(0xFF5D7698)
    val GlassShadow = Color(0xFF2B4566)
}

private val LiquidLightColors = lightColorScheme(
    primary = GlassPalette.AccentActiveStart,
    onPrimary = Color.White,
    secondary = GlassPalette.AccentActiveEnd,
    onSecondary = Color.White,
    background = GlassPalette.CanvasMid,
    onBackground = GlassPalette.Ink,
    surface = Color.White.copy(alpha = 0.65f),
    onSurface = GlassPalette.Ink,
    surfaceVariant = Color.White.copy(alpha = 0.45f),
    onSurfaceVariant = GlassPalette.InkSecondary,
    outline = Color.White.copy(alpha = 0.72f)
)

@Composable
fun SkipShieldTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LiquidLightColors,
        content = content
    )
}
