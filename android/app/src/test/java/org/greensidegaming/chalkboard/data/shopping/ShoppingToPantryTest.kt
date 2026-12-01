package org.greensidegaming.chalkboard.data.shopping

import org.greensidegaming.chalkboard.data.inbox.PantryItemEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class ShoppingToPantryTest {
    private fun line(name: String, qty: String = "", aisle: String = "") =
        ShoppingListItem("x-$name", name, qty, aisle, false, 0, false, 0)

    private fun pantry(name: String, qty: Int, category: String = "Dairy") =
        PantryItemEntity("p-$name", name, category, qty, 0)

    @Test
    fun quantityParsing() {
        assertEquals(2, pantryQuantity("2"))
        assertEquals(3, pantryQuantity("3 cloves"))
        assertEquals(2, pantryQuantity("1.5 lb"))
        assertEquals(1, pantryQuantity(""))
        assertEquals(1, pantryQuantity("a bunch"))
        assertEquals(1, pantryQuantity("0"))
    }

    @Test
    fun newItemsUseAisleAsCategory() {
        val out = listToPantry(emptyList(), listOf(line("Kefir", "2", "Dairy"), line("Rope")), 5L) { "id" }
        assertEquals(listOf("Dairy", "Uncategorized"), out.map { it.category })
        assertEquals(listOf(2, 1), out.map { it.quantity })
    }

    @Test
    fun existingItemsGetQuantityAddedAndKeepCategory() {
        val out = listToPantry(listOf(pantry("Butter", 1, "Essentials")), listOf(line("butter", "3", "Dairy")), 5L) { "id" }
        assertEquals(1, out.size)
        assertEquals("p-Butter", out[0].id)
        assertEquals(4, out[0].quantity)
        assertEquals("Essentials", out[0].category)
    }
}
