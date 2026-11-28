import Foundation

// Water and ice are always stocked. Keep in step with Android's PantryMatch.kt.
private let alwaysStocked = #"^([\d\s./-]+((cups?|tbsp|tsp|ml|l|liters?|litres?|oz|quarts?|pints?|g)\s+(of\s+)?)?)?((cold|cool|warm|hot|boiling|lukewarm|tap|filtered|iced?)\s+)*(water|ice|ice cubes)(\s*[,(].*)?$"#

// Word lists below must stay in step with Android's PantryMatch.kt.
private let measures: Set<String> = [
    "a", "an", "of", "cup", "c", "tbsp", "tablespoon", "tsp", "teaspoon", "g", "gram", "kg", "ml", "l",
    "liter", "litre", "oz", "ounce", "lb", "pound", "quart", "qt", "pint", "can", "jar", "package", "pkg",
    "bag", "box", "bottle", "stick", "clove", "pinch", "dash", "slice", "bunch", "head", "x",
]

private let descriptors: Set<String> = [
    "fresh", "large", "medium", "small", "chopped", "diced", "minced", "sliced", "shredded", "grated",
    "crushed", "melted", "softened", "cooked", "uncooked", "canned", "frozen", "dried", "salted",
    "unsalted", "whole", "organic", "boneless", "skinless", "extra", "virgin", "all-purpose", "granulated",
]

private let sameItem = [
    "kosher salt": "salt",
    "sea salt": "salt",
    "table salt": "salt",
    "white sugar": "sugar",
    "yellow onion": "onion",
    "white onion": "onion",
    "cheddar": "cheddar cheese",
    "chicken stock": "chicken broth",
    "ground black pepper": "black pepper",
    "ground cinnamon": "cinnamon",
    "garlic clove": "garlic",
    "mayo": "mayonnaise",
]

private let generic: [String: Set<String>] = [
    "oil": ["olive oil", "vegetable oil", "canola oil"],
    "cheese": ["cheddar cheese"],
    "pepper": ["black pepper"],
]

private func singular(_ word: String) -> String {
    if word.hasSuffix("ies") { return word.dropLast(3) + "y" }
    if word.hasSuffix("oes") { return String(word.dropLast(2)) }
    if word.hasSuffix("s") && !word.hasSuffix("ss") { return String(word.dropLast()) }
    return word
}

private func canonical(_ raw: String) -> String {
    var text = raw.lowercased()
        .replacingOccurrences(of: #"\([^)]*\)"#, with: " ", options: .regularExpression)
    text = String(text.prefix { $0 != "," })
        .replacingOccurrences(of: "all purpose", with: "all-purpose")
        .replacingOccurrences(of: "to taste", with: " ")
    let words = text.split(whereSeparator: \.isWhitespace)
        .map { singular($0.trimmingCharacters(in: CharacterSet(charactersIn: "."))) }
        .filter { word in
            word.contains { ("a"..."z").contains($0) }
                && word.range(of: #"^[\d./-]+(g|kg|ml|l|oz|lb)$"#, options: .regularExpression) == nil
        }
    var rest = words[...]
    while rest.count > 1, let first = rest.first, measures.contains(first) || descriptors.contains(first) {
        rest = rest.dropFirst()
    }
    let name = rest.filter { !descriptors.contains($0) }.joined(separator: " ")
    return sameItem[name] ?? name
}

// ponytail: word lists, not an ingredient catalog. Unknown wording shows as missing.
private func sameIngredient(_ ingredient: String, _ pantryName: String) -> Bool {
    let have = canonical(pantryName)
    return !have.isEmpty && ingredient.lowercased().components(separatedBy: " or ").contains {
        let want = canonical($0)
        return want == have || generic[want]?.contains(have) == true
    }
}

func pantryMatch(_ ingredients: [String], pantry: [String]) -> Set<String> {
    Set(ingredients.filter { ingredient in
        let name = ingredient.lowercased().trimmingCharacters(in: .whitespaces)
        if name.range(of: alwaysStocked, options: .regularExpression) != nil { return true }
        return pantry.contains { sameIngredient(ingredient, $0) }
    })
}
