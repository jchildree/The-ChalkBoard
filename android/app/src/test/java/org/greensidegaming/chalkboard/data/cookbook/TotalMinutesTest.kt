package org.greensidegaming.chalkboard.data.cookbook

import org.junit.Assert.assertEquals
import org.junit.Test

class TotalMinutesTest {
    private fun recipe(
        minutes: Int = 0,
        steps: List<String> = emptyList(),
        parsed: ParsedRecipeDto? = null,
    ) = RecipeEntity(
        id = "r", title = "t", description = "", minutes = minutes, ingredients = emptyList(),
        steps = steps, allergens = emptyList(), cuisine = "", protein = "", parsed = parsed,
        updatedTs = 0, deleted = false, rowVersion = 0,
    )

    @Test
    fun storedMinutesWin() {
        assertEquals(25, recipe(minutes = 25, steps = listOf("Bake 60 minutes")).totalMinutes())
    }

    @Test
    fun parsedTimersAreAddedUp() {
        val parsed = ParsedRecipeDto(timers = listOf(ParsedTimerDto("a", 600.0), ParsedTimerDto("b", 1200.0)))
        assertEquals(30, recipe(parsed = parsed, steps = listOf("Bake 5 minutes")).totalMinutes())
    }

    @Test
    fun fallsBackToDurationsInSteps() {
        val steps = listOf("Brown the butter 8 minutes", "Chill 1 hour", "Bake 12 minutes")
        assertEquals(80, recipe(steps = steps).totalMinutes())
    }

    @Test
    fun usesParsedStepsWhenPresent() {
        val parsed = ParsedRecipeDto(steps = listOf("Rest 15 minutes"))
        assertEquals(15, recipe(parsed = parsed, steps = listOf("Bake 99 minutes")).totalMinutes())
    }

    @Test
    fun secondsRoundUpAndNothingFoundIsZero() {
        assertEquals(1, recipe(steps = listOf("Whisk 30 seconds")).totalMinutes())
        assertEquals(0, recipe(steps = listOf("Mix well")).totalMinutes())
    }
}
