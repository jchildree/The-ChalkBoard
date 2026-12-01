package org.greensidegaming.chalkboard.ui.calendar

import org.greensidegaming.chalkboard.data.calendar.CalendarMerge
import org.greensidegaming.chalkboard.data.calendar.CalendarState
import org.greensidegaming.chalkboard.data.inbox.PaperEntity
import org.greensidegaming.chalkboard.data.inbox.PaperKind
import org.greensidegaming.chalkboard.data.inbox.PaperStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkedDocsTest {
    private fun doc(id: String, deleted: Boolean = false) =
        PaperEntity(id, PaperKind.DOCUMENT, PaperStatus.CONFIRMED, "T-$id", 1, 1, deleted)

    private fun state(ids: String, ts: Long) = CalendarState(
        id = "e", title = "x", titleTs = 1, startsAt = 1, startsAtTs = 1, endsAt = 2, endsAtTs = 1,
        priority = 0, priorityTs = 1, kind = "normal", kindTs = 1, isAppointment = true, isAppointmentTs = 1,
        provider = "", providerTs = 1, driver = "", driverTs = 1, prepNotes = "", prepNotesTs = 1,
        documentIds = ids, documentIdsTs = ts,
        autoShifted = false, autoShiftedTs = 1, deleted = false, deletedTs = 1,
        source = "native", externalId = null, rowVersion = 0,
    )

    @Test
    fun idsRoundTripAndTolerateGarbage() {
        assertEquals(listOf("a", "b"), parseDocumentIds(encodeDocumentIds(listOf("a", "b", "a"))))
        assertEquals(emptyList<String>(), parseDocumentIds(""))
        assertEquals(emptyList<String>(), parseDocumentIds("not json"))
        assertEquals("[]", encodeDocumentIds(emptyList()))
    }

    @Test
    fun dangling_and_deleted_links_are_dropped() {
        val shown = visibleLinkedDocs(listOf("b", "gone", "a", "d"), listOf(doc("a"), doc("b"), doc("d", deleted = true)))
        assertEquals(listOf("b", "a"), shown.map { it.id })
    }

    @Test
    fun mergeKeepsLaterDocumentIdsEdit() {
        val merged = CalendarMerge.merge(local = state("""["x"]""", 100), server = state("""["y"]""", 200))
        assertEquals("""["y"]""", merged.documentIds)
        val kept = CalendarMerge.merge(local = state("""["x"]""", 300), server = state("""["y"]""", 200))
        assertEquals("""["x"]""", kept.documentIds)
        assertTrue(!CalendarMerge.serverHasCaughtUp(kept, state("""["y"]""", 200)))
    }
}
