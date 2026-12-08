package com.mjuspy.controletv.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object Palette {
    val background = Color(0xFF0E1014)
    val surface = Color(0xFF171A20)
    val key = Color(0xFF242830)
    val keyPressed = Color(0xFF323744)
    val onKey = Color(0xFFE8EAF0)
    val muted = Color(0xFF8A90A0)
    val accent = Color(0xFF7C8CFF)
    val power = Color(0xFFE5484D)
    val online = Color(0xFF3DD68C)
    val waiting = Color(0xFFF5B83D)
}

@Composable
fun ControleTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Palette.accent,
            onPrimary = Color.White,
            secondary = Palette.accent,
            background = Palette.background,
            onBackground = Palette.onKey,
            surface = Palette.surface,
            onSurface = Palette.onKey,
            surfaceVariant = Palette.key,
            onSurfaceVariant = Palette.muted,
            surfaceContainer = Palette.surface,
            surfaceContainerHigh = Palette.key,
            surfaceContainerHighest = Palette.key,
            outline = Palette.keyPressed,
            outlineVariant = Palette.key,
        ),
        content = content,
    )
}
