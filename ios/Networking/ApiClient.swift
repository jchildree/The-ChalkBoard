import Foundation

enum ApiError: Error, Equatable {
    case http(status: Int, message: String)
    case transport(String)
    case decoding(String)
}

protocol TokenProviding {
    var token: String? { get }
}

final class ApiClient {
    private let baseURL: URL
    private let session: URLSession
    private let tokens: TokenProviding
    private let encoder: JSONEncoder
    private let decoder: JSONDecoder

    init(baseURL: URL = URL(string: "http://localhost:8080")!,
         tokens: TokenProviding,
         session: URLSession = .shared) {
        self.baseURL = baseURL
        self.tokens = tokens
        self.session = session
        self.encoder = JSONEncoder()
        self.encoder.keyEncodingStrategy = .convertToSnakeCase
        self.decoder = JSONDecoder()
        self.decoder.keyDecodingStrategy = .convertFromSnakeCase
    }

    func makeRequest<Body: Encodable>(_ path: String, method: String, body: Body?) throws -> URLRequest {
        var request = URLRequest(url: baseURL.appendingPathComponent(path))
        request.httpMethod = method
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        if let token = tokens.token {
            request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
        }
        if let body = body {
            request.httpBody = try encoder.encode(body)
        }
        return request
    }

    func send<Body: Encodable, Response: Decodable>(
        _ path: String, method: String, body: Body?, as: Response.Type
    ) async throws -> Response {
        let data = try await perform(path, method: method, body: body)
        do {
            return try decoder.decode(Response.self, from: data)
        } catch {
            throw ApiError.decoding(error.localizedDescription)
        }
    }

    func send<Body: Encodable>(_ path: String, method: String, body: Body?) async throws {
        _ = try await perform(path, method: method, body: body)
    }

    @discardableResult
    private func perform<Body: Encodable>(_ path: String, method: String, body: Body?) async throws -> Data {
        let request = try makeRequest(path, method: method, body: body)
        let data: Data
        let response: URLResponse
        do {
            (data, response) = try await session.data(for: request)
        } catch {
            throw ApiError.transport(error.localizedDescription)
        }
        guard let http = response as? HTTPURLResponse else {
            throw ApiError.transport("no HTTP response")
        }
        guard (200..<300).contains(http.statusCode) else {
            let message = (try? decoder.decode(ErrorResponse.self, from: data))?.error ?? "request failed"
            throw ApiError.http(status: http.statusCode, message: message)
        }
        return data
    }

    func download(_ path: String, method: String) async throws -> Data {
        try await perform(path, method: method, body: ApiClient.noBody)
    }

    private struct Empty: Encodable {}
    private static let noBody: Empty? = nil

    func signup(_ req: SignupRequest) async throws -> AuthResponse {
        try await send("v1/households", method: "POST", body: req, as: AuthResponse.self)
    }

    func login(_ req: LoginRequest) async throws -> AuthResponse {
        try await send("v1/auth/login", method: "POST", body: req, as: AuthResponse.self)
    }

    func acceptInvite(_ req: AcceptInviteRequest) async throws -> AuthResponse {
        try await send("v1/invites/accept", method: "POST", body: req, as: AuthResponse.self)
    }

    func createInvite(_ req: CreateInviteRequest) async throws -> InviteResponse {
        try await send("v1/invites", method: "POST", body: req, as: InviteResponse.self)
    }

    func logout() async throws {
        try await send("v1/auth/logout", method: "POST", body: ApiClient.noBody)
    }
}
