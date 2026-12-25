package com.fangtiao.shield.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object FilmPalette {
    val PaperBg = Color(0xFFF6F3EC)
    val CardSurface = Color(0xFFFFFDFA)
    val SoftTonal = Color(0xFFEFEAE0)
    val Hairline = Color(0xFFE3DCD0)

    val Ink = Color(0xFF262420)
    val InkSecondary = Color(0xFF6F695F)
    val InkMuted = Color(0xFF9A9386)

    val Sage = Color(0xFF4F6F5B)
    val SageSoft = Color(0xFFE4ECE6)
    val SageDark = Color(0xFF3E5948)

    val Terracotta = Color(0xFFC26B4D)
    val TerracottaSoft = Color(0xFFF7EBE5)
}

private val LightColors = lightColorScheme(
    primary = FilmPalette.Sage,
    onPrimary = Color(0xFFFFFDFA),
    primaryContainer = FilmPalette.SageSoft,
    onPrimaryContainer = FilmPalette.SageDark,
    secondary = FilmPalette.Terracotta,
    onSecondary = Color(0xFFFFFDFA),
    secondaryContainer = FilmPalette.TerracottaSoft,
    onSecondaryContainer = FilmPalette.Terracotta,
    background = FilmPalette.PaperBg,
    onBackground = FilmPalette.Ink,
    surface = FilmPalette.CardSurface,
    onSurface = FilmPalette.Ink,
    surfaceVariant = FilmPalette.SoftTonal,
    onSurfaceVariant = FilmPalette.InkSecondary,
    outline = FilmPalette.Hairline
)

@Composable
fun SkipShieldTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        content = content
    )
}
