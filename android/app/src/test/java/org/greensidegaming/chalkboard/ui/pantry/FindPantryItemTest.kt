package org.greensidegaming.chalkboard.ui.pantry

import org.greensidegaming.chalkboard.data.inbox.PantryItemEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FindPantryItemTest {
    private val items = listOf(
        PantryItemEntity(id = "1", name = "Bread", category = "Bakery", quantity = 2, updatedAt = 0L),
        PantryItemEntity(id = "2", name = "Eggs", category = "Dairy", quantity = 12, updatedAt = 0L),
    )

    @Test
    fun matchesIgnoringCaseAndSpaces() {
        assertEquals("1", findPantryItem(items, "  bread ")?.id)
        assertEquals("2", findPantryItem(items, "EGGS")?.id)
    }

    @Test
    fun noMatchForBlankOrDifferentName() {
        assertNull(findPantryItem(items, ""))
        assertNull(findPantryItem(items, "Butter"))
        assertNull(findPantryItem(items, "Egg"))
    }
}
