package org.greensidegaming.chalkboard.data.tasks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset

class ChoresTest {
    private val monday = LocalDate.of(2026, 11, 30)

    private fun chore(days: Int) = TaskEntity(
        id = "1", name = "Bins", note = "", tag = "CHORE", done = false,
        createdAt = monday.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(), days = days,
    )

    @Test
    fun dueOnPickedWeekdaysFromTheDayItWasAdded() {
        val c = chore(dayBit(DayOfWeek.MONDAY) or dayBit(DayOfWeek.SUNDAY))
        assertTrue(choreDueOn(c, monday, ZoneOffset.UTC))
        assertTrue(choreDueOn(c, monday.plusDays(6), ZoneOffset.UTC))
        assertTrue(choreDueOn(c, monday.plusWeeks(5), ZoneOffset.UTC))
        assertFalse(choreDueOn(c, monday.plusDays(1), ZoneOffset.UTC))
        assertFalse(choreDueOn(c, monday.minusWeeks(1), ZoneOffset.UTC))
    }

    @Test
    fun tickingOneDayLeavesTheOthersAlone() {
        val once = toggleDoneDay("", monday)
        val twice = toggleDoneDay(once, monday.plusDays(1))
        assertEquals("2026-11-30,2026-12-01", twice)
        assertEquals("2026-12-01", toggleDoneDay(twice, monday))
        assertTrue(choreDoneOn(chore(1).copy(doneDays = twice), monday))
        assertFalse(choreDoneOn(chore(1).copy(doneDays = twice), monday.plusDays(2)))
    }
}
