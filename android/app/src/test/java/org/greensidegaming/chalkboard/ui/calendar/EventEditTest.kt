package org.greensidegaming.chalkboard.ui.calendar

import org.greensidegaming.chalkboard.data.calendar.CalendarEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class EventEditTest {
    private val base = CalendarEvent(
        id = "e", title = "Dentist", titleTs = 1, startsAt = 1000, startsAtTs = 1, endsAt = 2000, endsAtTs = 1,
        priority = 0, priorityTs = 1, kind = "normal", kindTs = 1, isAppointment = false, isAppointmentTs = 1,
        provider = "", providerTs = 1, driver = "", driverTs = 1, prepNotes = "", prepNotesTs = 1,
        autoShifted = false, autoShiftedTs = 1, deleted = false, deletedTs = 1,
        source = "native", externalId = null, rowVersion = 0,
    )
    private val same = EventFields("Dentist", 1000, 2000, 0, false, "", "", "")

    @Test
    fun noChangeKeepsEveryStamp() {
        assertEquals(base, base.withEdit(same, 99))
    }

    @Test
    fun onlyChangedFieldsGetNewStamp() {
        val e = base.withEdit(same.copy(title = "Orthodontist", provider = "Dr Lee"), 99)
        assertEquals(99L, e.titleTs)
        assertEquals(99L, e.providerTs)
        assertEquals(1L, e.startsAtTs)
        assertEquals(1L, e.driverTs)
    }

    @Test
    fun togglingAppointmentUpdatesKind() {
        val e = base.withEdit(same.copy(isAppointment = true), 99)
        assertEquals("appointment", e.kind)
        assertEquals(99L, e.kindTs)
        assertEquals(99L, e.isAppointmentTs)
    }
}
