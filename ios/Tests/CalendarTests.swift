import XCTest
import GRDB
@testable import Chalkboard

final class CalendarTests: XCTestCase {

    // MARK: - resolveConflicts

    func test_noOverlap_returnsAllUnchanged() {
        let a = ScheduledEvent(id: "a", startsAt: 0, endsAt: 100, priority: 0)
        let b = ScheduledEvent(id: "b", startsAt: 200, endsAt: 300, priority: 1)
        let result = resolveConflicts(existing: [a], added: b)
        XCTAssertEqual(result.count, 2)
        XCTAssertFalse(result.first { $0.id == "a" }!.autoShifted)
    }

    func test_lowerPriorityOverlap_shifted() {
        let low  = ScheduledEvent(id: "low",  startsAt: 50,  endsAt: 150, priority: 0)
        let high = ScheduledEvent(id: "high", startsAt: 0,   endsAt: 200, priority: 1)
        let result = resolveConflicts(existing: [low], added: high)
        let shifted = result.first { $0.id == "low" }!
        XCTAssertTrue(shifted.autoShifted)
        XCTAssertEqual(shifted.startsAt, high.endsAt)
        XCTAssertEqual(shifted.endsAt, high.endsAt + (low.endsAt - low.startsAt))
    }

    func test_equalPriority_notShifted() {
        let a = ScheduledEvent(id: "a", startsAt: 0,  endsAt: 100, priority: 1)
        let b = ScheduledEvent(id: "b", startsAt: 50, endsAt: 150, priority: 1)
        let result = resolveConflicts(existing: [a], added: b)
        XCTAssertFalse(result.first { $0.id == "a" }!.autoShifted)
    }

    func test_cascade_multipleVictims_deterministic() {
        // Two low-priority events both overlapping the added high-priority event.
        // Should cascade in (startsAt, id) order, no re-stacking.
        let v1 = ScheduledEvent(id: "a", startsAt: 10, endsAt: 60, priority: 0)
        let v2 = ScheduledEvent(id: "b", startsAt: 20, endsAt: 70, priority: 0)
        let added = ScheduledEvent(id: "c", startsAt: 0, endsAt: 50, priority: 1)
        let result = resolveConflicts(existing: [v1, v2], added: added)

        let r1 = result.first { $0.id == "a" }!
        let r2 = result.first { $0.id == "b" }!

        XCTAssertEqual(r1.startsAt, 50)
        XCTAssertEqual(r1.endsAt, 100)
        XCTAssertTrue(r1.autoShifted)

        // r2 must start no earlier than r1 ends
        XCTAssertGreaterThanOrEqual(r2.startsAt, r1.endsAt)
        XCTAssertTrue(r2.autoShifted)
    }

    func test_addedEventAppendedToResult() {
        let existing = ScheduledEvent(id: "e", startsAt: 500, endsAt: 600, priority: 0)
        let added    = ScheduledEvent(id: "n", startsAt: 0,   endsAt: 100, priority: 1)
        let result = resolveConflicts(existing: [existing], added: added)
        XCTAssertTrue(result.contains { $0.id == "n" })
    }

    // MARK: - CalendarSyncRepository

    func test_sync_acksAndClearsPending() async throws {
        let eventId = "ev-1"
        let json = """
        {"cursor":7,"events":[{"id":"\(eventId)","title":"Dentist","title_ts":1,\
        "starts_at":1000,"starts_at_ts":1,"ends_at":2000,"ends_at_ts":1,\
        "priority":0,"priority_ts":1,"kind":"appointment","kind_ts":1,\
        "is_appointment":true,"is_appointment_ts":1,"provider":"Dr. Kim","provider_ts":1,\
        "driver":"Mom","driver_ts":1,"prep_notes":"","prep_notes_ts":1,\
        "auto_shifted":false,"auto_shifted_ts":1,"deleted":false,"deleted_ts":1,\
        "source":"local","row_version":1,"updated_ts":1}]}
        """
        StubURLProtocol.response = (200, Data(json.utf8))
        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [StubURLProtocol.self]
        let db = try AppDatabase.inMemory(migrations: [
            AppDatabase.recipesMigration,
            InboxSchema.migration,
            CalendarSchema.migration,
        ])
        let api = ApiClient(tokens: InMemoryTokenStore(), session: URLSession(configuration: config))
        let repo = CalendarSyncRepository(db: db, api: api)

        // seed a pending mutation
        try await db.dbQueue.write { dbc in
            let now: Int64 = 1
            let ev = CalendarEvent(
                id: eventId, title: "Dentist", titleTs: now,
                startsAt: 1000, startsAtTs: now, endsAt: 2000, endsAtTs: now,
                priority: 0, priorityTs: now,
                kind: "appointment", kindTs: now,
                isAppointment: true, isAppointmentTs: now,
                provider: "Dr. Kim", providerTs: now,
                driver: "Mom", driverTs: now,
                prepNotes: "", prepNotesTs: now,
                autoShifted: false, autoShiftedTs: now,
                deleted: false, deletedTs: now,
                source: "local", externalId: nil,
                rowVersion: 0, updatedTs: now
            )
            try ev.save(dbc)
            try CalendarPendingMutation(id: eventId).save(dbc)
        }

        let pendingBefore = try await db.dbQueue.read { try CalendarPendingMutation.fetchCount($0) }
        XCTAssertEqual(pendingBefore, 1)

        _ = try await repo.sync()

        let pendingAfter = try await db.dbQueue.read { try CalendarPendingMutation.fetchCount($0) }
        XCTAssertEqual(pendingAfter, 0)

        let cursor = try await db.dbQueue.read { try CalendarSyncState.fetchOne($0)?.cursor }
        XCTAssertEqual(cursor, 7)
    }

    func test_sync_staleLocalNotOverwritten() async throws {
        let eventId = "ev-2"
        let json = """
        {"cursor":1,"events":[{"id":"\(eventId)","title":"Old","title_ts":1,\
        "starts_at":1000,"starts_at_ts":1,"ends_at":2000,"ends_at_ts":1,\
        "priority":0,"priority_ts":1,"kind":"normal","kind_ts":1,\
        "is_appointment":false,"is_appointment_ts":1,"provider":"","provider_ts":1,\
        "driver":"","driver_ts":1,"prep_notes":"","prep_notes_ts":1,\
        "auto_shifted":false,"auto_shifted_ts":1,"deleted":false,"deleted_ts":1,\
        "source":"local","row_version":0,"updated_ts":1}]}
        """
        StubURLProtocol.response = (200, Data(json.utf8))
        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [StubURLProtocol.self]
        let db = try AppDatabase.inMemory(migrations: [
            AppDatabase.recipesMigration,
            InboxSchema.migration,
            CalendarSchema.migration,
        ])
        let api = ApiClient(tokens: InMemoryTokenStore(), session: URLSession(configuration: config))
        let repo = CalendarSyncRepository(db: db, api: api)

        try await db.dbQueue.write { dbc in
            let local = CalendarEvent(
                id: eventId, title: "Newer Local", titleTs: 999,
                startsAt: 1000, startsAtTs: 999, endsAt: 2000, endsAtTs: 999,
                priority: 0, priorityTs: 999, kind: "normal", kindTs: 999,
                isAppointment: false, isAppointmentTs: 999,
                provider: "", providerTs: 999, driver: "", driverTs: 999,
                prepNotes: "", prepNotesTs: 999,
                autoShifted: false, autoShiftedTs: 999,
                deleted: false, deletedTs: 999,
                source: "local", externalId: nil, rowVersion: 0, updatedTs: 999
            )
            try local.save(dbc)
        }

        _ = try await repo.sync()

        let stored = try await db.dbQueue.read { try CalendarEvent.fetchOne($0, key: eventId) }
        // server updatedTs (1) < local updatedTs (999): local wins
        XCTAssertEqual(stored?.title, "Newer Local")
    }
}
