package com.danycli.gitstreakwidget

import org.json.JSONObject
import java.time.LocalDate

/**
 * Contribution counts per day, plus when they were fetched.
 *
 * Everything that depends on "today" (the streak, whether today counts) is computed when it is
 * asked for and never stored. A cached copy therefore stays correct after midnight, instead of
 * claiming "committed today" about yesterday.
 */
data class StreakData(
    val counts: Map<LocalDate, Int>,
    val fetchedAt: Long = 0L
) {
    private val sortedActiveCounts: List<Int> by lazy { counts.values.filter { it > 0 }.sorted() }

    fun contributionsOn(date: LocalDate): Int = counts[date] ?: 0

    fun committedOn(date: LocalDate): Boolean = contributionsOn(date) > 0

    /** Days in a row up to [today]. An empty today does not break the streak until the day is over. */
    fun streakAsOf(today: LocalDate): Int {
        var day = if (committedOn(today)) today else today.minusDays(1)
        var streak = 0
        while (committedOn(day)) {
            streak++
            day = day.minusDays(1)
        }
        return streak
    }

    fun longestStreak(): Int {
        var longest = 0
        var current = 0
        var previous: LocalDate? = null
        for (day in counts.filterValues { it > 0 }.keys.sorted()) {
            current = if (previous?.plusDays(1) == day) current + 1 else 1
            longest = maxOf(longest, current)
            previous = day
        }
        return longest
    }

    fun totalSince(from: LocalDate): Int = counts.entries.sumOf { (day, n) -> if (day < from) 0 else n }

    fun activeDaysSince(from: LocalDate): Int = counts.count { (day, n) -> n > 0 && day >= from }

    /** Shade 0..4 of a day in the contribution graph, by quartile of the user's own active days. */
    fun levelOn(date: LocalDate): Int {
        val count = contributionsOn(date)
        if (count <= 0) return 0
        val active = sortedActiveCounts
        val below = active.binarySearch { if (it < count) -1 else 1 }.let { -it - 1 }
        return 1 + (below * 4 / active.size).coerceAtMost(3)
    }

    fun toJson(): String {
        val days = JSONObject()
        counts.forEach { (date, count) -> if (count > 0) days.put(date.toString(), count) }
        return JSONObject().put("fetchedAt", fetchedAt).put("days", days).toString()
    }

    companion object {
        fun fromJson(json: String): StreakData? = try {
            val root = JSONObject(json)
            val counts = mutableMapOf<LocalDate, Int>()
            val days = root.optJSONObject("days")
            if (days != null) {
                for (key in days.keys()) counts[LocalDate.parse(key)] = days.getInt(key)
            } else {
                // Cache written by v1.1 and older, which only knew whether a day had commits.
                val history = root.getJSONObject("history")
                for (key in history.keys()) {
                    if (history.getBoolean(key)) counts[LocalDate.parse(key)] = 1
                }
            }
            StreakData(counts, root.optLong("fetchedAt", 0L))
        } catch (e: Exception) {
            null
        }
    }
}
