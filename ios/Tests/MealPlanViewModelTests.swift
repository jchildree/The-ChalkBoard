import XCTest
import GRDB
@testable import Chalkboard

final class MealPlanViewModelTests: XCTestCase {

    private func makeDB() throws -> AppDatabase {
        try AppDatabase.inMemory()
    }

    private func makeRepo(db: AppDatabase, shoppingResult: AggregateResponse? = nil) -> MealPlanRepository {
        let tokens = InMemoryTokenStore()
        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [MealPlanStubProtocol.self]
        if let result = shoppingResult {
            MealPlanStubProtocol.shoppingResult = result
        }
        let api = ApiClient(tokens: tokens, session: URLSession(configuration: config))
        return MealPlanRepository(db: db, api: api)
    }

    @MainActor
    func test_addEntry_persistsToDatabase() throws {
        let db = try makeDB()
        let repo = makeRepo(db: db)
        let vm = MealPlanViewModel(repo: repo, db: db)

        let date = Calendar.current.date(from: DateComponents(year: 2026, month: 8, day: 25))!
        vm.addEntry(recipeId: "r1", date: date, mealType: "dinner")

        let entries = try db.dbQueue.read { dbc in
            try MealPlanEntry.fetchAll(dbc)
        }
        XCTAssertEqual(entries.count, 1)
        XCTAssertEqual(entries[0].recipeId, "r1")
        XCTAssertEqual(entries[0].mealType, "dinner")
        XCTAssertEqual(entries[0].plannedDate, "2026-08-25")
    }

    @MainActor
    func test_removeEntry_deletesFromDatabase() throws {
        let db = try makeDB()
        let repo = makeRepo(db: db)
        let vm = MealPlanViewModel(repo: repo, db: db)

        let date = Calendar.current.date(from: DateComponents(year: 2026, month: 8, day: 25))!
        vm.addEntry(recipeId: "r1", date: date, mealType: "lunch")

        let id = try XCTUnwrap(
            try db.dbQueue.read { dbc in try MealPlanEntry.fetchAll(dbc) }.first?.id
        )
        vm.removeEntry(id: id)

        let remaining = try db.dbQueue.read { dbc in try MealPlanEntry.fetchAll(dbc) }
        XCTAssertTrue(remaining.isEmpty)
    }

    @MainActor
    func test_weekNavigation_shiftsWeekStart() {
        let db = try! makeDB()
        let repo = makeRepo(db: db)
        let vm = MealPlanViewModel(repo: repo, db: db)

        let initial = vm.state.weekStart
        vm.nextWeek()
        let expected = Calendar.current.date(byAdding: .weekOfYear, value: 1, to: initial)!
        XCTAssertEqual(vm.state.weekStart, expected)

        vm.previousWeek()
        XCTAssertEqual(vm.state.weekStart, initial)
    }

    @MainActor
    func test_addToShoppingList_setsResult() async throws {
        let expected = AggregateResponse(
            aisles: [AisleDto(name: "Produce", items: [LineItemDto(name: "carrots", quantity: 2, unit: "cups")])],
            ungrouped: []
        )
        MealPlanStubProtocol.shoppingResult = expected

        let db = try makeDB()
        let repo = makeRepo(db: db, shoppingResult: expected)
        let vm = MealPlanViewModel(repo: repo, db: db)

        vm.addToShoppingList()

        try await Task.sleep(nanoseconds: 200_000_000)

        XCTAssertEqual(vm.state.shoppingResult, expected)
        XCTAssertNil(vm.state.error)
    }
}

private final class MealPlanStubProtocol: URLProtocol {
    static var shoppingResult: AggregateResponse?

    override class func canInit(with request: URLRequest) -> Bool { true }
    override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }

    override func startLoading() {
        guard let result = MealPlanStubProtocol.shoppingResult else {
            client?.urlProtocol(self, didFailWithError: URLError(.badServerResponse))
            return
        }
        let encoder = JSONEncoder()
        encoder.keyEncodingStrategy = .convertToSnakeCase
        let data = (try? encoder.encode(result)) ?? Data()
        let response = HTTPURLResponse(
            url: request.url!,
            statusCode: 200,
            httpVersion: nil,
            headerFields: ["Content-Type": "application/json"]
        )!
        client?.urlProtocol(self, didReceive: response, cacheStoragePolicy: .notAllowed)
        client?.urlProtocol(self, didLoad: data)
        client?.urlProtocolDidFinishLoading(self)
    }

    override func stopLoading() {}
}
