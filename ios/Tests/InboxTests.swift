import XCTest
import GRDB
@testable import Chalkboard

final class InboxTests: XCTestCase {

    // MARK: - restockPantry

    func test_restock_insertsNewItem() {
        let result = restockPantry(
            current: [],
            draft: [OcrLineItem(name: "Milk", quantity: "2", unit: "L", priceCents: nil)],
            ts: 1000,
            idGen: { "id-1" }
        )
        XCTAssertEqual(result.count, 1)
        XCTAssertEqual(result[0].name, "Milk")
        XCTAssertEqual(result[0].quantity, "2")
    }

    func test_restock_updatesExistingByLowercasedName() {
        let existing = PantryItem(id: "id-1", name: "milk", category: "dairy", quantity: "1", updatedAt: 500)
        let result = restockPantry(
            current: [existing],
            draft: [OcrLineItem(name: "Milk", quantity: "3", unit: "L", priceCents: nil)],
            ts: 1000,
            idGen: { "id-new" }
        )
        XCTAssertEqual(result.count, 1)
        XCTAssertEqual(result[0].id, "id-1")
        XCTAssertEqual(result[0].quantity, "3")
        XCTAssertEqual(result[0].updatedAt, 1000)
    }

    func test_restock_dedupesCaseInsensitive() {
        let result = restockPantry(
            current: [],
            draft: [
                OcrLineItem(name: "Eggs", quantity: "6", unit: "ct", priceCents: nil),
                OcrLineItem(name: "eggs", quantity: "12", unit: "ct", priceCents: nil),
            ],
            ts: 1000,
            idGen: { UUID().uuidString }
        )
        XCTAssertEqual(result.count, 1)
    }

    // MARK: - approveRequest -> ItemsStore seam

    @MainActor
    func test_approveRequest_addsGroceryItem() throws {
        let db = try AppDatabase.inMemory(migrations: [AppDatabase.recipesMigration, InboxSchema.migration, ItemsSchema.migration])
        let items = ItemsStore(db: db)
        let api = ApiClient(tokens: InMemoryTokenStore())
        let sync = RequestSyncRepository(db: db, api: api)
        let vm = InboxViewModel(db: db, sync: sync, api: api, items: items)

        let request = Request(
            id: "req-1", text: "Chocolate", requestedBy: "Kid",
            status: "PENDING", createdAt: 1000, updatedTs: 1000,
            deleted: false, rowVersion: 0
        )
        try db.dbQueue.write { try request.save($0) }

        vm.approveRequest(request)

        let groceries = try items.all()
        XCTAssertEqual(groceries.count, 1)
        XCTAssertEqual(groceries[0].name, "Chocolate")
    }

    // MARK: - RequestSyncRepository

    func test_syncRepo_queueClearsOnAck() async throws {
        let req = Request(
            id: "r1", text: "Bananas", requestedBy: "Kid",
            status: "PENDING", createdAt: 1000, updatedTs: 1000,
            deleted: false, rowVersion: 0
        )
        let json = """
        {"cursor":5,"requests":[{"id":"r1","text":"Bananas","requested_by":"Kid",\
        "status":"PENDING","updated_ts":1000,"deleted":false,"row_version":1}]}
        """
        StubURLProtocol.response = (200, Data(json.utf8))
        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [StubURLProtocol.self]
        let db = try AppDatabase.inMemory(migrations: [AppDatabase.recipesMigration, InboxSchema.migration])
        let api = ApiClient(tokens: InMemoryTokenStore(), session: URLSession(configuration: config))
        let repo = RequestSyncRepository(db: db, api: api)

        try repo.enqueue(req)

        let pendingBefore = try await db.dbQueue.read { try RequestPendingMutation.fetchCount($0) }
        XCTAssertEqual(pendingBefore, 1)

        _ = try await repo.sync()

        let pendingAfter = try await db.dbQueue.read { try RequestPendingMutation.fetchCount($0) }
        XCTAssertEqual(pendingAfter, 0)

        let cursor = try await db.dbQueue.read { try RequestSyncState.fetchOne($0)?.cursor }
        XCTAssertEqual(cursor, 5)
    }
}
