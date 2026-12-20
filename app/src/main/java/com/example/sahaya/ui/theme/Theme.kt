package com.example.sahaya.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val SahayaHighContrastColorScheme = darkColorScheme(
    primary = SahayaLightTile,
    onPrimary = SahayaDarkTeal,
    secondary = SahayaConfirmGreen,
    onSecondary = SahayaWhite,
    error = SahayaEmergencyRed,
    onError = SahayaWhite,
    background = SahayaDarkTeal,
    onBackground = SahayaLightTile,
    surface = SahayaLightTile,
    onSurface = SahayaOnLight,
    surfaceVariant = SahayaMidTeal,
    onSurfaceVariant = SahayaLightTile,
    outline = SahayaSoftDivider
)

@Composable
fun SahayaTheme(
    content: @Composable () -> Unit
) {
    // Intentionally locked to the senior-friendly high-contrast Sahaya palette
    // rather than dynamic wallpaper colors to preserve legibility.
    MaterialTheme(
        colorScheme = SahayaHighContrastColorScheme,
        typography = Typography,
        content = content
    )
}
