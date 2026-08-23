import Foundation

final class EntitlementRepository {
    private let api: ApiClient

    init(api: ApiClient) {
        self.api = api
    }

    func get() async throws -> EntitlementDto {
        try await api.send("v1/entitlement", method: "GET", body: nil as String?, as: EntitlementDto.self)
    }

    func subscribe(plan: String, token: String) async throws -> EntitlementDto {
        let body = VerifyPurchaseRequest(plan: plan, purchaseToken: token)
        return try await api.send("v1/entitlement/verify", method: "POST", body: body, as: EntitlementDto.self)
    }
}
