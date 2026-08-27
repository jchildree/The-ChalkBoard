import GRDB

struct SchemaMigration {
    let id: String
    let migrate: (GRDB.Database) throws -> Void
}
