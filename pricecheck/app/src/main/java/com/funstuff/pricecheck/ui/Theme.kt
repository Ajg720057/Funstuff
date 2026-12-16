package com.funstuff.pricecheck.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Green = Color(0xFF1B6E4A)

private val Light = lightColorScheme(
    primary = Green,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8EBD6),
    onPrimaryContainer = Color(0xFF00210F),
    secondaryContainer = Color(0xFFDCE8DF),
    tertiary = Color(0xFFB3261E),
    tertiaryContainer = Color(0xFFFFDAD5),
    onTertiaryContainer = Color(0xFF410001),
    background = Color(0xFFF4F7F3),
    surface = Color(0xFFF4F7F3),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFEDF2EC),
    surfaceContainerHigh = Color(0xFFE6ECE6),
    surfaceContainerHighest = Color(0xFFDFE6E0),
    outlineVariant = Color(0xFFDDE4DD),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF8CD5AE),
    onPrimary = Color(0xFF00391F),
    primaryContainer = Color(0xFF00522F),
    onPrimaryContainer = Color(0xFFA8F2C9),
    tertiary = Color(0xFFFFB4A9),
    tertiaryContainer = Color(0xFF8C1D18),
    onTertiaryContainer = Color(0xFFFFDAD5),
    secondaryContainer = Color(0xFF2E4A3B),
    background = Color(0xFF0F1411),
    surface = Color(0xFF0F1411),
    surfaceContainerLowest = Color(0xFF0A0F0C),
    surfaceContainerLow = Color(0xFF171D19),
    surfaceContainer = Color(0xFF1B211D),
    surfaceContainerHigh = Color(0xFF252B27),
    surfaceContainerHighest = Color(0xFF303632),
    outlineVariant = Color(0xFF3A433D),
)

/** Sale prices are drawn in the tertiary (red) color. */
@Composable
fun PriceCheckTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
