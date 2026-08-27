import Foundation
import GRDB

final class AppDatabase {
    let dbQueue: DatabaseQueue

    init(dbQueue: DatabaseQueue) {
        self.dbQueue = dbQueue
    }

    static func onDisk(migrations: [SchemaMigration] = defaultMigrations) throws -> AppDatabase {
        let dir = try FileManager.default.url(
            for: .applicationSupportDirectory, in: .userDomainMask, appropriateFor: nil, create: true
        )
        let queue = try DatabaseQueue(path: dir.appendingPathComponent("chalkboard.sqlite").path)
        let db = AppDatabase(dbQueue: queue)
        try db.migrate(migrations)
        return db
    }

    static func inMemory(migrations: [SchemaMigration] = defaultMigrations) throws -> AppDatabase {
        let db = AppDatabase(dbQueue: try DatabaseQueue())
        try db.migrate(migrations)
        return db
    }

    private func migrate(_ migrations: [SchemaMigration]) throws {
        var migrator = DatabaseMigrator()
        for migration in migrations {
            migrator.registerMigration(migration.id, migrate: migration.migrate)
        }
        try migrator.migrate(dbQueue)
    }

    static let defaultMigrations: [SchemaMigration] = [
        recipesMigration,
        InboxSchema.migration,
        CalendarSchema.migration,
        ProjectsSchema.migration,
        HealthSchema.migration,
        ItemsSchema.migration,
        CookbookSchema.migration,
        recipesCommunityMigration,
        MealPlanSchema.migration,
    ]

    static let recipesCommunityMigration = SchemaMigration(id: "v1_recipes_community") { db in
        try db.alter(table: "recipes") { t in
            t.add(column: "isCommunity", .boolean).notNull().defaults(to: false)
        }
    }

    static let recipesMigration = SchemaMigration(id: "v1_recipes") { db in
        try db.create(table: "recipes") { t in
            t.primaryKey("id", .text)
            t.column("title", .text).notNull().defaults(to: "")
            t.column("description", .text).notNull().defaults(to: "")
            t.column("minutes", .integer).notNull().defaults(to: 0)
            t.column("cuisine", .text).notNull().defaults(to: "")
            t.column("protein", .text).notNull().defaults(to: "")
            t.column("ingredients", .text).notNull().defaults(to: "")
            t.column("steps", .text).notNull().defaults(to: "")
            t.column("allergens", .text).notNull().defaults(to: "")
            t.column("cookSource", .text).notNull().defaults(to: "")
            t.column("parsedJson", .text)
            t.column("updatedTs", .integer).notNull().defaults(to: 0)
            t.column("deleted", .boolean).notNull().defaults(to: false)
            t.column("rowVersion", .integer).notNull().defaults(to: 0)
        }
        try db.create(table: "recipe_pending_mutations") { t in
            t.primaryKey("recipeId", .text)
        }
        try db.create(table: "recipes_sync_state") { t in
            t.primaryKey("id", .integer)
            t.column("cursor", .integer).notNull().defaults(to: 0)
        }
    }
}
