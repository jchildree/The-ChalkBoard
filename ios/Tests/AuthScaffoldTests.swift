import XCTest
@testable import Chalkboard

final class AuthScaffoldTests: XCTestCase {

    func testInMemoryTokenStoreRoundTrips() {
        let store = InMemoryTokenStore()
        XCTAssertNil(store.session)
        store.save(Session(token: "t", userId: "u", householdId: "h"))
        XCTAssertEqual(store.token, "t")
        XCTAssertEqual(store.session, Session(token: "t", userId: "u", householdId: "h"))
        store.clear()
        XCTAssertNil(store.session)
    }

    func testRequestAddsBearerAndSnakeCaseBody() throws {
        let tokens = InMemoryTokenStore()
        tokens.save(Session(token: "abc", userId: "u", householdId: "h"))
        let client = ApiClient(tokens: tokens)

        let req = try client.makeRequest(
            "v1/households",
            method: "POST",
            body: SignupRequest(householdName: "House", email: "a@b.c", displayName: "Al", password: "pw")
        )

        XCTAssertEqual(req.value(forHTTPHeaderField: "Authorization"), "Bearer abc")
        let body = try XCTUnwrap(req.httpBody)
        let json = try XCTUnwrap(try JSONSerialization.jsonObject(with: body) as? [String: Any])
        XCTAssertEqual(json["household_name"] as? String, "House")
        XCTAssertEqual(json["display_name"] as? String, "Al")
        XCTAssertNil(json["householdName"])
    }

    func testNoTokenOmitsAuthHeader() throws {
        let client = ApiClient(tokens: InMemoryTokenStore())
        let req = try client.makeRequest("v1/auth/login", method: "POST",
                                         body: LoginRequest(email: "a@b.c", password: "pw"))
        XCTAssertNil(req.value(forHTTPHeaderField: "Authorization"))
    }

    private func stubbedClient(status: Int, body: Data) -> ApiClient {
        StubURLProtocol.response = (status, body)
        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [StubURLProtocol.self]
        let tokens = InMemoryTokenStore()
        tokens.save(Session(token: "abc", userId: "u", householdId: "h"))
        return ApiClient(tokens: tokens, session: URLSession(configuration: config))
    }

    func testLogoutSucceedsOn204EmptyBody() async throws {
        let client = stubbedClient(status: 204, body: Data())
        try await client.logout()
    }

    func testSendThrowsHttpErrorOn400WithErrorBody() async {
        let client = stubbedClient(status: 400, body: Data(#"{"error":"nope"}"#.utf8))
        do {
            try await client.logout()
            XCTFail("expected ApiError.http")
        } catch let ApiError.http(status, message) {
            XCTAssertEqual(status, 400)
            XCTAssertEqual(message, "nope")
        } catch {
            XCTFail("unexpected error: \(error)")
        }
    }
}

final class StubURLProtocol: URLProtocol {
    static var response: (status: Int, body: Data) = (204, Data())

    override class func canInit(with request: URLRequest) -> Bool { true }
    override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }
    override func stopLoading() {}

    override func startLoading() {
        let (status, body) = StubURLProtocol.response
        let http = HTTPURLResponse(url: request.url!, statusCode: status,
                                   httpVersion: nil, headerFields: nil)!
        client?.urlProtocol(self, didReceive: http, cacheStoragePolicy: .notAllowed)
        if !body.isEmpty { client?.urlProtocol(self, didLoad: body) }
        client?.urlProtocolDidFinishLoading(self)
    }
}
