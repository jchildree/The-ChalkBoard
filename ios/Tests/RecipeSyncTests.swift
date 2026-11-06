import XCTest
import GRDB
@testable import Chalkboard

final class RecipeSyncTests: XCTestCase {

    private func stubbedApi(status: Int, json: String) -> ApiClient {
        StubURLProtocol.response = (status, Data(json.utf8))
        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [StubURLProtocol.self]
        return ApiClient(tokens: InMemoryTokenStore(), session: URLSession(configuration: config))
    }

    func testSyncClearsPendingWhenServerAcknowledges() async throws {
        let db = try AppDatabase.inMemory()
        let json = """
        {"cursor":5,"recipes":[{"id":"r1","title":"Soup","description":"",\
        "minutes":0,"cuisine":"","protein":"","ingredients":"broth","steps":"",\
        "allergens":"","cook_source":"","updated_ts":100,"deleted":false,"row_version":7,\
        "isCommunity":false}]}
        """
        let repo = RecipeSyncRepository(db: db, api: stubbedApi(status: 200, json: json))

        try repo.enqueue(RecipeDto(id: "r1", title: "Soup", ingredients: "broth", updatedTs: 100))

        let pendingBefore = try await db.dbQueue.read { try RecipePendingMutation.fetchCount($0) }
        XCTAssertEqual(pendingBefore, 1)

        let applied = try await repo.sync()
        XCTAssertEqual(applied, 1)

        let pendingAfter = try await db.dbQueue.read { try RecipePendingMutation.fetchCount($0) }
        XCTAssertEqual(pendingAfter, 0)

        let stored = try XCTUnwrap(try repo.recipes().first)
        XCTAssertEqual(stored.rowVersion, 7)

        let cursor = try await db.dbQueue.read { try RecipeSyncState.fetchOne($0)?.cursor }
        XCTAssertEqual(cursor, 5)
    }

    func testSyncKeepsPendingWhenServerStale() async throws {
        let db = try AppDatabase.inMemory()
        let json = """
        {"cursor":9,"recipes":[{"id":"r1","title":"old","description":"",\
        "minutes":0,"cuisine":"","protein":"","ingredients":"","steps":"",\
        "allergens":"","cook_source":"","updated_ts":50,"deleted":false,"row_version":3,\
        "isCommunity":false}]}
        """
        let repo = RecipeSyncRepository(db: db, api: stubbedApi(status: 200, json: json))

        try repo.enqueue(RecipeDto(id: "r1", title: "new", updatedTs: 100))
        _ = try await repo.sync()

        let pending = try await db.dbQueue.read { try RecipePendingMutation.fetchCount($0) }
        XCTAssertEqual(pending, 1)

        let stored = try XCTUnwrap(try repo.recipes().first)
        XCTAssertEqual(stored.title, "new")
    }
}
