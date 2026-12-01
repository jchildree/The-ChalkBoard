package org.greensidegaming.chalkboard.data.cookbook.allergen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
        assertTrue(all.contains("dairy"))
        assertTrue(all.contains("gluten"))
        assertTrue(all.contains("soy"))
        assertEquals(all.distinct(), all)
        assertEquals(all.sorted(), all)
    }

    @Test
    fun allAllergensIncludesCanonicalPeanutAndExcludesNone() {
        val all = allAllergens(listOf(listOf("none", "dairy")))
        assertTrue(all.contains("peanut"))
        assertFalse(all.contains("none"))
    }
}
