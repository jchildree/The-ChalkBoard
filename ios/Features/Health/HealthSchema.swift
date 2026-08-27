import Foundation
import GRDB

enum HealthSchema {
    static let migration = SchemaMigration(id: "v1_health") { db in
        try db.create(table: "weight_entries") { t in
            t.column("id", .text).primaryKey()
            t.column("weightLbs", .double).notNull()
            t.column("loggedAt", .integer).notNull()
            t.column("updatedTs", .integer).notNull().defaults(to: 0)
            t.column("deleted", .boolean).notNull().defaults(to: false)
            t.column("rowVersion", .integer).notNull().defaults(to: 0)
        }

        try db.create(table: "walk_entries") { t in
            t.column("id", .text).primaryKey()
            t.column("day", .text).notNull()
            t.column("miles", .double).notNull()
            t.column("loggedAt", .integer).notNull()
            t.column("updatedTs", .integer).notNull().defaults(to: 0)
            t.column("deleted", .boolean).notNull().defaults(to: false)
            t.column("rowVersion", .integer).notNull().defaults(to: 0)
        }

        try db.create(table: "walk_pending_mutations") { t in
            t.column("walkId", .text).primaryKey()
        }

        try db.create(table: "weight_pending_mutations") { t in
            t.column("weightId", .text).primaryKey()
        }

        try db.create(table: "health_logs_sync_state") { t in
            t.column("id", .integer).primaryKey()
            t.column("cursorWalks", .integer).notNull().defaults(to: 0)
            t.column("cursorWeights", .integer).notNull().defaults(to: 0)
        }

        try db.execute(sql: "INSERT INTO health_logs_sync_state (id, cursorWalks, cursorWeights) VALUES (0, 0, 0)")
    }
}
