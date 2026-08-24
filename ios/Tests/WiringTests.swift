import XCTest
import GRDB
@testable import Chalkboard

final class WiringTests: XCTestCase {

    func test_allMigrationsApply() throws {
        XCTAssertNoThrow(try AppDatabase.inMemory(migrations: AppDatabase.defaultMigrations))
    }

    func test_defaultMigrationsCount() {
        XCTAssertEqual(AppDatabase.defaultMigrations.count, 7)
    }

    func test_allExpectedTablesExist() throws {
        let db = try AppDatabase.inMemory(migrations: AppDatabase.defaultMigrations)
        try db.dbQueue.read { dbc in
            XCTAssertTrue(try dbc.tableExists("recipes"))
            XCTAssertTrue(try dbc.tableExists("pantry_items"))
            XCTAssertTrue(try dbc.tableExists("calendar_events"))
            XCTAssertTrue(try dbc.tableExists("projects"))
            XCTAssertTrue(try dbc.tableExists("weight_entries"))
            XCTAssertTrue(try dbc.tableExists("items"))
            XCTAssertTrue(try dbc.tableExists("dinner_pins"))
        }
    }
}
