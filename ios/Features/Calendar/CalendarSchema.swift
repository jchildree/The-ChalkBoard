import Foundation
import GRDB

enum CalendarSchema {
    static let migration = SchemaMigration(id: "v1_calendar") { db in
        try db.create(table: "calendar_events") { t in
            t.column("id", .text).primaryKey()
            t.column("title", .text).notNull()
            t.column("titleTs", .integer).notNull().defaults(to: 0)
            t.column("startsAt", .integer).notNull()
            t.column("startsAtTs", .integer).notNull().defaults(to: 0)
            t.column("endsAt", .integer).notNull()
            t.column("endsAtTs", .integer).notNull().defaults(to: 0)
            t.column("priority", .integer).notNull().defaults(to: 0)
            t.column("priorityTs", .integer).notNull().defaults(to: 0)
            t.column("kind", .text).notNull().defaults(to: "normal")
            t.column("kindTs", .integer).notNull().defaults(to: 0)
            t.column("isAppointment", .boolean).notNull().defaults(to: false)
            t.column("isAppointmentTs", .integer).notNull().defaults(to: 0)
            t.column("provider", .text).notNull().defaults(to: "")
            t.column("providerTs", .integer).notNull().defaults(to: 0)
            t.column("driver", .text).notNull().defaults(to: "")
            t.column("driverTs", .integer).notNull().defaults(to: 0)
            t.column("prepNotes", .text).notNull().defaults(to: "")
            t.column("prepNotesTs", .integer).notNull().defaults(to: 0)
            t.column("autoShifted", .boolean).notNull().defaults(to: false)
            t.column("autoShiftedTs", .integer).notNull().defaults(to: 0)
            t.column("deleted", .boolean).notNull().defaults(to: false)
            t.column("deletedTs", .integer).notNull().defaults(to: 0)
            t.column("source", .text).notNull().defaults(to: "local")
            t.column("externalId", .text)
            t.column("rowVersion", .integer).notNull().defaults(to: 0)
            t.column("updatedTs", .integer).notNull().defaults(to: 0)
        }

        try db.create(table: "tasks") { t in
            t.column("id", .text).primaryKey()
            t.column("title", .text).notNull()
            t.column("done", .boolean).notNull().defaults(to: false)
            t.column("tag", .text).notNull().defaults(to: "TODAY")
            t.column("updatedTs", .integer).notNull().defaults(to: 0)
        }

        try db.create(table: "calendar_pending_mutations") { t in
            t.column("id", .text).primaryKey()
        }

        try db.create(table: "calendar_sync_state") { t in
            t.column("id", .integer).primaryKey()
            t.column("cursor", .integer).notNull().defaults(to: 0)
        }

        try db.execute(sql: "INSERT INTO calendar_sync_state (id, cursor) VALUES (0, 0)")
    }
}
