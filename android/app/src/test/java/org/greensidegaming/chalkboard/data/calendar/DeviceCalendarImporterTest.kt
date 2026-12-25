package org.greensidegaming.chalkboard.data.calendar

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class DeviceCalendarImporterTest {
    @Test
    fun deviceEventIsReadOnlyAndSafe() {
        val e = deviceEvent(7, " ", 1_000, 500)
        assertEquals("device-7-1000", e.id)
        assertEquals("(No title)", e.title)
        assertEquals(1_000, e.endsAt)
        assertEquals(DEVICE_SOURCE, e.source)
    }

    @Test
    fun allDayEventStaysOnItsDateWestOfUtc() {
        val zone = ZoneId.of("America/Chicago")
        val utcMidnight = LocalDate.of(2026, 12, 25).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val e = deviceEvent(1, "Christmas", utcMidnight, utcMidnight + 86_400_000, allDay = true, zone = zone)
        assertEquals(LocalDate.of(2026, 12, 25), Instant.ofEpochMilli(e.startsAt).atZone(zone).toLocalDate())
        assertEquals(LocalDate.of(2026, 12, 26), Instant.ofEpochMilli(e.endsAt).atZone(zone).toLocalDate())
    }
}
