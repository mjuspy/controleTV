package com.mjuspy.controlegastos.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ExpenseColor = Color(0xFFE5484D)
val IncomeColor = Color(0xFF1F9D78)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1F9D78),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5F2E8),
    onPrimaryContainer = Color(0xFF0B3D2E),
    background = Color(0xFFF6F7FB),
    onBackground = Color(0xFF14161B),
    surface = Color.White,
    onSurface = Color(0xFF14161B),
    surfaceVariant = Color(0xFFE8EBF2),
    onSurfaceVariant = Color(0xFF5B6272),
    outline = Color(0xFFC4C9D4),
    outlineVariant = Color(0xFFE1E4EC),
    surfaceContainerLow = Color(0xFFF9FAFC),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF0F2F7),
    surfaceContainerHighest = Color(0xFFE8EBF2),
    error = Color(0xFFD13438),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF3DD6A5),
    onPrimary = Color(0xFF00382A),
    primaryContainer = Color(0xFF14463A),
    onPrimaryContainer = Color(0xFFBFF3E2),
    background = Color(0xFF0F1115),
    onBackground = Color(0xFFE8EAF0),
    surface = Color(0xFF171A21),
    onSurface = Color(0xFFE8EAF0),
    surfaceVariant = Color(0xFF262B36),
    onSurfaceVariant = Color(0xFF9AA1B1),
    outline = Color(0xFF3A4150),
    outlineVariant = Color(0xFF2A2F3B),
    surfaceContainerLow = Color(0xFF13161C),
    surfaceContainer = Color(0xFF171A21),
    surfaceContainerHigh = Color(0xFF1E222B),
    surfaceContainerHighest = Color(0xFF262B36),
    error = Color(0xFFFF6B6B),
)

@Composable
fun GastosTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
