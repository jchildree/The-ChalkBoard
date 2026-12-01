package org.greensidegaming.chalkboard.data.inbox

import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentFilesTest {
    @Test
    fun namesCannotLeaveTheirFolder() {
        assertEquals("passwd", safeFileName("../../etc/passwd"))
        assertEquals("a.pdf", safeFileName("..\\..\\a.pdf"))
        assertEquals("file", safeFileName(".."))
        assertEquals("Tax 2026 (1).docx", safeFileName("Tax 2026 (1).docx"))
    }

    @Test
    fun attachmentsRoundTripAndBadJsonIsEmpty() {
        val list = listOf(Attachment("id", "a.pdf", "application/pdf", 12))
        assertEquals(list, parseAttachments(encodeAttachments(list)))
        assertEquals(emptyList<Attachment>(), parseAttachments("not json"))
    }
}
