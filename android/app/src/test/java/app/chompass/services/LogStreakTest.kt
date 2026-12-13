package app.chompass.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LogStreakTest {
    private val today = LocalDate.of(2026, 12, 13)
    private fun back(n: Long) = today.minusDays(n)
    private fun days(vararg back: Long) = back.map { today.minusDays(it) }.toSet()

    @Test
    fun noData_isZero() {
        val s = computeLogStreak(emptySet(), emptySet(), today)
        assertEquals(0, s.current)
        assertEquals(0, s.best)
        assertFalse(s.todayLogged)
        assertEquals(7, s.lastSevenDays.size)
        assertEquals(today, s.lastSevenDays.last().first)
    }

    @Test
    fun todayLogged_countsToday() {
        val s = computeLogStreak(days(0, 1, 2), emptySet(), today)
        assertEquals(3, s.current)
        assertTrue(s.todayLogged)
    }

    @Test
    fun todayEmpty_doesNotBreakBeforeMidnight() {
        val s = computeLogStreak(days(1, 2, 3), emptySet(), today)
        assertEquals(3, s.current)
        assertFalse(s.todayLogged)
    }

    @Test
    fun emptyPastDay_breaks() {
        val s = computeLogStreak(days(0, 1, 3, 4, 5, 6), emptySet(), today)
        assertEquals(2, s.current)
        assertEquals(4, s.best)
    }

    @Test
    fun untrackedDay_isSkipped() {
        val s = computeLogStreak(days(0, 1, 3, 4), setOf(back(2)), today)
        assertEquals(4, s.current)
        assertEquals(StreakDayState.UNTRACKED, s.lastSevenDays[4].second)
    }

    @Test
    fun yesterdayEmpty_resetsToZeroUntilToday() {
        val s = computeLogStreak(days(2, 3), emptySet(), today)
        assertEquals(0, s.current)
        assertEquals(2, s.best)
    }

    @Test
    fun lastSevenDays_oldestFirst() {
        val s = computeLogStreak(days(0, 6), emptySet(), today)
        assertEquals(back(6) to StreakDayState.LOGGED, s.lastSevenDays.first())
        assertEquals(StreakDayState.EMPTY, s.lastSevenDays[1].second)
        assertEquals(today to StreakDayState.LOGGED, s.lastSevenDays.last())
    }
}
