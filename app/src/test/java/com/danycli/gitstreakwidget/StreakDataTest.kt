package com.danycli.gitstreakwidget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class StreakDataTest {

    private val today = LocalDate.of(2026, 12, 25)

    private fun data(vararg daysAgo: Pair<Int, Int>) =
        StreakData(daysAgo.associate { (ago, count) -> today.minusDays(ago.toLong()) to count })

    @Test
    fun `today counts as soon as it has a contribution`() {
        assertEquals(3, data(0 to 1, 1 to 4, 2 to 2).streakAsOf(today))
    }

    @Test
    fun `an empty today does not break the streak yet`() {
        val data = data(1 to 4, 2 to 2)
        assertEquals(2, data.streakAsOf(today))
        assertFalse(data.committedOn(today))
    }

    @Test
    fun `cached data does not claim today is done after midnight`() {
        val data = data(0 to 5, 1 to 1)
        val tomorrow = today.plusDays(1)
        assertTrue(data.committedOn(today))
        assertFalse(data.committedOn(tomorrow))
        assertEquals(2, data.streakAsOf(tomorrow))
        assertEquals(0, data.streakAsOf(today.plusDays(2)))
    }

    @Test
    fun `longest streak spans gaps correctly`() {
        assertEquals(4, data(0 to 1, 2 to 1, 3 to 1, 4 to 1, 5 to 1, 9 to 1).longestStreak())
        assertEquals(0, StreakData(emptyMap()).longestStreak())
    }

    @Test
    fun `levels follow the quartiles`() {
        val data = data(0 to 1, 1 to 2, 2 to 3, 3 to 40)
        assertEquals(listOf(1, 2, 3, 4, 0), (0..4).map { data.levelOn(today.minusDays(it.toLong())) })
    }

    @Test
    fun `json round trip keeps counts and time`() {
        val data = data(0 to 26, 1 to 9).copy(fetchedAt = 1234L)
        assertEquals(data, StreakData.fromJson(data.toJson()))
    }

    @Test
    fun `the cache of version 1_1 is still readable`() {
        val old = """{"streakCount":2,"committedToday":true,
            "history":{"2026-12-25":true,"2026-12-24":true,"2026-12-23":false}}"""
        val data = StreakData.fromJson(old)!!
        assertEquals(2, data.streakAsOf(today))
        // Without a time it counts as stale, so it is replaced on the next refresh.
        assertEquals(0L, data.fetchedAt)
    }

    @Test
    fun `broken json is ignored`() = assertNull(StreakData.fromJson("{nope"))
}
