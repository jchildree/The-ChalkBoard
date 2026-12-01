package org.greensidegaming.chalkboard.data.cookbook

import org.junit.Assert.assertEquals
import org.junit.Test

class RecipeScalerTest {
    private fun sample() = ParsedRecipeDto(
        ingredients = listOf(
            ParsedIngredientDto(name = "flour", quantity = 2.0, unit = "cup"),
            ParsedIngredientDto(name = "salt", quantity = 0.0, unit = ""),
        ),
        cookware = listOf(ParsedCookwareDto(name = "bowl", quantity = 1.0)),
        timers = listOf(ParsedTimerDto(name = "", seconds = 600.0, raw = "10 min")),
        steps = listOf("Mix."),
        servings = 4,
    )

    @Test
    fun scalesQuantityByFactor() {
        val out = scaleParsed(sample(), 1.5)
        assertEquals(3.0, out.ingredients[0].quantity, 1e-9)
        assertEquals(1.5, out.cookware[0].quantity, 1e-9)
    }

    @Test
    fun leavesUnquantifiedAtZero() {
        val out = scaleParsed(sample(), 1.5)
        assertEquals(0.0, out.ingredients[1].quantity, 1e-9)
    }

    @Test
    fun factorZeroIsNoOp() {
        val src = sample()
        val out = scaleParsed(src, 0.0)
        assertEquals(src, out)
    }

    @Test
    fun leavesTimersAndStepsUnchanged() {
        val out = scaleParsed(sample(), 2.0)
        assertEquals(600.0, out.timers[0].seconds, 1e-9)
        assertEquals(listOf("Mix."), out.steps)
        assertEquals(4, out.servings)
    }
}
