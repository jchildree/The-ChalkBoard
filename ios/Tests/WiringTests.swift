import XCTest
import GRDB
@testable import Chalkboard

final class WiringTests: XCTestCase {

    func test_allMigrationsApply() throws {
        XCTAssertNoThrow(try AppDatabase.inMemory(migrations: AppDatabase.defaultMigrations))
    }

    // Migrations run in this order on every install; a reorder or a missing
    // entry changes the schema, so pin the exact sequence, not just a count.
    func test_defaultMigrationsOrder() {
        XCTAssertEqual(AppDatabase.defaultMigrations.map(\.id), [
            "v1_recipes",
            "v1_inbox",
            "v1_calendar",
            "v1_projects",
            "v1_health",
            "v1_items",
            "v1_dinner_pins",
            "v1_recipes_community",
            "v1_meal_plan",
        ])
    }

    func test_healthSyncRepoIsSyncable() throws {
        let db = try AppDatabase.inMemory(migrations: AppDatabase.defaultMigrations)
        let api = ApiClient(tokens: InMemoryTokenStore())
        let repo: Syncable = HealthLogsSyncRepository(db: db, api: api)
        XCTAssertEqual(repo.name, "health")
    }

    func test_quickActionTabsAreValidShellTabs() {
        let targets: Set<AppShell.Tab> = [.inbox, .calendar, .shopping, .chalky]
        XCTAssertTrue(targets.isSubset(of: Set(AppShell.Tab.allCases)))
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
