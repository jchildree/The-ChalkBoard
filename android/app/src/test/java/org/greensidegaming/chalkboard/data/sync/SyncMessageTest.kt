package org.greensidegaming.chalkboard.data.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SyncMessageTest {
    @Test
    fun speaksOnlyWhenSomethingIsStuck() {
        assertNull(syncMessage(failed = false, pending = 0, waitingLong = false))
        // Just edited: the upload has not had time to finish.
        assertNull(syncMessage(failed = false, pending = 2, waitingLong = false))
        assertEquals("1 change waiting to upload. Tap to retry.", syncMessage(false, 1, true))
        assertEquals("Sync failed - 3 changes waiting. Tap to retry.", syncMessage(true, 3, false))
        assertEquals("Sync failed. Tap to retry.", syncMessage(true, 0, false))
    }
}
