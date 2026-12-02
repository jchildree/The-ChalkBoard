package org.greensidegaming.chalkboard.data.calendar

import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceCalendarImporterTest {
    @Test
    fun deviceEventIsReadOnlyAndSafe() {
        val e = deviceEvent(7, " ", 1_000, 500)
        assertEquals("device-7-1000", e.id)
        assertEquals("(No title)", e.title)
        assertEquals(1_000, e.endsAt)
        assertEquals(DEVICE_SOURCE, e.source)
    }
}
