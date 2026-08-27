import Foundation

struct TonightDinner: Equatable {
    var title: String
    var minutes: Int
    var matchPercent: Int
    var allergens: [String]
}

func computeTonight(pin: DinnerPin?, recipes: [Recipe], pantry: [PantryItem]) -> TonightDinner? {
    guard let pin else { return nil }
    guard let recipe = recipes.first(where: { $0.id == pin.recipeId }) else { return nil }

    let ingredientList = recipe.ingredients
        .split(separator: ",")
        .map { $0.trimmingCharacters(in: .whitespaces) }
        .filter { !$0.isEmpty }

    let pantryNames = pantry.map { $0.name }
    let matched = pantryMatch(ingredientList, pantry: pantryNames)

    let matchPercent: Int
    if ingredientList.isEmpty {
        matchPercent = 0
    } else {
        matchPercent = Int((Double(matched.count) / Double(ingredientList.count)) * 100)
    }

    let recipeAllergens = recipe.allergens
        .split(separator: ",")
        .map { $0.trimmingCharacters(in: .whitespaces) }
        .filter { !$0.isEmpty }

    return TonightDinner(
        title: recipe.title,
        minutes: recipe.minutes,
        matchPercent: matchPercent,
        allergens: recipeAllergens
    )
}
