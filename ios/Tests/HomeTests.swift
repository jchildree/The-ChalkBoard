import XCTest
@testable import Chalkboard

final class HomeTests: XCTestCase {

    // MARK: - buildReminders

    func test_buildReminders_lowStockAppearsInResult() {
        let pantry = [PantryItem(id: "p1", name: "Milk", category: "dairy", quantity: "1", updatedAt: 0)]
        let result = buildReminders(pantry: pantry, requests: [])
        XCTAssertTrue(result.contains { $0.text.contains("Milk") })
        XCTAssertTrue(result.contains { $0.icon == "cart" })
    }

    func test_buildReminders_nonLowStockExcluded() {
        let pantry = [PantryItem(id: "p1", name: "Rice", category: "grain", quantity: "5", updatedAt: 0)]
        let result = buildReminders(pantry: pantry, requests: [])
        XCTAssertFalse(result.contains { $0.text.contains("Rice") })
    }

    func test_buildReminders_openRequestAppearsInResult() {
        let req = Request(id: "r1", text: "Need batteries", requestedBy: "Kid",
                          status: "pending", createdAt: 0, updatedTs: 0, deleted: false, rowVersion: 0)
        let result = buildReminders(pantry: [], requests: [req])
        XCTAssertTrue(result.contains { $0.text == "Need batteries" })
        XCTAssertTrue(result.contains { $0.icon == "envelope" })
    }

    func test_buildReminders_doneRequestExcluded() {
        let req = Request(id: "r1", text: "Done thing", requestedBy: "Kid",
                          status: "done", createdAt: 0, updatedTs: 0, deleted: false, rowVersion: 0)
        let result = buildReminders(pantry: [], requests: [req])
        XCTAssertFalse(result.contains { $0.text == "Done thing" })
    }

    func test_buildReminders_deletedRequestExcluded() {
        let req = Request(id: "r2", text: "Deleted thing", requestedBy: "Kid",
                          status: "pending", createdAt: 0, updatedTs: 0, deleted: true, rowVersion: 0)
        let result = buildReminders(pantry: [], requests: [req])
        XCTAssertFalse(result.contains { $0.text == "Deleted thing" })
    }

    func test_buildReminders_pantryCapAt15() {
        let pantry = (1...20).map { i in
            PantryItem(id: "p\(i)", name: "Item\(i)", category: "cat", quantity: "0", updatedAt: 0)
        }
        let result = buildReminders(pantry: pantry, requests: [])
        let cartItems = result.filter { $0.icon == "cart" }
        XCTAssertEqual(cartItems.count, 15)
    }

    func test_buildReminders_combinedCapAt15() {
        let pantry = (1...10).map { i in
            PantryItem(id: "p\(i)", name: "Item\(i)", category: "cat", quantity: "0", updatedAt: 0)
        }
        let requests = (1...10).map { i in
            Request(id: "r\(i)", text: "Request\(i)", requestedBy: "Kid",
                    status: "pending", createdAt: 0, updatedTs: 0, deleted: false, rowVersion: 0)
        }
        let result = buildReminders(pantry: pantry, requests: requests)
        XCTAssertLessThanOrEqual(result.count, 15)
    }

    func test_buildReminders_mergedOutputFrom6Inputs() {
        let pantry = (1...3).map { i in
            PantryItem(id: "p\(i)", name: "Item\(i)", category: "cat", quantity: "1", updatedAt: 0)
        }
        let requests = (1...3).map { i in
            Request(id: "r\(i)", text: "Request\(i)", requestedBy: "Kid",
                    status: "pending", createdAt: 0, updatedTs: 0, deleted: false, rowVersion: 0)
        }
        let result = buildReminders(pantry: pantry, requests: requests)
        XCTAssertEqual(result.count, 6)
        XCTAssertEqual(result.filter { $0.icon == "cart" }.count, 3)
        XCTAssertEqual(result.filter { $0.icon == "envelope" }.count, 3)
    }

    // MARK: - computeTonight

    func test_computeTonight_nilWhenNoPin() {
        let result = computeTonight(pin: nil, recipes: [], pantry: [])
        XCTAssertNil(result)
    }

    func test_computeTonight_nilWhenPinRecipeNotFound() {
        let pin = DinnerPin(recipeId: "missing", updatedTs: 0)
        let result = computeTonight(pin: pin, recipes: [], pantry: [])
        XCTAssertNil(result)
    }

    func test_computeTonight_nonNilWhenPinMatchesRecipe() {
        let pin = DinnerPin(recipeId: "r1", updatedTs: 0)
        let recipe = makeRecipe(id: "r1", title: "Pasta", minutes: 30, ingredients: "pasta, salt")
        let result = computeTonight(pin: pin, recipes: [recipe], pantry: [])
        XCTAssertNotNil(result)
        XCTAssertEqual(result?.title, "Pasta")
        XCTAssertEqual(result?.minutes, 30)
    }

    func test_computeTonight_matchPercentAboveZeroWhenPantryHasIngredient() {
        let pin = DinnerPin(recipeId: "r1", updatedTs: 0)
        let recipe = makeRecipe(id: "r1", title: "Eggs Benedict", minutes: 20, ingredients: "egg, butter, ham")
        let pantry = [PantryItem(id: "p1", name: "egg", category: "protein", quantity: "6", updatedAt: 0)]
        let result = computeTonight(pin: pin, recipes: [recipe], pantry: pantry)
        XCTAssertNotNil(result)
        XCTAssertGreaterThan(result!.matchPercent, 0)
    }

    func test_computeTonight_matchPercentZeroWhenPantryEmpty() {
        let pin = DinnerPin(recipeId: "r1", updatedTs: 0)
        let recipe = makeRecipe(id: "r1", title: "Steak", minutes: 25, ingredients: "beef, salt, pepper")
        let result = computeTonight(pin: pin, recipes: [recipe], pantry: [])
        XCTAssertEqual(result?.matchPercent, 0)
    }

    func test_computeTonight_allergensPassedThrough() {
        let pin = DinnerPin(recipeId: "r1", updatedTs: 0)
        let recipe = makeRecipe(id: "r1", title: "Peanut Noodles", minutes: 15,
                                ingredients: "noodles, peanut sauce", allergens: "peanut, soy")
        let result = computeTonight(pin: pin, recipes: [recipe], pantry: [])
        XCTAssertEqual(result?.allergens, ["peanut", "soy"])
    }

    // MARK: - Helpers

    private func makeRecipe(
        id: String,
        title: String,
        minutes: Int,
        ingredients: String,
        allergens: String = ""
    ) -> Recipe {
        Recipe(
            id: id,
            title: title,
            description: "",
            minutes: minutes,
            cuisine: "",
            protein: "",
            ingredients: ingredients,
            steps: "",
            allergens: allergens,
            cookSource: "",
            parsedJson: nil,
            updatedTs: 0,
            deleted: false,
            rowVersion: 0,
            isCommunity: false
        )
    }
}
