package org.greensidegaming.chalkboard.data.health

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class WalkStreakTest {

    private val today = LocalDate.of(2026, 8, 9)

    @Test
    fun emptyListIsZero() {
        assertEquals(0, currentStreak(emptyList(), today))
    }

    @Test
    fun consecutiveDaysEndingTodayCount() {
        val days = listOf(
            today,
            today.minusDays(1),
            today.minusDays(2),
        )
        assertEquals(3, currentStreak(days, today))
    }

    @Test
    fun gapBreaksStreak() {
        val days = listOf(
            today,
            today.minusDays(1),
            today.minusDays(3),
        )
        assertEquals(2, currentStreak(days, today))
    }

    @Test
    fun todayWithoutWalkButYesterdayHasWalkCountsPriorRun() {
        val days = listOf(
            today.minusDays(1),
            today.minusDays(2),
        )
        assertEquals(2, currentStreak(days, today))
    }

    @Test
    fun neitherTodayNorYesterdayIsZero() {
        val days = listOf(
            today.minusDays(2),
            today.minusDays(3),
        )
        assertEquals(0, currentStreak(days, today))
    }

    @Test
    fun duplicateDaysAreDeDuplicated() {
        val days = listOf(
            today,
            today,
            today.minusDays(1),
            today.minusDays(1),
        )
        assertEquals(2, currentStreak(days, today))
    }

    @Test
    fun weekSummaryCountsOnlyInWindowAndSumsMiles() {
        val weekStart = LocalDate.of(2026, 8, 3)
        val days = listOf(
            weekStart.minusDays(1),
            weekStart,
            weekStart.plusDays(3),
            weekStart.plusDays(6),
            weekStart.plusDays(7),
        )
        val miles = listOf(9.0, 1.0, 2.5, 3.0, 8.0)

        val summary = weekSummary(days, miles, weekStart)

        assertEquals(3, summary.walks)
        assertEquals(6.5, summary.totalMiles, 0.0001)
    }

    @Test
    fun weekSummaryEmptyIsZero() {
        val summary = weekSummary(emptyList(), emptyList(), today)
        assertEquals(0, summary.walks)
        assertEquals(0.0, summary.totalMiles, 0.0001)
    }
}
