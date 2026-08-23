import Foundation
import GRDB

enum ProjectsSchema {
    static let migration = SchemaMigration(id: "v1_projects") { db in
        try db.create(table: "projects") { t in
            t.column("id", .text).primaryKey()
            t.column("name", .text).notNull()
            t.column("budgetSpentCents", .integer).notNull().defaults(to: 0)
            t.column("budgetTotalCents", .integer).notNull().defaults(to: 0)
            t.column("kind", .text).notNull().defaults(to: "project")
            t.column("startDate", .text)
            t.column("endDate", .text)
            t.column("updatedTs", .integer).notNull().defaults(to: 0)
            t.column("deleted", .boolean).notNull().defaults(to: false)
            t.column("rowVersion", .integer).notNull().defaults(to: 0)
        }

        try db.create(table: "project_steps") { t in
            t.column("id", .text).primaryKey()
            t.column("projectId", .text).notNull()
            t.column("name", .text).notNull()
            t.column("note", .text).notNull().defaults(to: "")
            t.column("done", .boolean).notNull().defaults(to: false)
            t.column("orderIdx", .integer).notNull().defaults(to: 0)
            t.column("updatedTs", .integer).notNull().defaults(to: 0)
            t.column("deleted", .boolean).notNull().defaults(to: false)
            t.column("rowVersion", .integer).notNull().defaults(to: 0)
        }

        try db.create(table: "project_supply_items") { t in
            t.column("id", .text).primaryKey()
            t.column("projectId", .text).notNull()
            t.column("name", .text).notNull()
            t.column("quantity", .integer).notNull().defaults(to: 1)
            t.column("groceryItemId", .text)
            t.column("updatedTs", .integer).notNull().defaults(to: 0)
            t.column("deleted", .boolean).notNull().defaults(to: false)
            t.column("rowVersion", .integer).notNull().defaults(to: 0)
        }

        try db.create(table: "project_pending_mutations") { t in
            t.column("entityType", .text).notNull()
            t.column("entityId", .text).notNull()
            t.primaryKey(["entityType", "entityId"])
        }

        try db.create(table: "project_sync_state") { t in
            t.column("id", .integer).primaryKey()
            t.column("cursor", .integer).notNull().defaults(to: 0)
        }

        try db.execute(sql: "INSERT INTO project_sync_state (id, cursor) VALUES (0, 0)")
    }
}
