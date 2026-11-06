import Foundation

struct OcrRequest: Codable {
    var imageBase64: String
    var mediaType: String
}

struct OcrLineItemDto: Codable {
    var name: String
    var quantity: String
    var unit: String
    var priceCents: Int?
}

struct OcrResponse: Codable {
    var items: [OcrLineItemDto]
}

struct OcrLineItem: Equatable {
    var name: String
    var quantity: String
    var unit: String
    var priceCents: Int?
}

extension OcrLineItemDto {
    func toDomain() -> OcrLineItem {
        OcrLineItem(name: name, quantity: quantity, unit: unit, priceCents: priceCents)
    }
}

extension ApiClient {
    func scanReceipt(_ req: OcrRequest) async throws -> OcrResponse {
        try await send("v1/inbox/ocr", method: "POST", body: req, as: OcrResponse.self)
    }
}
