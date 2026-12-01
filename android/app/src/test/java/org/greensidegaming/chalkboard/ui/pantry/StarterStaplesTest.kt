package org.greensidegaming.chalkboard.ui.pantry

import org.greensidegaming.chalkboard.data.cookbook.hasEnough
import org.greensidegaming.chalkboard.ui.components.DefaultCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StarterStaplesTest {

    @Test
    fun staplesAreUniqueAndUseKnownCategories() {
        assertEquals(StarterStaples.size, StarterStaples.map { it.name.lowercase() }.toSet().size)
        assertTrue(StarterStaples.all { it.category in DefaultCategories })
    }

    @Test
    fun ownedStaplesAreLeftOutByExactName() {
        val missing = missingStaples(listOf(" butter ", "Peanut butter", "Oat milk")).map { it.name }
        assertFalse("Butter" in missing)
        assertTrue("Milk" in missing)
        assertEquals(StarterStaples.size - 1, missing.size)
    }

    @Test
    fun staplesNeverIncludeAlwaysStockedItems() {
        assertFalse(StarterStaples.any { hasEnough(it.name, 0.0, "", emptyList()) })
    }
}
