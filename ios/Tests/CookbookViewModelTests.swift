import XCTest
@testable import Chalkboard

@MainActor
final class CookbookViewModelTests: XCTestCase {

    private func makeVM(pantry: [String] = []) throws -> CookbookViewModel {
        let db = try AppDatabase.inMemory(migrations: [AppDatabase.recipesMigration, AppDatabase.recipesCommunityMigration, CookbookSchema.migration])
        let repo = RecipeSyncRepository(db: db, api: ApiClient(tokens: InMemoryTokenStore()))
        let pins = DinnerPinStore(db: db)
        let prefs = AllergenPrefs(defaults: UserDefaults(suiteName: "test-\(UUID().uuidString)")!)
        return CookbookViewModel(db: db, recipes: repo, pins: pins, prefs: prefs, pantryNames: { pantry })
    }

    func testSeedsFourRecipes() throws {
        let vm = try makeVM()
        XCTAssertEqual(vm.rows.count, 4)
    }

    func testPantryMatchProjection() throws {
        let vm = try makeVM(pantry: ["spaghetti", "garlic"])
        let row = try XCTUnwrap(vm.rows.first { $0.id == "seed-spaghetti" })
        XCTAssertEqual(row.matchedCount, 2)
        XCTAssertEqual(row.totalCount, 5)
    }

    func testAvoidedAllergensWarn() throws {
        let vm = try makeVM()
        vm.toggleAvoid("milk")
        let row = try XCTUnwrap(vm.rows.first { $0.id == "seed-oats" })
        XCTAssertEqual(row.warnings, ["milk"])
    }

    func testHideFlaggedFiltersRows() throws {
        let vm = try makeVM()
        vm.toggleAvoid("milk")
        vm.setHideFlagged(true)
        XCTAssertNil(vm.rows.first { $0.id == "seed-oats" })
    }

    func testTogglePinWritesDinnerPin() throws {
        let db = try AppDatabase.inMemory(migrations: [AppDatabase.recipesMigration, AppDatabase.recipesCommunityMigration, CookbookSchema.migration])
        let repo = RecipeSyncRepository(db: db, api: ApiClient(tokens: InMemoryTokenStore()))
        let pins = DinnerPinStore(db: db)
        let prefs = AllergenPrefs(defaults: UserDefaults(suiteName: "test-\(UUID().uuidString)")!)
        let vm = CookbookViewModel(db: db, recipes: repo, pins: pins, prefs: prefs)

        vm.togglePin("seed-tacos")
        XCTAssertEqual(vm.pinnedId, "seed-tacos")
        XCTAssertEqual(try pins.current()?.recipeId, "seed-tacos")

        vm.togglePin("seed-tacos")
        XCTAssertNil(vm.pinnedId)
        XCTAssertNil(try pins.current())
    }
}
