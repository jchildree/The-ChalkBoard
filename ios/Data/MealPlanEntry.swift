import Foundation
import GRDB

struct MealPlanEntry: Codable, Equatable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "meal_plan_entries"

    var id: String
    var recipeId: String
    var plannedDate: String
    var mealType: String
    var servings: Int
    var updatedTs: Int64
    var deleted: Bool
    var rowVersion: Int64
}

struct MealPlanSyncState: Codable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "meal_plan_sync_state"
    static let singletonId = 0

    var id: Int
    var cursor: Int64
}

struct MealPlanEntryDto: Codable {
    var id: String
    var recipeId: String
    var plannedDate: String
    var mealType: String
    var servings: Int
    var updatedTs: Int64
    var deleted: Bool
    var rowVersion: Int64
}

struct MealPlanSyncRequest: Encodable {
    var since: Int64
    var mutations: [MealPlanEntryDto]
}

struct MealPlanSyncResponse: Decodable {
    var cursor: Int64
    var entries: [MealPlanEntryDto]
}

struct MealPlanShoppingListRequest: Encodable {
    var startDate: String
    var endDate: String
}

enum MealPlanSchema {
    static let migration = SchemaMigration(id: "v1_meal_plan") { db in
        try db.create(table: "meal_plan_entries") { t in
            t.primaryKey("id", .text)
            t.column("recipeId", .text).notNull()
            t.column("plannedDate", .text).notNull()
            t.column("mealType", .text).notNull()
            t.column("servings", .integer).notNull().defaults(to: 2)
            t.column("updatedTs", .integer).notNull().defaults(to: 0)
            t.column("deleted", .boolean).notNull().defaults(to: false)
            t.column("rowVersion", .integer).notNull().defaults(to: 0)
        }
        try db.create(table: "meal_plan_sync_state") { t in
            t.primaryKey("id", .integer)
            t.column("cursor", .integer).notNull().defaults(to: 0)
        }
    }
}
