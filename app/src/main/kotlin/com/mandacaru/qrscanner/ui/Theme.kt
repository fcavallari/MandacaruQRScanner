package com.mandacaru.qrscanner.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * A fixed color scheme. Colors taken from the wallpaper are deliberately not used,
 * because they could turn a button green and suggest that something is safe.
 */
private val Colors = lightColorScheme(
    primary = Color(0xFF1F4E79),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E4F5),
    onPrimaryContainer = Color(0xFF0B2540),
    secondary = Color(0xFF4A5A6A),
    onSecondary = Color.White,
    tertiaryContainer = Color(0xFFFFE6A8),
    onTertiaryContainer = Color(0xFF3D2E00),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFFBFBFD),
    surface = Color(0xFFFBFBFD),
)

@Composable
fun MandacaruTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
