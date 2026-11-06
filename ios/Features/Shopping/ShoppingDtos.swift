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

struct LineItemDto: Codable, Equatable {
    var name: String
    var quantity: Double
    var unit: String
}

struct AisleDto: Codable, Equatable {
    var name: String
    var items: [LineItemDto]
}

struct AggregateResponse: Codable, Equatable {
    var aisles: [AisleDto]
    var ungrouped: [LineItemDto]
}

struct AislesConf: Codable {
    var conf: String
}
