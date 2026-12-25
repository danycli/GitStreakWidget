package com.danycli.gitstreakwidget.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ColorScheme = darkColorScheme(
    primary = Green,
    onPrimary = Background,
    primaryContainer = GreenButton,
    onPrimaryContainer = Color.White,
    background = Background,
    onBackground = TextPrimary,
    surface = Background,
    onSurface = TextPrimary,
    onSurfaceVariant = TextMuted,
    surfaceContainer = Surface,
    surfaceContainerHigh = Surface,
    surfaceContainerHighest = Outline,
    outline = Outline,
    outlineVariant = Outline,
    error = Danger,
    onError = Background
)

/** Always dark, like the widget and GitHub's own graph colours. */
@Composable
fun GitStreakWidgetTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ColorScheme, content = content)
}
