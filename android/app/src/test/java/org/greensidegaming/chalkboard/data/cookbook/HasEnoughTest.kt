package org.greensidegaming.chalkboard.data.cookbook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HasEnoughTest {
    private val stock = listOf("Eggs" to 2, "Flour" to 1, "Milk" to 1, "Coconut milk" to 5)

    @Test
    fun countsMustCoverTheRecipe() {
        assertTrue(hasEnough("eggs", 2.0, "", stock))
        assertFalse(hasEnough("eggs", 3.0, "", stock))
    }

    @Test
    fun measuredAmountsOnlyNeedOneOnHand() {
        assertTrue(hasEnough("flour", 500.0, "g", stock))
        assertFalse(hasEnough("sugar", 1.0, "cup", stock))
    }

    @Test
    fun importedRecipesCountTheirParsedIngredients() {
        val recipe = RecipeEntity(
            id = "r", title = "t", description = "", minutes = 0, steps = emptyList(), allergens = emptyList(),
            ingredients = emptyList(), cuisine = "", protein = "", updatedTs = 0, deleted = false, rowVersion = 0,
            parsed = ParsedRecipeDto(ingredients = listOf(ParsedIngredientDto("eggs", 2.0), ParsedIngredientDto("sugar", 1.0))),
        )
        assertEquals(listOf(true, false), recipe.stockChecks(stock))
        assertEquals(listOf(false, false), recipe.stockChecks(stock, factor = 2.0))
    }

    @Test
    fun looseMatchesDoNotAddToAnExactOne() {
        assertFalse(hasEnough("milk", 3.0, "", stock))
    }
}
