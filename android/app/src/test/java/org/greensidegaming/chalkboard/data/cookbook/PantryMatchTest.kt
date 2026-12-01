package org.greensidegaming.chalkboard.data.cookbook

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

    @Test
    fun differentItemsSharingAWordDoNotMatch() {
        val pantry = listOf("Butter", "Milk", "Rice", "Garlic", "Chicken broth", "Black pepper", "Sugar")
        val others = listOf(
            "peanut butter", "coconut milk", "rice vinegar", "garlic powder", "chicken", "bell pepper",
            "brown sugar",
        )
        assertEquals(emptySet<String>(), pantryMatch(others, pantry))
    }

    @Test
    fun wordingDifferencesStillMatch() {
        val pantry = listOf(
            "butter", "Whole milk", "Eggs", "All-purpose flour", "Garlic", "Olive oil", "Black pepper",
            "Salt", "Potatoes", "Chicken broth",
        )
        val lines = listOf(
            "1 stick unsalted butter, softened", "1/2 cup milk", "2 large eggs", "500g flour",
            "2 cloves garlic", "oil", "pepper", "kosher salt to taste", "2 lbs potato",
            "1 (14 oz) can chicken stock", "butter or margarine",
        )
        assertEquals(lines.toSet(), pantryMatch(lines, pantry))
    }
}
