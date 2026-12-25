package com.danycli.gitstreakwidget.ui.theme

import androidx.compose.ui.graphics.Color

// Same values as res/values/colors.xml, which the widget uses.
val Background = Color(0xFF0D1117)
val Surface = Color(0xFF161B22)
val Outline = Color(0xFF30363D)
val TextPrimary = Color(0xFFF0F6FC)
val TextMuted = Color(0xFF9198A1)
val Green = Color(0xFF3FB950)
val GreenButton = Color(0xFF238636)
val Amber = Color(0xFFE3B341)
val Danger = Color(0xFFFF7B72)

/** The shades of GitHub's contribution graph, from no contributions to the most. */
val GraphLevels = listOf(
    Color(0xFF21262D),
    Color(0xFF0E4429),
    Color(0xFF006D32),
    Color(0xFF26A641),
    Color(0xFF39D353)
)
