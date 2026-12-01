package org.greensidegaming.chalkboard.ui.cookbook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.greensidegaming.chalkboard.data.cookbook.ParsedRecipeDto
import org.greensidegaming.chalkboard.data.cookbook.RecipeEntity
import org.junit.Test

class RecipeVisualTest {
    private val plate = "\uD83C\uDF7D"

    @Test
    fun specificRulesWinOverGeneric() {
        assertEquals("\uD83C\uDF2E", recipeEmoji("Beef Tacos"))
        assertEquals("\uD83C\uDF72", recipeEmoji("Chicken Soup"))
        assertEquals("\uD83C\uDF54", recipeEmoji("Veggie Burger"))
        assertEquals("\uD83C\uDF5A", recipeEmoji("Fried Rice"))
        assertEquals("\uD83D\uDC1F", recipeEmoji("Teriyaki Salmon"))
        assertEquals("\uD83C\uDF72", recipeEmoji("Dal"))
    }

    @Test
    fun unknownTitleFallsBackToPlate() {
        assertEquals(plate, recipeEmoji("Mystery Casserole"))
        assertEquals(plate, recipeEmoji("Medal of honor"))
    }

    @Test
    fun gradientIndexIsStableAndInRange() {
        val ids = listOf("seed-a", "seed-b", "", "x".repeat(50), "\uFFFF")
        ids.forEach {
            assertEquals(recipeGradientIndex(it), recipeGradientIndex(it))
            assertTrue(recipeGradientIndex(it) in 0..5)
        }
    }

    private fun recipe(src: String, parsed: ParsedRecipeDto? = null) = RecipeEntity(
        id = "r", title = "t", description = "", minutes = 1, ingredients = emptyList(),
        steps = emptyList(), allergens = emptyList(), cuisine = "", protein = "",
        cookSource = src, parsed = parsed, updatedTs = 0, deleted = false, rowVersion = 0,
    )

    @Test
    fun servingsReadFromParsedThenHeaderThenZero() {
        assertEquals(6, recipeServings(recipe(">> servings: 2", ParsedRecipeDto(servings = 6))))
        assertEquals(4, recipeServings(recipe(">> servings: 4\n>> time: 10 minutes\n\nBoil @water{}.")))
        assertEquals(0, recipeServings(recipe("no header")))
    }
}
