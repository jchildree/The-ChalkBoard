import Foundation

// Water and ice are always stocked. Keep in step with Android's PantryMatch.kt.
private let alwaysStocked = #"^([\d\s./-]+((cups?|tbsp|tsp|ml|l|liters?|litres?|oz|quarts?|pints?|g)\s+(of\s+)?)?)?((cold|cool|warm|hot|boiling|lukewarm|tap|filtered|iced?)\s+)*(water|ice|ice cubes)(\s*[,(].*)?$"#

// ponytail: naive substring match, not a canonical ingredient catalog.
// Swap for a canonical-item table if false matches show up.
func pantryMatch(_ ingredients: [String], pantry: [String]) -> Set<String> {
    let normalizedPantry = pantry
        .map { $0.lowercased().trimmingCharacters(in: .whitespaces) }
        .filter { !$0.isEmpty }
    return Set(ingredients.filter { ingredient in
        let canonical = ingredient.lowercased().trimmingCharacters(in: .whitespaces)
        if canonical.range(of: alwaysStocked, options: .regularExpression) != nil { return true }
        return !canonical.isEmpty
            && normalizedPantry.contains { $0.contains(canonical) || canonical.contains($0) }
    })
}
