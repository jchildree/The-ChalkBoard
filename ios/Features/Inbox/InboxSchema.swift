import Foundation
import GRDB

enum InboxSchema {
    static let migration = SchemaMigration(id: "v1_inbox") { db in
        try db.create(table: "pantry_items") { t in
            t.column("id", .text).primaryKey()
            t.column("name", .text).notNull()
            t.column("category", .text).notNull()
            t.column("quantity", .text).notNull()
            t.column("updatedAt", .integer).notNull()
        }

        try db.create(table: "papers") { t in
            t.column("id", .text).primaryKey()
            t.column("kind", .text).notNull()
            t.column("status", .text).notNull()
            t.column("title", .text).notNull()
            t.column("capturedAt", .integer).notNull()
        }

        try db.create(table: "requests") { t in
            t.column("id", .text).primaryKey()
            t.column("text", .text).notNull()
            t.column("requestedBy", .text).notNull()
            t.column("status", .text).notNull()
            t.column("createdAt", .integer).notNull()
            t.column("updatedTs", .integer).notNull()
            t.column("deleted", .boolean).notNull().defaults(to: false)
            t.column("rowVersion", .integer).notNull().defaults(to: 0)
        }

        try db.create(table: "request_pending_mutations") { t in
            t.column("id", .text).primaryKey()
        }

        try db.create(table: "requests_sync_state") { t in
            t.column("id", .integer).primaryKey()
            t.column("cursor", .integer).notNull().defaults(to: 0)
        }

        try db.execute(sql: "INSERT INTO requests_sync_state (id, cursor) VALUES (0, 0)")
    }
}
