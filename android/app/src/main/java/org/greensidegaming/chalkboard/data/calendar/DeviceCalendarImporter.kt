package org.greensidegaming.chalkboard.data.calendar

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

private const val DAY_MS = 24L * 60 * 60 * 1000

/** Maps one row of the phone's calendar to a read-only Chalkboard event. */
internal fun deviceEvent(
    eventId: Long,
    title: String?,
    begin: Long,
    end: Long,
    allDay: Boolean = false,
    zone: ZoneId = ZoneId.systemDefault(),
): CalendarEvent {
    // All-day rows arrive as UTC midnight, which is the previous evening west of UTC: keep the date, not the instant.
    fun local(ms: Long) = if (!allDay) ms else
        Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
    val starts = local(begin)
    return CalendarEvent(
    id = "device-$eventId-$begin",
    title = title?.takeIf { it.isNotBlank() } ?: "(No title)",
    titleTs = 0, startsAt = starts, startsAtTs = 0, endsAt = maxOf(local(end), starts), endsAtTs = 0,
    priority = 0, priorityTs = 0, kind = "normal", kindTs = 0,
    isAppointment = false, isAppointmentTs = 0, provider = "", providerTs = 0,
    driver = "", driverTs = 0, prepNotes = "", prepNotesTs = 0,
    autoShifted = false, autoShiftedTs = 0, deleted = false, deletedTs = 0,
    source = DEVICE_SOURCE, externalId = eventId.toString(), rowVersion = 0,
    )
}

const val DEVICE_SOURCE = "device"

/**
 * Copies events from today to a year ahead from the calendar app on this phone (Google Calendar or any other
 * app that syncs to it) into the local database. They stay on this phone: never uploaded, never edited.
 */
class DeviceCalendarImporter(private val context: Context, private val dao: CalendarEventDao) {

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    suspend fun refresh() {
        if (!hasPermission()) return
        val today = java.time.LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val events = withContext(Dispatchers.IO) { read(today, today + 365 * DAY_MS) }
        dao.upsertAll(events)
        // ponytail: one IN list; fine for a personal calendar, chunk it if a feed passes ~30k events.
        dao.deleteDeviceExcept(events.map { it.id })
    }

    private fun read(from: Long, to: Long): List<CalendarEvent> {
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            .appendPath(from.toString()).appendPath(to.toString()).build()
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
        )
        val out = ArrayList<CalendarEvent>()
        context.contentResolver.query(uri, projection, null, null, CalendarContract.Instances.BEGIN)?.use { c ->
            while (c.moveToNext()) out += deviceEvent(c.getLong(0), c.getString(1), c.getLong(2), c.getLong(3), allDay = c.getInt(4) == 1)
        }
        return out
    }
}
