import Foundation
import GRDB

// MARK: - CalendarEvent

struct CalendarEvent: Codable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "calendar_events"

    var id: String
    var title: String
    var titleTs: Int64
    var startsAt: Int64
    var startsAtTs: Int64
    var endsAt: Int64
    var endsAtTs: Int64
    var priority: Int64
    var priorityTs: Int64
    var kind: String
    var kindTs: Int64
    var isAppointment: Bool
    var isAppointmentTs: Int64
    var provider: String
    var providerTs: Int64
    var driver: String
    var driverTs: Int64
    var prepNotes: String
    var prepNotesTs: Int64
    var autoShifted: Bool
    var autoShiftedTs: Int64
    var deleted: Bool
    var deletedTs: Int64
    var source: String
    var externalId: String?
    var rowVersion: Int64
    var updatedTs: Int64
}

// MARK: - TaskItem

struct TaskItem: Codable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "tasks"
    var id: String
    var title: String
    var done: Bool
    var tag: String
    var updatedTs: Int64
}

// MARK: - Pending / sync-state

struct CalendarPendingMutation: Codable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "calendar_pending_mutations"
    var id: String
}

struct CalendarSyncState: Codable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "calendar_sync_state"
    static let singletonId = 0
    var id: Int
    var cursor: Int64
}

// MARK: - DTO conversions

extension CalendarEvent {
    init(dto: CalendarEventDto, now: Int64) {
        let ts = dto.updatedTs ?? now
        id = dto.id
        title = dto.title
        titleTs = dto.titleTs
        startsAt = dto.startsAt
        startsAtTs = dto.startsAtTs
        endsAt = dto.endsAt
        endsAtTs = dto.endsAtTs
        priority = dto.priority
        priorityTs = dto.priorityTs
        kind = dto.kind
        kindTs = dto.kindTs
        isAppointment = dto.isAppointment
        isAppointmentTs = dto.isAppointmentTs
        provider = dto.provider
        providerTs = dto.providerTs
        driver = dto.driver
        driverTs = dto.driverTs
        prepNotes = dto.prepNotes
        prepNotesTs = dto.prepNotesTs
        autoShifted = dto.autoShifted
        autoShiftedTs = dto.autoShiftedTs
        deleted = dto.deleted
        deletedTs = dto.deletedTs
        source = dto.source
        externalId = dto.externalId
        rowVersion = dto.rowVersion
        updatedTs = ts
    }

    func toDto() -> CalendarEventDto {
        CalendarEventDto(
            id: id,
            title: title,
            titleTs: titleTs,
            startsAt: startsAt,
            startsAtTs: startsAtTs,
            endsAt: endsAt,
            endsAtTs: endsAtTs,
            priority: priority,
            priorityTs: priorityTs,
            kind: kind,
            kindTs: kindTs,
            isAppointment: isAppointment,
            isAppointmentTs: isAppointmentTs,
            provider: provider,
            providerTs: providerTs,
            driver: driver,
            driverTs: driverTs,
            prepNotes: prepNotes,
            prepNotesTs: prepNotesTs,
            autoShifted: autoShifted,
            autoShiftedTs: autoShiftedTs,
            deleted: deleted,
            deletedTs: deletedTs,
            source: source,
            externalId: externalId,
            rowVersion: rowVersion,
            updatedTs: updatedTs
        )
    }
}
