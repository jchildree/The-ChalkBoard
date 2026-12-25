package org.greensidegaming.chalkboard.data.cookbook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MealModeTest {
    private fun dish(id: String, lengths: List<Long>, step: Int = 0, running: Long? = null, ringing: Boolean = false) =
        DishState(id, lengths, step, running, ringing)

    @Test
    fun untimedStepsShareWhatTheTimersLeave() {
        assertEquals(listOf(300L, 1200L, 300L), stepLengths(listOf(null, 1200L, null), totalMinutes = 30))
    }

    @Test
    fun untimedStepsGetAFloorWhenTimersFillTheRecipe() {
        assertEquals(listOf(120L, 1200L), stepLengths(listOf(null, 1200L), totalMinutes = 10))
    }

    @Test
    fun aRecipeWithNoTotalGivesEachStepFiveMinutes() {
        assertEquals(listOf(300L, 300L), stepLengths(listOf(null, null), totalMinutes = 0))
    }

    @Test
    fun aChoiceOfSettingsIsNotAddedUp() {
        assertEquals(21600L, timedSeconds(extractTimers("Cook on high for 6 hours or low for 10 hours.")))
        assertNull(timedSeconds(extractTimers("Chop the onion.")))
    }

    @Test
    fun theLongestDishStartsAndTheShortOneCanWait() {
        val dishes = listOf(dish("salad", listOf(600)), dish("roast", listOf(2100)))
        assertEquals("roast", nextDish(dishes))
        assertEquals(1500L, waitSeconds(dishes[0], dishes))
    }

    @Test
    fun aRunningTimerMovesOnAndARingingOneCallsBack() {
        val salad = dish("salad", listOf(600))
        assertEquals("salad", nextDish(listOf(dish("roast", listOf(2100), running = 2000), salad)))
        assertEquals("roast", nextDish(listOf(salad, dish("roast", listOf(2100), ringing = true))))
    }

    @Test
    fun withEveryPotOnShowTheOneThatEndsFirst() {
        assertEquals("b", nextDish(listOf(dish("a", listOf(900), running = 500), dish("b", listOf(900), running = 100))))
    }

    @Test
    fun nothingIsNextWhenEveryDishIsDone() {
        assertNull(nextDish(listOf(dish("a", listOf(60), step = 1))))
    }
}
