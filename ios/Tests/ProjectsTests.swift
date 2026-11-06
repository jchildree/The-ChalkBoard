import XCTest
import GRDB
@testable import Chalkboard

final class ProjectsTests: XCTestCase {

    func test_schema_createsTables() throws {
        let db = try AppDatabase.inMemory(migrations: [ProjectsSchema.migration])
        try db.dbQueue.read { dbc in
            XCTAssertTrue(try dbc.tableExists("projects"))
            XCTAssertTrue(try dbc.tableExists("project_steps"))
            XCTAssertTrue(try dbc.tableExists("project_supply_items"))
            XCTAssertTrue(try dbc.tableExists("project_pending_mutations"))
            XCTAssertTrue(try dbc.tableExists("project_sync_state"))
        }
    }

    func test_syncRepo_mergesThreeCollections() async throws {
        let projectId = "p1"
        let json = """
        {"cursor":10,\
        "projects":[{"id":"\(projectId)","name":"Test","budget_spent_cents":0,"budget_total_cents":0,\
        "kind":"project","start_date":null,"end_date":null,"updated_ts":1000,"deleted":false,"row_version":1}],\
        "steps":[{"id":"s1","project_id":"\(projectId)","name":"Step","note":"","done":false,\
        "order_idx":0,"updated_ts":1000,"deleted":false,"row_version":1}],\
        "supplies":[{"id":"u1","project_id":"\(projectId)","name":"Hammer","quantity":1,\
        "grocery_item_id":null,"updated_ts":1000,"deleted":false,"row_version":1}]}
        """
        StubURLProtocol.response = (200, Data(json.utf8))
        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [StubURLProtocol.self]
        let db = try AppDatabase.inMemory(migrations: [ProjectsSchema.migration])
        let api = ApiClient(tokens: InMemoryTokenStore(), session: URLSession(configuration: config))
        let repo = ProjectSyncRepository(db: db, api: api)

        _ = try await repo.sync()

        let projects = try await db.dbQueue.read { try Project.fetchAll($0) }
        let steps = try await db.dbQueue.read { try ProjectStep.fetchAll($0) }
        let supplies = try await db.dbQueue.read { try ProjectSupplyItem.fetchAll($0) }
        XCTAssertEqual(projects.count, 1)
        XCTAssertEqual(steps.count, 1)
        XCTAssertEqual(supplies.count, 1)
        XCTAssertEqual(projects[0].name, "Test")
        XCTAssertEqual(steps[0].name, "Step")
        XCTAssertEqual(supplies[0].name, "Hammer")
    }

    func test_syncRepo_compositeQueueClears() async throws {
        let json = """
        {"cursor":1,"projects":[],"steps":[],"supplies":[]}
        """
        StubURLProtocol.response = (200, Data(json.utf8))
        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [StubURLProtocol.self]
        let db = try AppDatabase.inMemory(migrations: [ProjectsSchema.migration])
        let api = ApiClient(tokens: InMemoryTokenStore(), session: URLSession(configuration: config))
        let repo = ProjectSyncRepository(db: db, api: api)

        try repo.enqueueMutation(type: "project", id: "p1")
        try repo.enqueueMutation(type: "step", id: "s1")

        let before = try await db.dbQueue.read { try ProjectPendingMutation.fetchCount($0) }
        XCTAssertEqual(before, 2)

        _ = try await repo.sync()

        let after = try await db.dbQueue.read { try ProjectPendingMutation.fetchCount($0) }
        XCTAssertEqual(after, 0)
    }

    func test_progress_calculation() {
        XCTAssertEqual(progressRatio(done: 2, total: 5), 0.4, accuracy: 0.001)
        XCTAssertEqual(progressRatio(done: 0, total: 0), 0.0, accuracy: 0.001)
        XCTAssertEqual(progressRatio(done: 5, total: 5), 1.0, accuracy: 0.001)
    }

    func test_dollars_formats() {
        XCTAssertEqual(dollarsForTest(1250), "$12.50")
        XCTAssertEqual(dollarsForTest(0), "$0.00")
        XCTAssertEqual(dollarsForTest(100), "$1.00")
    }
}

private func progressRatio(done: Int, total: Int) -> Float {
    total == 0 ? 0 : Float(done) / Float(total)
}

private func dollarsForTest(_ cents: Int64) -> String {
    let formatter = NumberFormatter()
    formatter.numberStyle = .currency
    formatter.currencyCode = "USD"
    formatter.locale = Locale(identifier: "en_US")
    return formatter.string(from: NSNumber(value: Double(cents) / 100)) ?? "$0.00"
}
