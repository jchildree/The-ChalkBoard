package org.greensidegaming.chalkboard.data.cookbook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RecipeRandomizerTest {

    private val pool = listOf(
        SpinRecipe(id = "r1", cuisine = "Italian", protein = "Chicken", minutes = 15),
        SpinRecipe(id = "r2", cuisine = "Italian", protein = "Beef", minutes = 30),
        SpinRecipe(id = "r3", cuisine = "Mexican", protein = "Chicken", minutes = 45),
        SpinRecipe(id = "r4", cuisine = "Mexican", protein = "Pork", minutes = 10),
        SpinRecipe(id = "r5", cuisine = "Thai", protein = "Tofu", minutes = 25),
        SpinRecipe(id = "r6", cuisine = "Thai", protein = "Chicken", minutes = 50),
    )

    @Test
    fun emptyListReturnsNull() {
        assertNull(spin(emptyList(), Random(1)))
    }

    @Test
    fun lockedReelsArePresentAndResolvedRecipeMatchesAllThree() {
        for (seed in 0L until 200L) {
            val result = spin(pool, Random(seed))
            assertNotNull("seed $seed produced null", result)
            result!!

            assertTrue(
                "cuisine ${result.cuisine} not present",
                pool.any { it.cuisine == result.cuisine },
            )
            assertTrue(
                "protein ${result.protein} not present",
                pool.any { it.protein == result.protein },
            )
            assertTrue(
                "cooktime ${result.cooktime} not present",
                pool.any { cooktimeOf(it.minutes) == result.cooktime },
            )

            val recipe = pool.first { it.id == result.recipeId }
            assertEquals(result.cuisine, recipe.cuisine)
            assertEquals(result.protein, recipe.protein)
            assertEquals(result.cooktime, cooktimeOf(recipe.minutes))
        }
    }

    @Test
    fun sameSeedProducesSameResult() {
        val a = spin(pool, Random(42))
        val b = spin(pool, Random(42))
        assertEquals(a, b)
    }

    @Test
    fun cooktimeBoundaries() {
        assertEquals(Cooktime.QUICK, cooktimeOf(19))
        assertEquals(Cooktime.MEDIUM, cooktimeOf(20))
        assertEquals(Cooktime.MEDIUM, cooktimeOf(40))
        assertEquals(Cooktime.LONG, cooktimeOf(41))
    }

    @Test
    fun singleRecipePoolAlwaysReturnsThatRecipe() {
        val one = listOf(SpinRecipe(id = "solo", cuisine = "Greek", protein = "Lamb", minutes = 35))
        for (seed in 0L until 50L) {
            val result = spin(one, Random(seed))
            assertNotNull(result)
            assertEquals("solo", result!!.recipeId)
            assertEquals("Greek", result.cuisine)
            assertEquals("Lamb", result.protein)
            assertEquals(Cooktime.MEDIUM, result.cooktime)
        }
    }

    @Test
    fun blankReelValuesAreIgnoredWhenAlternativesExist() {
        val mixed = listOf(
            SpinRecipe(id = "blank", cuisine = "", protein = "", minutes = 30),
            SpinRecipe(id = "named", cuisine = "Italian", protein = "Chicken", minutes = 30),
        )
        assertEquals(listOf("Italian"), presentCuisines(mixed))
        assertEquals(listOf("Chicken"), presentProteins(mixed))
    }

    @Test
    fun blankReelValueUsedWhenNothingElseExists() {
        val allBlank = listOf(
            SpinRecipe(id = "b1", cuisine = "", protein = "", minutes = 5),
        )
        val result = spin(allBlank, Random(7))
        assertNotNull(result)
        assertEquals("b1", result!!.recipeId)
        assertEquals("", result.cuisine)
        assertEquals("", result.protein)
    }
}
