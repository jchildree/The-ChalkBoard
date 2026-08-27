import XCTest
import GRDB
@testable import Chalkboard

final class AppDatabaseMigrationTests: XCTestCase {

    func testRegistersEveryMigration() throws {
        let one = SchemaMigration(id: "m_one") { db in
            try db.create(table: "one") { $0.primaryKey("id", .text) }
        }
        let two = SchemaMigration(id: "m_two") { db in
            try db.create(table: "two") { $0.primaryKey("id", .text) }
        }
        let db = try AppDatabase.inMemory(migrations: [one, two])

        try db.dbQueue.read { dbc in
            XCTAssertTrue(try dbc.tableExists("one"))
            XCTAssertTrue(try dbc.tableExists("two"))
        }
    }

    func testDefaultMigrationsKeepRecipes() throws {
        let db = try AppDatabase.inMemory()
        try db.dbQueue.read { dbc in
            XCTAssertTrue(try dbc.tableExists("recipes"))
        }
    }

    func testItemsMigrationCreatesTable() throws {
        let db = try AppDatabase.inMemory(migrations: [ItemsSchema.migration])
        try db.dbQueue.read { dbc in
            XCTAssertTrue(try dbc.tableExists("items"))
        }
    }

    func testInboxAndCalendarMigrationsCoexist() throws {
        let db = try AppDatabase.inMemory(migrations: [
            AppDatabase.recipesMigration,
            InboxSchema.migration,
            CalendarSchema.migration,
        ])
        try db.dbQueue.read { dbc in
            XCTAssertTrue(try dbc.tableExists("pantry_items"))
            XCTAssertTrue(try dbc.tableExists("requests"))
            XCTAssertTrue(try dbc.tableExists("calendar_events"))
            XCTAssertTrue(try dbc.tableExists("tasks"))
        }
    }
}
