package com.danycli.gitstreakwidget.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.danycli.gitstreakwidget.R
import com.danycli.gitstreakwidget.StreakData
import com.danycli.gitstreakwidget.ui.theme.GraphLevels
import com.danycli.gitstreakwidget.ui.theme.TextMuted
import com.danycli.gitstreakwidget.ui.theme.TextPrimary
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

internal const val GRAPH_WEEKS = 53

/** The Sunday that GitHub's graph starts on, 53 weeks including the current one. */
internal fun graphStart(today: LocalDate): LocalDate =
    today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY)).minusWeeks(GRAPH_WEEKS - 1L)

/** A year of contributions, one column a week, scrolled to today. */
@Composable
fun ContributionGraph(
    data: StreakData,
    today: LocalDate,
    selected: LocalDate?,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val cell = 14.dp
    val pitch = 17.dp
    val labels = 20.dp
    val start = graphStart(today)
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = TextMuted)
    val description = stringResource(R.string.graph_description)
    val pitchPx = with(LocalDensity.current) { pitch.toPx() }
    val labelsPx = with(LocalDensity.current) { labels.toPx() }
    // One label where a month begins.
    val months = remember(start) {
        (0 until GRAPH_WEEKS).mapNotNull { week ->
            val day = start.plusWeeks(week.toLong())
            if (day.dayOfMonth <= 7) week to day.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()) else null
        }
    }

    Canvas(
        modifier
            .horizontalScroll(rememberScrollState(initial = Int.MAX_VALUE))
            .width(pitch * GRAPH_WEEKS - (pitch - cell))
            .height(labels + pitch * 7 - (pitch - cell))
            .semantics { contentDescription = description }
            .pointerInput(start, today) {
                detectTapGestures { tap ->
                    val row = ((tap.y - labelsPx) / pitchPx).toInt()
                    if (tap.y < labelsPx || row !in 0..6) return@detectTapGestures
                    val day = start.plusDays((tap.x / pitchPx).toInt() * 7L + row)
                    if (day <= today) onSelect(day)
                }
            }
    ) {
        for ((week, name) in months) {
            // A label at the very end would be cut off.
            if (week < GRAPH_WEEKS - 1) drawText(measurer, name, Offset(week * pitchPx, 0f), labelStyle)
        }
        val side = cell.toPx()
        val radius = CornerRadius(3.dp.toPx())
        for (index in 0 until GRAPH_WEEKS * 7) {
            val day = start.plusDays(index.toLong())
            if (day > today) break
            val topLeft = Offset(index / 7 * pitchPx, labelsPx + index % 7 * pitchPx)
            drawRoundRect(GraphLevels[data.levelOn(day)], topLeft, Size(side, side), radius)
            if (day == selected || (selected == null && day == today)) {
                val line = 1.5.dp.toPx()
                drawRoundRect(
                    TextPrimary,
                    topLeft + Offset(line / 2, line / 2),
                    Size(side - line, side - line),
                    radius,
                    Stroke(line)
                )
            }
        }
    }
}
