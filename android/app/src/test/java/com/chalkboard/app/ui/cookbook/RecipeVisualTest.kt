package com.chalkboard.app.ui.cookbook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
}
