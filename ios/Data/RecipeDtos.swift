import Foundation

struct ParsedIngredientDto: Codable, Equatable {
    let name: String
    var quantity: Double = 0
    var unit: String = ""
}

struct ParsedCookwareDto: Codable, Equatable {
    let name: String
    var quantity: Double = 0
}

struct ParsedTimerDto: Codable, Equatable {
    let name: String
    var seconds: Double = 0
    var raw: String = ""
}

struct ParsedRecipeDto: Codable, Equatable {
    var ingredients: [ParsedIngredientDto] = []
    var cookware: [ParsedCookwareDto] = []
    var timers: [ParsedTimerDto] = []
    var steps: [String] = []
    var metadata: [String: String] = [:]
    var servings: Int = 0
}

struct RecipeDto: Codable, Equatable, Identifiable {
    let id: String
    var title: String = ""
    var description: String = ""
    var minutes: Int = 0
    var cuisine: String = ""
    var protein: String = ""
    var ingredients: String = ""
    var steps: String = ""
    var allergens: String = ""
    var cookSource: String = ""
    var parsed: ParsedRecipeDto? = nil
    var updatedTs: Int64 = 0
    var deleted: Bool = false
    var rowVersion: Int64 = 0
    var isCommunity: Bool = false
}

struct ImportRecipeRequest: Encodable {
    let cookSource: String
    let title: String
    let ingredients: [String]
}

struct ImportedRecipeDto: Decodable {
    let cookSource: String
    let title: String
    let ingredients: [String]
}

struct DedupCheckRequest: Encodable {
    let title: String
    let ingredients: [String]
}

struct DedupCandidate: Decodable {
    let id: String
    let title: String
    let titleSimilarity: Double
    let ingredientOverlap: Double
}

struct DedupResponse: Decodable {
    let candidates: [DedupCandidate]
}


struct RecipeSyncRequest: Encodable {
    let since: Int64
    let mutations: [RecipeDto]
}

struct RecipeSyncResponse: Decodable {
    let cursor: Int64
    let recipes: [RecipeDto]
}
