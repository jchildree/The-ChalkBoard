import XCTest
import GRDB
@testable import Chalkboard

final class ChalkyTests: XCTestCase {

    private func makeDb() throws -> AppDatabase {
        try AppDatabase.inMemory(migrations:
            AppDatabase.defaultMigrations + [ItemsSchema.migration, CookbookSchema.migration]
        )
    }

    // MARK: - assembleContext: basic sections

    func test_assembleContext_containsPantrySection() async throws {
        let db = try makeDb()
        try db.dbQueue.write { dbc in
            try PantryItem(id: "p1", name: "Eggs", category: "protein", quantity: "6", updatedAt: 0).insert(dbc)
        }
        let pinStore = DinnerPinStore(db: db)
        let result = try await assembleContext(db: db, dinnerPinStore: pinStore)
        XCTAssertTrue(result.contains("Pantry:"), "Expected Pantry section")
        XCTAssertTrue(result.contains("Eggs"), "Expected item name")
    }

    func test_assembleContext_containsOpenTasksSection() async throws {
        let db = try makeDb()
        try db.dbQueue.write { dbc in
            try TaskItem(id: "t1", title: "Fix the fence", done: false, tag: "TODAY", updatedTs: 0).insert(dbc)
        }
        let pinStore = DinnerPinStore(db: db)
        let result = try await assembleContext(db: db, dinnerPinStore: pinStore)
        XCTAssertTrue(result.contains("Open tasks:"), "Expected Open tasks section")
        XCTAssertTrue(result.contains("Fix the fence"))
    }

    func test_assembleContext_containsTodayEventsSection() async throws {
        let db = try makeDb()
        let todayMs = Int64(Calendar.current.startOfDay(for: Date()).timeIntervalSince1970 * 1000) + 3_600_000
        try db.dbQueue.write { dbc in
            var ev = makeEvent(id: "e1", title: "Doctor", kind: "appointment", startsAt: todayMs)
            try ev.insert(dbc)
        }
        let pinStore = DinnerPinStore(db: db)
        let result = try await assembleContext(db: db, dinnerPinStore: pinStore)
        XCTAssertTrue(result.contains("Today's events:"), "Expected Today's events section")
        XCTAssertTrue(result.contains("Doctor"))
    }

    func test_assembleContext_omitsDoneTasksAndDeletedEvents() async throws {
        let db = try makeDb()
        let yesterdayMs = Int64(Calendar.current.startOfDay(for: Date()).timeIntervalSince1970 * 1000) - 3_600_000
        try db.dbQueue.write { dbc in
            try TaskItem(id: "t1", title: "Done chore", done: true, tag: "TODAY", updatedTs: 0).insert(dbc)
            var ev = makeEvent(id: "e1", title: "Old event", kind: "normal", startsAt: yesterdayMs)
            ev.deleted = true
            try ev.insert(dbc)
        }
        let pinStore = DinnerPinStore(db: db)
        let result = try await assembleContext(db: db, dinnerPinStore: pinStore)
        XCTAssertFalse(result.contains("Done chore"))
        XCTAssertFalse(result.contains("Old event"))
    }

    // MARK: - assembleContext: LIST_CAP overflow

    func test_assembleContext_pantryOverflowShowsMoreSuffix() async throws {
        let db = try makeDb()
        try db.dbQueue.write { dbc in
            for i in 1...20 {
                try PantryItem(id: "p\(i)", name: "Item\(i)", category: "cat", quantity: "1", updatedAt: 0).insert(dbc)
            }
        }
        let pinStore = DinnerPinStore(db: db)
        let result = try await assembleContext(db: db, dinnerPinStore: pinStore)
        XCTAssertTrue(result.contains("+5 more"), "Expected +5 more overflow label")
    }

    // MARK: - ChalkyViewModel guard conditions

    func test_viewModel_emptyDraftDoesNotAppendMessage() async throws {
        let db = try makeDb()
        let pinStore = DinnerPinStore(db: db)
        let tokens = StubTokens()
        let api = ApiClient(baseURL: URL(string: "http://localhost")!, tokens: tokens)
        let vm = await ChalkyViewModel(api: api, db: db, dinnerPinStore: pinStore)

        let countBefore = await vm.messages.count
        await vm.send()
        let countAfter = await vm.messages.count
        XCTAssertEqual(countBefore, countAfter, "Empty draft must not append a message")
    }

    func test_viewModel_whitespaceDraftDoesNotAppendMessage() async throws {
        let db = try makeDb()
        let pinStore = DinnerPinStore(db: db)
        let tokens = StubTokens()
        let api = ApiClient(baseURL: URL(string: "http://localhost")!, tokens: tokens)
        let vm = await ChalkyViewModel(api: api, db: db, dinnerPinStore: pinStore)

        await MainActor.run { vm.draft = "   " }
        let countBefore = await vm.messages.count
        await vm.send()
        let countAfter = await vm.messages.count
        XCTAssertEqual(countBefore, countAfter, "Whitespace-only draft must not append a message")
    }

    // MARK: - Helpers

    private func makeEvent(id: String, title: String, kind: String, startsAt: Int64) -> CalendarEvent {
        CalendarEvent(
            id: id, title: title, titleTs: 0,
            startsAt: startsAt, startsAtTs: 0,
            endsAt: startsAt + 3_600_000, endsAtTs: 0,
            priority: 0, priorityTs: 0,
            kind: kind, kindTs: 0,
            isAppointment: false, isAppointmentTs: 0,
            provider: "", providerTs: 0,
            driver: "", driverTs: 0,
            prepNotes: "", prepNotesTs: 0,
            autoShifted: false, autoShiftedTs: 0,
            deleted: false, deletedTs: 0,
            source: "local", externalId: nil,
            rowVersion: 0, updatedTs: 0
        )
    }
}

private final class StubTokens: TokenProviding {
    var token: String? { nil }
}
