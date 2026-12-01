package org.greensidegaming.chalkboard.data.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutLogTest {
    private fun local(updatedTs: Long, rowVersion: Long, minutes: Int = 30) =
        WorkoutEntry("w", "Run", "2026-11-27", minutes, "", 1, updatedTs, false, rowVersion)

    private fun incoming(updatedTs: Long, minutes: Int = 45, deleted: Boolean = false) =
        WorkoutDto("w", "Run", "2026-11-27", minutes, "", 1, updatedTs, deleted, 9)

    @Test
    fun unknownLocallyStoresIncoming() {
        assertEquals(45, mergeIncomingWorkout(null, incoming(10))?.minutes)
    }

    @Test
    fun syncedLocalRowTakesIncoming() {
        assertEquals(45, mergeIncomingWorkout(local(updatedTs = 50, rowVersion = 3), incoming(10))?.minutes)
    }

    @Test
    fun newerUnsyncedLocalEditWins() {
        assertNull(mergeIncomingWorkout(local(updatedTs = 50, rowVersion = 0), incoming(10)))
    }

    @Test
    fun olderUnsyncedLocalEditYieldsToIncoming() {
        assertEquals(45, mergeIncomingWorkout(local(updatedTs = 5, rowVersion = 0), incoming(10))?.minutes)
    }

    @Test
    fun incomingTombstoneIsStored() {
        assertEquals(true, mergeIncomingWorkout(local(updatedTs = 5, rowVersion = 2), incoming(10, deleted = true))?.deleted)
    }
}
