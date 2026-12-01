package org.greensidegaming.chalkboard.data.home

import org.greensidegaming.chalkboard.data.inbox.PantryItemEntity
import org.greensidegaming.chalkboard.data.inbox.RequestEntity
import org.greensidegaming.chalkboard.data.inbox.RequestStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class RemindersTest {

    private fun pantry(name: String, qty: Int) =
        PantryItemEntity(id = name, name = name, category = "c", quantity = qty, updatedAt = 0)

    private fun request(by: String, text: String, at: Long) =
        RequestEntity(id = "$by-$text", text = text, requestedBy = by, status = RequestStatus.PENDING, createdAt = at)

    @Test
    fun onlyLowStockItemsBecomeReminders() {
        val out = buildReminders(
            pantry = listOf(pantry("Milk", 0), pantry("Rice", 5)),
            pendingRequests = emptyList(),
        )
        assertEquals(1, out.size)
        assertEquals(ReminderKind.LOW_STOCK, out[0].kind)
        assertEquals("Milk is running low", out[0].text)
    }

    @Test
    fun lowStockSortedByQuantityThenRequestsNewestFirst() {
        val out = buildReminders(
            pantry = listOf(pantry("Rice", 1), pantry("Milk", 0)),
            pendingRequests = listOf(request("Noah", "cereal", 10), request("Ada", "apples", 20)),
        )
        assertEquals(
            listOf("Milk is running low", "Rice is running low", "Ada asked for apples", "Noah asked for cereal"),
            out.map { it.text },
        )
    }

    @Test
    fun customThresholdWidensLowStock() {
        val out = buildReminders(
            pantry = listOf(pantry("Rice", 2)),
            pendingRequests = emptyList(),
            lowStockThreshold = 2,
        )
        assertEquals(1, out.size)
    }

    @Test
    fun clearedPantryReminderReturnsOnceTheItemChanges() {
        val item = org.greensidegaming.chalkboard.data.inbox.PantryItemEntity("p1", "Salt", "Spices", 1, updatedAt = 10)
        val cleared = buildReminders(listOf(item), emptyList()).map { it.key }.toSet()
        assertEquals(emptyList<Reminder>(), buildReminders(listOf(item), emptyList()).filterNot { it.key in cleared })
        assertEquals(1, buildReminders(listOf(item.copy(updatedAt = 11)), emptyList()).count { it.key !in cleared })
    }
}
