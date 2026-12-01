package org.greensidegaming.chalkboard.data.inbox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PantrySyncTest {
    private fun local(updatedAt: Long, rowVersion: Long) =
        PantryItemEntity("p", "Butter", "Dairy", 1, updatedAt, false, rowVersion)

    private val incoming = PantryItemDto("p", "Butter", "Dairy", 5, 10, false, 9)

    @Test
    fun newerUnsyncedLocalEditWins() {
        assertNull(mergeIncomingPantry(local(updatedAt = 50, rowVersion = 0), incoming))
    }

    @Test
    fun syncedOrOlderLocalRowTakesIncoming() {
        assertEquals(5, mergeIncomingPantry(local(updatedAt = 50, rowVersion = 3), incoming)?.quantity)
        assertEquals(5, mergeIncomingPantry(local(updatedAt = 5, rowVersion = 0), incoming)?.quantity)
        assertEquals(5, mergeIncomingPantry(null, incoming)?.quantity)
    }
}
