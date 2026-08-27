import Foundation

extension ApiClient {
    func aggregateShopping(_ req: AggregateRequest) async throws -> AggregateResponse {
        try await send("v1/shopping/aggregate", method: "POST", body: req, as: AggregateResponse.self)
    }

    func getAisles() async throws -> AislesConf {
        try await send("v1/shopping/aisles", method: "GET", body: String?.none, as: AislesConf.self)
    }

    func putAisles(_ conf: AislesConf) async throws {
        try await send("v1/shopping/aisles", method: "PUT", body: conf)
    }
}
