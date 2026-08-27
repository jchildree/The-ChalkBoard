import Foundation
import GRDB

struct GroceryItem: Codable, Equatable, FetchableRecord, PersistableRecord {
    static let databaseTableName = "items"

    var id: String
    var name: String
    var checked: Bool
    var quantity: String
    var category: String
    var nameTs: Int64
    var checkedTs: Int64
    var quantityTs: Int64
    var categoryTs: Int64
    var updatedTs: Int64
    var deleted: Bool
    var rowVersion: Int64
}

enum ItemsSchema {
    static let migration = SchemaMigration(id: "v1_items") { db in
        try db.create(table: "items") { t in
            t.primaryKey("id", .text)
            t.column("name", .text).notNull().defaults(to: "")
            t.column("checked", .boolean).notNull().defaults(to: false)
            t.column("quantity", .text).notNull().defaults(to: "")
            t.column("category", .text).notNull().defaults(to: "")
            t.column("nameTs", .integer).notNull().defaults(to: 0)
            t.column("checkedTs", .integer).notNull().defaults(to: 0)
            t.column("quantityTs", .integer).notNull().defaults(to: 0)
            t.column("categoryTs", .integer).notNull().defaults(to: 0)
            t.column("updatedTs", .integer).notNull().defaults(to: 0)
            t.column("deleted", .boolean).notNull().defaults(to: false)
            t.column("rowVersion", .integer).notNull().defaults(to: 0)
        }
    }
}

// ponytail: /v1/sync push/pull for items deferred; Inbox/Projects/Home write
// locally for now, network sync wired when the items sync endpoint lands.
final class ItemsStore {
    private let db: AppDatabase

    init(db: AppDatabase) {
        self.db = db
    }

    func addItem(_ item: GroceryItem) throws {
        try db.dbQueue.write { dbc in try item.save(dbc) }
    }

    func observeAll() -> ValueObservation<ValueReducers.Fetch<[GroceryItem]>> {
        ValueObservation.tracking { dbc in
            try GroceryItem
                .filter(Column("deleted") == false)
                .order(Column("name"))
                .fetchAll(dbc)
        }
    }

    func all() throws -> [GroceryItem] {
        try db.dbQueue.read { dbc in
            try GroceryItem.filter(Column("deleted") == false).order(Column("name")).fetchAll(dbc)
        }
    }
}
