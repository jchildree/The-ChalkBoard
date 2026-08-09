package com.chalkboard.app.data.cookbook

import org.junit.Assert.assertEquals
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
}
