package com.chalkboard.app.data.cookbook.allergen

import org.junit.Assert.assertEquals
import org.junit.Test

class AllergensTest {

    @Test
    fun avoidedInRecipeMatchesCaseInsensitively() {
        val warnings = avoidedInRecipe(listOf("Gluten", "dairy"), setOf("gluten"))
        assertEquals(listOf("Gluten"), warnings)
    }

    @Test
    fun noOverlapYieldsNoWarnings() {
        assertEquals(emptyList<String>(), avoidedInRecipe(listOf("soy"), setOf("gluten", "dairy")))
    }

    @Test
    fun allAllergensDedupesAndSorts() {
        val all = allAllergens(listOf(listOf("Gluten", "dairy"), listOf("gluten", ""), listOf("Soy")))
        assertEquals(listOf("dairy", "gluten", "soy"), all)
    }
}
