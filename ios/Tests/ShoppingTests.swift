import XCTest
@testable import Chalkboard

final class ShoppingTests: XCTestCase {

    // MARK: - recipeIdsInRange

    func test_recipeIdsInRange_emptyWhenNoEvents() {
        let ids = recipeIdsInRange(events: [], pinnedRecipeId: "r1", start: 0, end: 1000)
        XCTAssertTrue(ids.isEmpty)
    }

    func test_recipeIdsInRange_emptyWhenStartAfterEnd() {
        let event = ShoppingCalendarEvent(startsAt: 100, endsAt: 200, deleted: false)
        let ids = recipeIdsInRange(events: [event], pinnedRecipeId: "r1", start: 500, end: 100)
        XCTAssertTrue(ids.isEmpty)
    }

    func test_recipeIdsInRange_emptyWhenNoPinnedRecipe() {
        let event = ShoppingCalendarEvent(startsAt: 100, endsAt: 200, deleted: false)
        let ids = recipeIdsInRange(events: [event], pinnedRecipeId: nil, start: 0, end: 1000)
        XCTAssertTrue(ids.isEmpty)
    }

    func test_recipeIdsInRange_emptyWhenAllEventsDeleted() {
        let event = ShoppingCalendarEvent(startsAt: 100, endsAt: 200, deleted: true)
        let ids = recipeIdsInRange(events: [event], pinnedRecipeId: "r1", start: 0, end: 1000)
        XCTAssertTrue(ids.isEmpty)
    }

    func test_recipeIdsInRange_returnsPinnedWhenEventInRange() {
        let event = ShoppingCalendarEvent(startsAt: 100, endsAt: 200, deleted: false)
        let ids = recipeIdsInRange(events: [event], pinnedRecipeId: "r1", start: 50, end: 300)
        XCTAssertEqual(ids, ["r1"])
    }

    // MARK: - AggregateRequest scale passthrough

    func test_aggregateRequest_scalePassedThrough() throws {
        let req = AggregateRequest(recipeIds: ["r1"], scale: 2.5)
        let encoder = JSONEncoder()
        encoder.keyEncodingStrategy = .convertToSnakeCase
        let data = try encoder.encode(req)
        let json = try XCTUnwrap(try JSONSerialization.jsonObject(with: data) as? [String: Any])
        XCTAssertEqual(json["scale"] as? Double, 2.5)
        XCTAssertEqual(json["recipe_ids"] as? [String], ["r1"])
    }

    // MARK: - AggregateResponse decoding

    func test_aggregateResponse_decodesAisleGroups() async throws {
        let json = """
        {
            "aisles": [
                {"name": "Produce", "items": [{"name": "apple", "quantity": 3, "unit": ""}]}
            ],
            "ungrouped": [{"name": "salt", "quantity": 1, "unit": "tsp"}]
        }
        """
        StubURLProtocol.response = (200, Data(json.utf8))
        let api = stubbedClient()
        let response = try await api.aggregateShopping(AggregateRequest(recipeIds: ["r1"], scale: 1.0))
        XCTAssertEqual(response.aisles.count, 1)
        XCTAssertEqual(response.aisles[0].name, "Produce")
        XCTAssertEqual(response.aisles[0].items[0].name, "apple")
        XCTAssertEqual(response.ungrouped[0].name, "salt")
        XCTAssertEqual(response.ungrouped[0].unit, "tsp")
    }

    // MARK: - Helpers

    private func stubbedClient() -> ApiClient {
        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [StubURLProtocol.self]
        return ApiClient(tokens: InMemoryTokenStore(), session: URLSession(configuration: config))
    }
}
