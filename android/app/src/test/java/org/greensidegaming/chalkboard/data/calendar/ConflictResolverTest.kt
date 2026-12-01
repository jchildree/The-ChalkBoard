package org.greensidegaming.chalkboard.data.calendar

import org.junit.Assert.assertEquals
import org.junit.Test

class ConflictResolverTest {

    private fun byId(list: List<ScheduledEvent>, id: String): ScheduledEvent =
        list.first { it.id == id }

    @Test
    fun noOverlapLeavesListUnchanged() {
        val existing = listOf(
            ScheduledEvent(id = "a", startsAt = 0, endsAt = 100, priority = 0),
        )
        val added = ScheduledEvent(id = "hi", startsAt = 200, endsAt = 300, priority = 1)

        val result = resolveConflicts(existing, added)

        val a = byId(result, "a")
        assertEquals(0, a.startsAt)
        assertEquals(100, a.endsAt)
        assertEquals(false, a.autoShifted)
        assertEquals(2, result.size)
    }

    @Test
    fun lowerPriorityOverlapIsShiftedAfterAddedWithDurationPreserved() {
        val existing = listOf(
            ScheduledEvent(id = "meal", startsAt = 100, endsAt = 400, priority = 0),
        )
        val added = ScheduledEvent(id = "appt", startsAt = 200, endsAt = 500, priority = 1)

        val result = resolveConflicts(existing, added)

        val meal = byId(result, "meal")
        assertEquals(500, meal.startsAt)
        assertEquals(800, meal.endsAt)
        assertEquals(true, meal.autoShifted)

        val appt = byId(result, "appt")
        assertEquals(200, appt.startsAt)
        assertEquals(500, appt.endsAt)
        assertEquals(false, appt.autoShifted)
    }

    @Test
    fun equalPriorityOverlapIsNotShifted() {
        val existing = listOf(
            ScheduledEvent(id = "other", startsAt = 100, endsAt = 400, priority = 1),
        )
        val added = ScheduledEvent(id = "appt", startsAt = 200, endsAt = 500, priority = 1)

        val result = resolveConflicts(existing, added)

        val other = byId(result, "other")
        assertEquals(100, other.startsAt)
        assertEquals(400, other.endsAt)
        assertEquals(false, other.autoShifted)
    }

    @Test
    fun shiftCascadesIntoNextLowerPriorityEvent() {
        val existing = listOf(
            ScheduledEvent(id = "meal", startsAt = 100, endsAt = 450, priority = 0),
            ScheduledEvent(id = "chores", startsAt = 400, endsAt = 600, priority = 0),
        )
        val added = ScheduledEvent(id = "appt", startsAt = 200, endsAt = 500, priority = 1)

        val result = resolveConflicts(existing, added)

        val meal = byId(result, "meal")
        assertEquals(500, meal.startsAt)
        assertEquals(850, meal.endsAt)
        assertEquals(true, meal.autoShifted)

        val chores = byId(result, "chores")
        assertEquals(850, chores.startsAt)
        assertEquals(1050, chores.endsAt)
        assertEquals(true, chores.autoShifted)

        val appt = byId(result, "appt")
        assertEquals(200, appt.startsAt)
        assertEquals(500, appt.endsAt)
        assertEquals(false, appt.autoShifted)
    }
}
