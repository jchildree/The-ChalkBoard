package org.greensidegaming.chalkboard.ui.calendar

import org.greensidegaming.chalkboard.data.calendar.CalendarEvent

/** Field values from the event form. */
data class EventFields(
    val title: String,
    val startsAt: Long,
    val endsAt: Long,
    val priority: Int,
    val isAppointment: Boolean,
    val provider: String,
    val driver: String,
    val prepNotes: String,
)

/** Applies a form edit, bumping the per-field stamp only for fields that changed so last-write-wins stays per field. */
fun CalendarEvent.withEdit(f: EventFields, ts: Long): CalendarEvent {
    val kind = if (f.isAppointment) "appointment" else "normal"
    var e = this
    if (f.title != title) e = e.copy(title = f.title, titleTs = ts)
    if (f.startsAt != startsAt) e = e.copy(startsAt = f.startsAt, startsAtTs = ts)
    if (f.endsAt != endsAt) e = e.copy(endsAt = f.endsAt, endsAtTs = ts)
    if (f.priority != priority) e = e.copy(priority = f.priority, priorityTs = ts)
    if (kind != this.kind) e = e.copy(kind = kind, kindTs = ts)
    if (f.isAppointment != isAppointment) e = e.copy(isAppointment = f.isAppointment, isAppointmentTs = ts)
    if (f.provider != provider) e = e.copy(provider = f.provider, providerTs = ts)
    if (f.driver != driver) e = e.copy(driver = f.driver, driverTs = ts)
    if (f.prepNotes != prepNotes) e = e.copy(prepNotes = f.prepNotes, prepNotesTs = ts)
    return e
}
