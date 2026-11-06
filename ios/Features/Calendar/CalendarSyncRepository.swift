import Foundation
import GRDB

final class CalendarSyncRepository {
    private let db: AppDatabase
    private let api: ApiClient

    init(db: AppDatabase, api: ApiClient) {
        self.db = db
        self.api = api
    }

    func observeEvents() -> AsyncStream<[CalendarEvent]> {
        AsyncStream { continuation in
            let observation = ValueObservation.tracking { dbc in
                try CalendarEvent
                    .filter(Column("deleted") == false)
                    .order(Column("startsAt").asc)
                    .fetchAll(dbc)
            }
            let cancellable = observation.start(
                in: db.dbQueue,
                onError: { _ in continuation.finish() },
                onChange: { continuation.yield($0) }
            )
            continuation.onTermination = { _ in cancellable.cancel() }
        }
    }

    func create(
        title: String, startsAt: Int64, endsAt: Int64, priority: Int64,
        kind: String, isAppointment: Bool, provider: String, driver: String,
        prepNotes: String
    ) throws -> String {
        let id = UUID().uuidString
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let event = CalendarEvent(
            id: id, title: title, titleTs: now,
            startsAt: startsAt, startsAtTs: now,
            endsAt: endsAt, endsAtTs: now,
            priority: priority, priorityTs: now,
            kind: kind, kindTs: now,
            isAppointment: isAppointment, isAppointmentTs: now,
            provider: provider, providerTs: now,
            driver: driver, driverTs: now,
            prepNotes: prepNotes, prepNotesTs: now,
            autoShifted: false, autoShiftedTs: now,
            deleted: false, deletedTs: now,
            source: "local", externalId: nil,
            rowVersion: 0, updatedTs: now
        )
        try db.dbQueue.write { dbc in
            try event.save(dbc)
            try CalendarPendingMutation(id: id).save(dbc)
        }
        return id
    }

    func update(_ event: CalendarEvent) throws {
        try db.dbQueue.write { dbc in
            try event.save(dbc)
            try CalendarPendingMutation(id: event.id).save(dbc)
        }
    }

    // ponytail: whole-row updatedTs LWW instead of Android per-field merge.
    // Known seam: verify against /v1/calendar/sync before marking done.
    func sync() async throws -> Int {
        let (cursor, pendingIds) = try await db.dbQueue.read { dbc -> (Int64, [String]) in
            let state = try CalendarSyncState.fetchOne(dbc)
                ?? CalendarSyncState(id: CalendarSyncState.singletonId, cursor: 0)
            let ids = try CalendarPendingMutation.fetchAll(dbc).map(\.id)
            return (state.cursor, ids)
        }

        let mutations: [CalendarEventDto] = try await db.dbQueue.read { dbc in
            try pendingIds.compactMap { try CalendarEvent.fetchOne(dbc, key: $0)?.toDto() }
        }

        let response = try await api.syncCalendar(
            CalendarSyncRequest(since: cursor, mutations: mutations)
        )

        try await db.dbQueue.write { dbc in
            for dto in response.events {
                let local = try CalendarEvent.fetchOne(dbc, key: dto.id)
                if (dto.updatedTs ?? 0) >= (local?.updatedTs ?? -1) {
                    let now = Int64(Date().timeIntervalSince1970 * 1000)
                    try CalendarEvent(dto: dto, now: now).save(dbc)
                }
            }
            try CalendarSyncState(id: CalendarSyncState.singletonId, cursor: response.cursor).save(dbc)
            for id in pendingIds {
                try CalendarPendingMutation.deleteOne(dbc, key: id)
            }
        }

        return response.events.count
    }
}

extension CalendarSyncRepository: Syncable {
    var name: String { "calendar" }
}

extension ApiClient {
    func syncCalendar(_ req: CalendarSyncRequest) async throws -> CalendarSyncResponse {
        try await send("v1/calendar/sync", method: "POST", body: req, as: CalendarSyncResponse.self)
    }
}
