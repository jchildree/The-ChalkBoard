package org.greensidegaming.chalkboard.data.mealplan

import org.junit.Assert.assertEquals
import org.junit.Test

class TonightIdTest {
    private fun entry(date: String, type: String, deleted: Boolean = false) =
        MealPlanEntry("1", "planned", date, type, 2, 0L, deleted, 0L)

    @Test
    fun todaysPlannedDinnerWinsOverThePin() {
        assertEquals("planned", tonightId(listOf(entry("2026-11-28", "dinner")), "2026-11-28", "pin"))
    }

    @Test
    fun otherDaysMealsAndDeletedEntriesFallBackToThePin() {
        val entries = listOf(
            entry("2026-11-29", "dinner"),
            entry("2026-11-28", "lunch"),
            entry("2026-11-28", "dinner", deleted = true),
        )
        assertEquals("pin", tonightId(entries, "2026-11-28", "pin"))
    }
}
