package com.chalkboard.app.data.cookbook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PantryMatchTest {

    @Test
    fun matchesExactAndPartialNames() {
        val ingredients = listOf("spaghetti", "canned tomatoes", "garlic", "parmesan")
        val pantry = listOf("Spaghetti", "tomatoes", "Garlic")
        assertEquals(
            setOf("spaghetti", "canned tomatoes", "garlic"),
            pantryMatch(ingredients, pantry),
        )
    }

    @Test
    fun emptyPantryMatchesNothing() {
        assertEquals(emptySet<String>(), pantryMatch(listOf("eggs"), emptyList()))
    }

    @Test
    fun blankNamesIgnored() {
        assertEquals(emptySet<String>(), pantryMatch(listOf("eggs"), listOf(" ", "")))
    }

    @Test
    fun waterAndIceAreAlwaysStocked() {
        val free = listOf("water", "Warm water", "ice cubes", "2 cups boiling water", "water, divided")
        assertEquals(free.toSet(), pantryMatch(free, emptyList()))
        assertTrue(free.all { hasEnough(it, 3.0, "", emptyList()) })
        val bought = listOf("coconut water", "water chestnuts", "rose water", "rice", "ice cream")
        assertEquals(emptySet<String>(), pantryMatch(bought, emptyList()))
    }
}
