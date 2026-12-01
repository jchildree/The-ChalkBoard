package org.greensidegaming.chalkboard.data.inbox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentSyncTest {
    private fun local(ts: Long, status: PaperStatus = PaperStatus.DRAFT, deleted: Boolean = false) = PaperEntity(
        id = "d1", kind = PaperKind.DOCUMENT, status = status, title = "Warranty",
        capturedAt = 10, updatedTs = ts, deleted = deleted,
    )

    private fun dto(ts: Long, status: String = "confirmed", deleted: Boolean = false) = DocumentDto(
        id = "d1", kind = "document", status = status, title = "Warranty",
        capturedAt = 10, updatedTs = ts, deleted = deleted, rowVersion = 5,
    )

    @Test
    fun newerServerRowReplacesLocal() {
        val merged = mergeIncomingDocument(local(100), dto(200))
        assertEquals(PaperStatus.CONFIRMED, merged?.status)
        assertEquals(5L, merged?.rowVersion)
    }

    @Test
    fun olderOrEqualServerRowKeepsLocal() {
        assertNull(mergeIncomingDocument(local(200), dto(100)))
        assertNull(mergeIncomingDocument(local(200), dto(200)))
    }

    @Test
    fun unknownDocumentIsInserted() {
        assertEquals("d1", mergeIncomingDocument(null, dto(1))?.id)
    }

    @Test
    fun deleteTombstoneStaysDeleted() {
        assertTrue(mergeIncomingDocument(local(100), dto(200, deleted = true))!!.deleted)
        assertNull(mergeIncomingDocument(local(300, deleted = true), dto(200, deleted = false)))
    }

    @Test
    fun settledOnlyOnceServerCaughtUp() {
        assertTrue(documentSettled(local(100), dto(100)))
        assertFalse(documentSettled(local(300), dto(100)))
    }

    @Test
    fun dtoRoundTripKeepsFields() {
        val entity = PaperEntity("d9", PaperKind.RECEIPT, PaperStatus.CONFIRMED, "Groceries", 7, 8, true, 9)
        assertEquals(entity, entity.toDto().toEntity())
        assertEquals("receipt", entity.toDto().kind)
    }
}
