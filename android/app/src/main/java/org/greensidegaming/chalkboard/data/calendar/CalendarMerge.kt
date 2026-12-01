package org.greensidegaming.chalkboard.data.calendar

data class CalendarState(
    val id: String,
    val title: String,
    val titleTs: Long,
    val startsAt: Long,
    val startsAtTs: Long,
    val endsAt: Long,
    val endsAtTs: Long,
    val priority: Int,
    val priorityTs: Long,
    val kind: String,
    val kindTs: Long,
    val isAppointment: Boolean,
    val isAppointmentTs: Long,
    val provider: String,
    val providerTs: Long,
    val driver: String,
    val driverTs: Long,
    val prepNotes: String,
    val prepNotesTs: Long,
    val documentIds: String = "[]",
    val documentIdsTs: Long = 0,
    val autoShifted: Boolean,
    val autoShiftedTs: Long,
    val deleted: Boolean,
    val deletedTs: Long,
    val source: String,
    val externalId: String?,
    val rowVersion: Long,
)

object CalendarMerge {

    fun merge(local: CalendarState?, server: CalendarState): CalendarState {
        if (local == null) return server

        val title: String
        val titleTs: Long
        if (server.titleTs > local.titleTs) {
            title = server.title
            titleTs = server.titleTs
        } else {
            title = local.title
            titleTs = local.titleTs
        }

        val startsAt: Long
        val startsAtTs: Long
        if (server.startsAtTs > local.startsAtTs) {
            startsAt = server.startsAt
            startsAtTs = server.startsAtTs
        } else {
            startsAt = local.startsAt
            startsAtTs = local.startsAtTs
        }

        val endsAt: Long
        val endsAtTs: Long
        if (server.endsAtTs > local.endsAtTs) {
            endsAt = server.endsAt
            endsAtTs = server.endsAtTs
        } else {
            endsAt = local.endsAt
            endsAtTs = local.endsAtTs
        }

        val priority: Int
        val priorityTs: Long
        if (server.priorityTs > local.priorityTs) {
            priority = server.priority
            priorityTs = server.priorityTs
        } else {
            priority = local.priority
            priorityTs = local.priorityTs
        }

        val kind: String
        val kindTs: Long
        if (server.kindTs > local.kindTs) {
            kind = server.kind
            kindTs = server.kindTs
        } else {
            kind = local.kind
            kindTs = local.kindTs
        }

        val isAppointment: Boolean
        val isAppointmentTs: Long
        if (server.isAppointmentTs > local.isAppointmentTs) {
            isAppointment = server.isAppointment
            isAppointmentTs = server.isAppointmentTs
        } else {
            isAppointment = local.isAppointment
            isAppointmentTs = local.isAppointmentTs
        }

        val provider: String
        val providerTs: Long
        if (server.providerTs > local.providerTs) {
            provider = server.provider
            providerTs = server.providerTs
        } else {
            provider = local.provider
            providerTs = local.providerTs
        }

        val driver: String
        val driverTs: Long
        if (server.driverTs > local.driverTs) {
            driver = server.driver
            driverTs = server.driverTs
        } else {
            driver = local.driver
            driverTs = local.driverTs
        }

        val prepNotes: String
        val prepNotesTs: Long
        if (server.prepNotesTs > local.prepNotesTs) {
            prepNotes = server.prepNotes
            prepNotesTs = server.prepNotesTs
        } else {
            prepNotes = local.prepNotes
            prepNotesTs = local.prepNotesTs
        }

        val documentIds: String
        val documentIdsTs: Long
        if (server.documentIdsTs > local.documentIdsTs) {
            documentIds = server.documentIds
            documentIdsTs = server.documentIdsTs
        } else {
            documentIds = local.documentIds
            documentIdsTs = local.documentIdsTs
        }

        val autoShifted: Boolean
        val autoShiftedTs: Long
        if (server.autoShiftedTs > local.autoShiftedTs) {
            autoShifted = server.autoShifted
            autoShiftedTs = server.autoShiftedTs
        } else {
            autoShifted = local.autoShifted
            autoShiftedTs = local.autoShiftedTs
        }

        val deleted: Boolean
        val deletedTs: Long
        if (server.deletedTs > local.deletedTs) {
            deleted = server.deleted
            deletedTs = server.deletedTs
        } else {
            deleted = local.deleted
            deletedTs = local.deletedTs
        }

        return CalendarState(
            id = local.id,
            title = title,
            titleTs = titleTs,
            startsAt = startsAt,
            startsAtTs = startsAtTs,
            endsAt = endsAt,
            endsAtTs = endsAtTs,
            priority = priority,
            priorityTs = priorityTs,
            kind = kind,
            kindTs = kindTs,
            isAppointment = isAppointment,
            isAppointmentTs = isAppointmentTs,
            provider = provider,
            providerTs = providerTs,
            driver = driver,
            driverTs = driverTs,
            prepNotes = prepNotes,
            prepNotesTs = prepNotesTs,
            documentIds = documentIds,
            documentIdsTs = documentIdsTs,
            autoShifted = autoShifted,
            autoShiftedTs = autoShiftedTs,
            deleted = deleted,
            deletedTs = deletedTs,
            source = if (server.source == "google" || local.source == "google") "google" else local.source,
            externalId = local.externalId ?: server.externalId,
            rowVersion = maxOf(local.rowVersion, server.rowVersion),
        )
    }

    fun serverHasCaughtUp(merged: CalendarState, server: CalendarState): Boolean =
        merged.titleTs <= server.titleTs &&
            merged.startsAtTs <= server.startsAtTs &&
            merged.endsAtTs <= server.endsAtTs &&
            merged.priorityTs <= server.priorityTs &&
            merged.kindTs <= server.kindTs &&
            merged.isAppointmentTs <= server.isAppointmentTs &&
            merged.providerTs <= server.providerTs &&
            merged.driverTs <= server.driverTs &&
            merged.prepNotesTs <= server.prepNotesTs &&
            merged.documentIdsTs <= server.documentIdsTs &&
            merged.autoShiftedTs <= server.autoShiftedTs &&
            merged.deletedTs <= server.deletedTs
}
