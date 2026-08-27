import Foundation
import GRDB

struct Recipe: Codable, Equatable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "recipes"

    var id: String
    var title: String
    var description: String
    var minutes: Int
    var cuisine: String
    var protein: String
    var ingredients: String
    var steps: String
    var allergens: String
    var cookSource: String
    var parsedJson: String?
    var updatedTs: Int64
    var deleted: Bool
    var rowVersion: Int64
    var isCommunity: Bool
}

extension Recipe {
    init(dto: RecipeDto) {
        self.init(
            id: dto.id,
            title: dto.title,
            description: dto.description,
            minutes: dto.minutes,
            cuisine: dto.cuisine,
            protein: dto.protein,
            ingredients: dto.ingredients,
            steps: dto.steps,
            allergens: dto.allergens,
            cookSource: dto.cookSource,
            parsedJson: Recipe.encodeParsed(dto.parsed),
            updatedTs: dto.updatedTs,
            deleted: dto.deleted,
            rowVersion: dto.rowVersion,
            isCommunity: dto.isCommunity
        )
    }

    func toDto() -> RecipeDto {
        RecipeDto(
            id: id,
            title: title,
            description: description,
            minutes: minutes,
            cuisine: cuisine,
            protein: protein,
            ingredients: ingredients,
            steps: steps,
            allergens: allergens,
            cookSource: cookSource,
            parsed: Recipe.decodeParsed(parsedJson),
            updatedTs: updatedTs,
            deleted: deleted,
            rowVersion: rowVersion,
            isCommunity: isCommunity
        )
    }

    static func encodeParsed(_ parsed: ParsedRecipeDto?) -> String? {
        guard let parsed else { return nil }
        guard let data = try? JSONEncoder().encode(parsed) else { return nil }
        return String(data: data, encoding: .utf8)
    }

    static func decodeParsed(_ json: String?) -> ParsedRecipeDto? {
        guard let json, let data = json.data(using: .utf8) else { return nil }
        return try? JSONDecoder().decode(ParsedRecipeDto.self, from: data)
    }
}

struct RecipePendingMutation: Codable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "recipe_pending_mutations"
    var recipeId: String
}

struct RecipeSyncState: Codable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "recipes_sync_state"
    var id: Int
    var cursor: Int64

    static let singletonId = 0
}
