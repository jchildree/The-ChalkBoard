import Foundation

// ponytail: naive substring match, not a canonical ingredient catalog.
// Swap for a canonical-item table if false matches show up.
func pantryMatch(_ ingredients: [String], pantry: [String]) -> Set<String> {
    let normalizedPantry = pantry
        .map { $0.lowercased().trimmingCharacters(in: .whitespaces) }
        .filter { !$0.isEmpty }
    return Set(ingredients.filter { ingredient in
        let canonical = ingredient.lowercased().trimmingCharacters(in: .whitespaces)
        return !canonical.isEmpty
            && normalizedPantry.contains { $0.contains(canonical) || canonical.contains($0) }
    })
}
