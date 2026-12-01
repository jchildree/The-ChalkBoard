package org.greensidegaming.chalkboard.data.inbox.ocr

import org.greensidegaming.chalkboard.data.inbox.PantryItemEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class PantryRestockTest {

    private fun pantry(vararg pairs: Pair<String, Int>) =
        pairs.map { (name, qty) -> PantryItemEntity(id = name, name = name, category = "c", quantity = qty, updatedAt = 0) }

    @Test
    fun existingItemGetsIncremented() {
        val result = restockPantry(
            existing = pantry("Milk" to 1),
            items = listOf(OcrLineItem("milk", 2, "gal", 399)),
            now = 5,
            newId = { "new" },
        )
        assertEquals(1, result.size)
        assertEquals("Milk", result[0].name)
        assertEquals(3, result[0].quantity)
        assertEquals(5, result[0].updatedAt)
    }

    @Test
    fun unknownItemIsAddedAsNew() {
        val result = restockPantry(
            existing = pantry("Milk" to 1),
            items = listOf(OcrLineItem("Eggs", 1, "dozen", 450)),
            now = 5,
            newId = { "generated" },
        )
        assertEquals(1, result.size)
        assertEquals("generated", result[0].id)
        assertEquals("Eggs", result[0].name)
        assertEquals(1, result[0].quantity)
    }

    @Test
    fun blankNameIsSkipped() {
        val result = restockPantry(
            existing = emptyList(),
            items = listOf(OcrLineItem("   ", 3, "", 0)),
            now = 5,
            newId = { "x" },
        )
        assertEquals(0, result.size)
    }
}
