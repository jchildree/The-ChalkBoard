package org.greensidegaming.chalkboard.data.tasks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskSyncTest {
    private fun local(ts: Long, done: Boolean = false, deleted: Boolean = false) =
        TaskEntity("t1", "Buy milk", "", "TODAY", done, 10, ts, deleted)

    private fun dto(ts: Long, done: Boolean = true, deleted: Boolean = false) =
        TaskDto("t1", "Buy milk", "", "TODAY", done, 10, ts, deleted, 5)

    @Test
    fun newerServerRowReplacesLocal() {
        val merged = mergeIncomingTask(local(100), dto(200))
        assertTrue(merged!!.done)
        assertEquals(5L, merged.rowVersion)
    }

    @Test
    fun olderOrEqualServerRowKeepsLocal() {
        assertNull(mergeIncomingTask(local(200), dto(100)))
        assertNull(mergeIncomingTask(local(200), dto(200)))
    }

    @Test
    fun unknownTaskIsInserted() {
        assertEquals("t1", mergeIncomingTask(null, dto(1))?.id)
    }

    @Test
    fun deleteTombstoneWinsOnlyWhenNewer() {
        assertTrue(mergeIncomingTask(local(100), dto(200, deleted = true))!!.deleted)
        assertNull(mergeIncomingTask(local(300, deleted = true), dto(200, deleted = false)))
    }

    @Test
    fun settledOnlyOnceServerCaughtUp() {
        assertTrue(taskSettled(local(100), dto(100)))
        assertFalse(taskSettled(local(300), dto(100)))
    }

    @Test
    fun dtoRoundTripKeepsFields() {
        val e = TaskEntity("t9", "Fold", "10 min", "CHORE", true, 7, 8, true, 9)
        assertEquals(e, e.toDto().toEntity())
    }
}
