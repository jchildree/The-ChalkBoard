import XCTest
@testable import Chalkboard

final class SettingsTests: XCTestCase {

    // MARK: - EntitlementDto

    func test_isActive_trueWhenStatusActive() {
        let dto = EntitlementDto(plan: "plus", status: "active", updatedTs: 0)
        XCTAssertTrue(dto.isActive)
    }

    func test_isActive_falseWhenStatusInactive() {
        let dto = EntitlementDto(plan: "free", status: "inactive", updatedTs: 0)
        XCTAssertFalse(dto.isActive)
    }

    // MARK: - EntitlementRepository

    func test_get_decodesResponse() async throws {
        let json = """
        {"plan":"plus","status":"active","updated_ts":9999}
        """
        StubURLProtocol.response = (200, Data(json.utf8))
        let api = stubbedClient()
        let repo = EntitlementRepository(api: api)

        let dto = try await repo.get()

        XCTAssertEqual(dto.plan, "plus")
        XCTAssertEqual(dto.status, "active")
        XCTAssertTrue(dto.isActive)
    }

    func test_subscribe_postsVerifyBody() async throws {
        let json = """
        {"plan":"plus","status":"active","updated_ts":9999}
        """
        StubURLProtocol.response = (200, Data(json.utf8))
        let api = stubbedClient()
        let repo = EntitlementRepository(api: api)

        let dto = try await repo.subscribe(plan: "plus", token: "stub-purchase-token")

        XCTAssertEqual(dto.plan, "plus")
        XCTAssertTrue(dto.isActive)
    }

    // MARK: - Helpers

    private func stubbedClient() -> ApiClient {
        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [StubURLProtocol.self]
        return ApiClient(tokens: InMemoryTokenStore(), session: URLSession(configuration: config))
    }
}
