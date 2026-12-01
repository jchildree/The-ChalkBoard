package org.greensidegaming.chalkboard.data.calendar

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CalendarEventDto(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String,
    @SerialName("title_ts") val titleTs: Long,
    @SerialName("starts_at") val startsAt: Long,
    @SerialName("starts_at_ts") val startsAtTs: Long,
    @SerialName("ends_at") val endsAt: Long,
    @SerialName("ends_at_ts") val endsAtTs: Long,
    @SerialName("priority") val priority: Int,
    @SerialName("priority_ts") val priorityTs: Long,
    @SerialName("kind") val kind: String,
    @SerialName("kind_ts") val kindTs: Long,
    @SerialName("is_appointment") val isAppointment: Boolean,
    @SerialName("is_appointment_ts") val isAppointmentTs: Long,
    @SerialName("provider") val provider: String,
    @SerialName("provider_ts") val providerTs: Long,
    @SerialName("driver") val driver: String,
    @SerialName("driver_ts") val driverTs: Long,
    @SerialName("prep_notes") val prepNotes: String,
    @SerialName("prep_notes_ts") val prepNotesTs: Long,
    @SerialName("document_ids") val documentIds: String,
    @SerialName("document_ids_ts") val documentIdsTs: Long,
    @SerialName("auto_shifted") val autoShifted: Boolean,
    @SerialName("auto_shifted_ts") val autoShiftedTs: Long,
    @SerialName("deleted") val deleted: Boolean,
    @SerialName("deleted_ts") val deletedTs: Long,
    @SerialName("source") val source: String,
    @SerialName("external_id") val externalId: String? = null,
    @SerialName("row_version") val rowVersion: Long,
)

@Serializable
data class CalendarSyncRequest(
    @SerialName("since") val since: Long,
    @SerialName("mutations") val mutations: List<CalendarEventDto>,
)

@Serializable
data class CalendarSyncResponse(
    @SerialName("cursor") val cursor: Long,
    @SerialName("events") val events: List<CalendarEventDto>,
)
