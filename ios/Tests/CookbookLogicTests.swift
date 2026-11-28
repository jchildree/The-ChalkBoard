import XCTest
@testable import Chalkboard

final class CookbookLogicTests: XCTestCase {

    func testScaleParsedDoublesQuantities() {
        let parsed = ParsedRecipeDto(
            ingredients: [ParsedIngredientDto(name: "flour", quantity: 2, unit: "cup")],
            cookware: [ParsedCookwareDto(name: "pan", quantity: 1)],
            servings: 2
        )
        let scaled = scaleParsed(parsed, factor: 2)
        XCTAssertEqual(scaled.ingredients[0].quantity, 4)
        XCTAssertEqual(scaled.cookware[0].quantity, 2)
    }

    func testScaleParsedNonPositiveReturnsInput() {
        let parsed = ParsedRecipeDto(ingredients: [ParsedIngredientDto(name: "x", quantity: 3)])
        XCTAssertEqual(scaleParsed(parsed, factor: 0), parsed)
        XCTAssertEqual(scaleParsed(parsed, factor: -1), parsed)
    }

    func testPantryMatchComparesWholeNames() {
        let matched = pantryMatch(
            ["2 cloves garlic", "oil", "peanut butter"], pantry: ["Garlic", "Olive oil", "Butter"])
        XCTAssertEqual(matched, ["2 cloves garlic", "oil"])
    }

    func testPantryMatchIgnoresEmpty() {
        XCTAssertTrue(pantryMatch(["", "salt"], pantry: ["", "salt"]).contains("salt"))
        XCTAssertFalse(pantryMatch(["salt"], pantry: [""]).contains("salt"))
    }

    func testAvoidedInRecipe() {
        let avoided: Set<String> = ["milk", "soy"]
        XCTAssertEqual(avoidedInRecipe(["Milk", "wheat"], avoided: avoided), ["Milk"])
    }

    func testAllAllergensDistinctSortedNoNone() {
        let result = allAllergens([["milk", "none"], ["ZZZ"]])
        XCTAssertFalse(result.contains("none"))
        XCTAssertEqual(result, result.sorted())
        XCTAssertEqual(Set(result).count, result.count)
        XCTAssertTrue(result.contains("zzz"))
    }
}
