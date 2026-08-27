import Foundation
import GRDB

struct DinnerPin: Codable, Equatable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "dinner_pins"
    static let singleRow = 0

    var id: Int
    var recipeId: String
    var updatedTs: Int64

    init(recipeId: String, updatedTs: Int64, id: Int = DinnerPin.singleRow) {
        self.id = id
        self.recipeId = recipeId
        self.updatedTs = updatedTs
    }
}

enum CookbookSchema {
    static let migration = SchemaMigration(id: "v1_dinner_pins") { db in
        try db.create(table: "dinner_pins") { t in
            t.primaryKey("id", .integer)
            t.column("recipeId", .text).notNull()
            t.column("updatedTs", .integer).notNull().defaults(to: 0)
        }
    }
}

final class DinnerPinStore {
    private let db: AppDatabase

    init(db: AppDatabase) {
        self.db = db
    }

    func set(recipeId: String, now: Int64) throws {
        try db.dbQueue.write { dbc in
            try DinnerPin(recipeId: recipeId, updatedTs: now).save(dbc)
        }
    }

    func clear() throws {
        try db.dbQueue.write { dbc in
            _ = try DinnerPin.deleteOne(dbc, key: DinnerPin.singleRow)
        }
    }

    func current() throws -> DinnerPin? {
        try db.dbQueue.read { dbc in
            try DinnerPin.fetchOne(dbc, key: DinnerPin.singleRow)
        }
    }

    func observe() -> ValueObservation<ValueReducers.Fetch<DinnerPin?>> {
        ValueObservation.tracking { dbc in
            try DinnerPin.fetchOne(dbc, key: DinnerPin.singleRow)
        }
    }
}
