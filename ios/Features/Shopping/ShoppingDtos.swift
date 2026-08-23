import Foundation

struct AggregateRequest: Encodable {
    var recipeIds: [String]
    var inline: [InlineSource] = []
    var scale: Double = 1.0
}

struct InlineSource: Encodable {
    var cookSource: String
    var scale: Double = 1.0
}

struct LineItemDto: Decodable, Equatable {
    var name: String
    var quantity: Double
    var unit: String
}

struct AisleDto: Decodable, Equatable {
    var name: String
    var items: [LineItemDto]
}

struct AggregateResponse: Decodable, Equatable {
    var aisles: [AisleDto]
    var ungrouped: [LineItemDto]
}

struct AislesConf: Codable {
    var conf: String
}
