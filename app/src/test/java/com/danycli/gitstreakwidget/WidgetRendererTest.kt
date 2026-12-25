package com.danycli.gitstreakwidget

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class WidgetRendererTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val today = LocalDate.of(2026, 12, 25)

    private fun inflate(state: StreakState, size: WidgetSize): View =
        WidgetRenderer(context, state, today).streakView(size).apply(context, FrameLayout(context))

    @Test
    fun `every design inflates and shows the streak`() {
        val state = StreakState("octocat", data = StreakData(mapOf(today.minusDays(1) to 2)))
        for (size in WidgetSize.entries) {
            val view = inflate(state, size)
            assertEquals("1", view.findViewById<TextView>(R.id.streak_count).text)
            val status = view.findViewById<TextView>(R.id.status)?.text ?: view.contentDescription
            assertTrue("$size: $status", "ommit" in status)
        }
    }

    @Test
    fun `signed in without data shows why instead of a zero`() {
        val view = inflate(StreakState("octocat", error = FetchError.OFFLINE), WidgetSize.WEEK)
        assertEquals("–", view.findViewById<TextView>(R.id.streak_count).text)
        assertEquals("No internet connection", view.findViewById<TextView>(R.id.status).text)
    }

    @Test
    fun `the design follows the room`() {
        assertEquals(WidgetSize.ROW, WidgetSize.of(320, 60))
        assertEquals(WidgetSize.SQUARE, WidgetSize.of(150, 180))
        assertEquals(WidgetSize.WEEK, WidgetSize.of(320, 180))
        assertEquals(WidgetSize.TINY, WidgetSize.of(110, 40))
    }

    @Test
    fun `the strip ends today and crosses months`() {
        val days = recentDays(LocalDate.of(2026, 12, 2))
        assertEquals(DAY_COLUMNS, days.size)
        assertEquals(LocalDate.of(2026, 11, 26), days.first())
        assertEquals(LocalDate.of(2026, 12, 2), days.last())
    }
}
