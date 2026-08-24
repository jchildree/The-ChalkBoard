import Foundation

extension ApiClient {
    func chalkyChat(_ req: ChalkyChatRequest) async throws -> ChalkyChatResponse {
        try await send("v1/chalky/chat", method: "POST", body: req, as: ChalkyChatResponse.self)
    }
}
