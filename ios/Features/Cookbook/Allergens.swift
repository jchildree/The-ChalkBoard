import Foundation

let canonicalAllergens = [
    "milk", "egg", "peanut", "tree nut", "soy", "wheat", "fish", "shellfish", "sesame",
]

func normalizeAllergen(_ raw: String) -> String {
    raw.trimmingCharacters(in: .whitespaces).lowercased()
}

func avoidedInRecipe(_ recipeAllergens: [String], avoided: Set<String>) -> [String] {
    recipeAllergens.filter { avoided.contains(normalizeAllergen($0)) }
}

func allAllergens(_ recipeAllergenLists: [[String]]) -> [String] {
    var seen = Set<String>()
    var ordered = [String]()
    for a in canonicalAllergens + recipeAllergenLists.flatMap({ $0 }).map(normalizeAllergen) {
        guard !a.isEmpty, a != "none", !seen.contains(a) else { continue }
        seen.insert(a)
        ordered.append(a)
    }
    return ordered.sorted()
}
