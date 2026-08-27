import Foundation

struct CalendarEventDto: Codable {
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
    var updatedTs: Int64?
}

struct CalendarSyncRequest: Codable {
    var since: Int64
    var mutations: [CalendarEventDto]
}

struct CalendarSyncResponse: Codable {
    var cursor: Int64
    var events: [CalendarEventDto]
}
