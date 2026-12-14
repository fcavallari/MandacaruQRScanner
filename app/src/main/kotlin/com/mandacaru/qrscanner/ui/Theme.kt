package com.mandacaru.qrscanner.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/**
 * A fixed color scheme in the colors of the caatinga: clay, dry wood, sand and the afternoon sun.
 * Colors taken from the wallpaper are deliberately not used, and neither is the cactus green,
 * because a green button or card could suggest that something is safe. The green lives only in
 * the icon and the home illustration.
 *
 * Warnings keep their own hues, apart from the earth tones: sun yellow for findings
 * ([tertiaryContainer]) and red for the barrier ([errorContainer]).
 */
private val Colors = lightColorScheme(
    // Barro escuro.
    primary = Color(0xFF6E3B22),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF2DDC8),
    onPrimaryContainer = Color(0xFF3A1D0D),
    // Galho seco.
    secondary = Color(0xFF6A5F52),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE2D2),
    onSecondaryContainer = Color(0xFF2E261D),
    // Sol da tarde, só para avisos.
    tertiary = Color(0xFF7A5200),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDF94),
    onTertiaryContainer = Color(0xFF2B1C00),
    error = Color(0xFFB3261E),
    onError = Color.White,
    // Deeper than the Material default, so the barrier still stands apart from the sand background.
    errorContainer = Color(0xFFF6C9C4),
    onErrorContainer = Color(0xFF410E0B),
    // Areia.
    background = Color(0xFFFAF4EA),
    onBackground = Color(0xFF231A13),
    surface = Color(0xFFFAF4EA),
    onSurface = Color(0xFF231A13),
    surfaceVariant = Color(0xFFEFE3D1),
    onSurfaceVariant = Color(0xFF51453A),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6EEE1),
    surfaceContainer = Color(0xFFF2E8D9),
    surfaceContainerHigh = Color(0xFFEDE2D1),
    surfaceContainerHighest = Color(0xFFE8DCC9),
    outline = Color(0xFF85776A),
    outlineVariant = Color(0xFFD8C8B4),
)

/** Headings in a serif, like the cover of a cordel; body text stays in the system sans for reading. */
private val Type = Typography().let { base ->
    val serif = FontFamily.Serif
    base.copy(
        displaySmall = base.displaySmall.copy(fontFamily = serif, fontWeight = FontWeight.Bold),
        headlineMedium = base.headlineMedium.copy(fontFamily = serif, fontWeight = FontWeight.Bold),
        headlineSmall = base.headlineSmall.copy(fontFamily = serif, fontWeight = FontWeight.Bold),
        titleLarge = base.titleLarge.copy(fontFamily = serif, fontWeight = FontWeight.Bold),
    )
}

@Composable
fun MandacaruTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = Type, content = content)
}
