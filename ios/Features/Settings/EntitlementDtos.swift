import Foundation

struct EntitlementDto: Codable {
    let plan: String
    let status: String
    let updatedTs: Int64

    var isActive: Bool { status == "active" }
}

struct VerifyPurchaseRequest: Encodable {
    let plan: String
    let purchaseToken: String
}
