package com.danycli.gitstreakwidget

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class WidgetDaysTest {

    private val today = LocalDate.of(2026, 11, 17)

    @Test
    fun `strip starts today and walks backwards`() {
        assertEquals(
            listOf(
                LocalDate.of(2026, 11, 17),
                LocalDate.of(2026, 11, 16),
                LocalDate.of(2026, 11, 15),
                LocalDate.of(2026, 11, 14),
                LocalDate.of(2026, 11, 13),
                LocalDate.of(2026, 11, 12)
            ),
            recentDays(today)
        )
    }

    @Test
    fun `strip size matches the number of widget columns`() {
        assertEquals(6, DAY_COLUMNS)
        assertEquals(DAY_COLUMNS, recentDays(today).size)
    }

    @Test
    fun `strip crosses month boundaries`() {
        assertEquals(
            listOf(
                LocalDate.of(2026, 12, 2),
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 11, 30),
                LocalDate.of(2026, 11, 29),
                LocalDate.of(2026, 11, 28),
                LocalDate.of(2026, 11, 27)
            ),
            recentDays(LocalDate.of(2026, 12, 2))
        )
    }
}
