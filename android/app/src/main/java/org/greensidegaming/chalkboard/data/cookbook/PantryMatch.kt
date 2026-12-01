package org.greensidegaming.chalkboard.data.cookbook

import kotlin.math.ceil

// Water and ice come from the house, never the shopping list. Whole-name match on purpose, so
// "coconut water" and "water chestnuts" still need stock. An optional leading measure covers
// unparsed lines like "2 cups warm water".
private val alwaysStocked = Regex(
    """([\d\s./-]+((cups?|tbsp|tsp|ml|l|liters?|litres?|oz|quarts?|pints?|g)\s+(of\s+)?)?)?""" +
        """((cold|cool|warm|hot|boiling|lukewarm|tap|filtered|iced?)\s+)*(water|ice|ice cubes)(\s*[,(].*)?""",
    RegexOption.IGNORE_CASE,
)

private fun isAlwaysStocked(name: String) = alwaysStocked.matches(name.trim())

// Measures dropped from the front of a line ("2 cups flour"), but never the last word ("cloves").
private val measures = setOf(
    "a", "an", "of", "cup", "c", "tbsp", "tablespoon", "tsp", "teaspoon", "g", "gram", "kg", "ml", "l",
    "liter", "litre", "oz", "ounce", "lb", "pound", "quart", "qt", "pint", "can", "jar", "package", "pkg",
    "bag", "box", "bottle", "stick", "clove", "pinch", "dash", "slice", "bunch", "head", "x",
)

// Words that do not change which item it is.
private val descriptors = setOf(
    "fresh", "large", "medium", "small", "chopped", "diced", "minced", "sliced", "shredded", "grated",
    "crushed", "melted", "softened", "cooked", "uncooked", "canned", "frozen", "dried", "salted",
    "unsalted", "whole", "organic", "boneless", "skinless", "extra", "virgin", "all-purpose", "granulated",
)

// Different names for the same item, written in normalized (singular) form.
private val sameItem = mapOf(
    "kosher salt" to "salt",
    "sea salt" to "salt",
    "table salt" to "salt",
    "white sugar" to "sugar",
    "yellow onion" to "onion",
    "white onion" to "onion",
    "cheddar" to "cheddar cheese",
    "chicken stock" to "chicken broth",
    "ground black pepper" to "black pepper",
    "ground cinnamon" to "cinnamon",
    "garlic clove" to "garlic",
    "mayo" to "mayonnaise",
)

// A recipe asking for the left side accepts any of the right. Never the other way round.
private val generic = mapOf(
    "oil" to setOf("olive oil", "vegetable oil", "canola oil"),
    "cheese" to setOf("cheddar cheese"),
    "pepper" to setOf("black pepper"),
)

private fun singular(word: String) = when {
    word.endsWith("ies") -> word.dropLast(3) + "y"
    word.endsWith("oes") -> word.dropLast(2)
    word.endsWith("s") && !word.endsWith("ss") -> word.dropLast(1)
    else -> word
}

// Compiled once: matching runs for every ingredient against every pantry item.
private val parenthetical = Regex("""\([^)]*\)""")
private val whitespace = Regex("""\s+""")
private val gluedAmount = Regex("""[\d./-]+(g|kg|ml|l|oz|lb)""")

private fun canonical(raw: String): String {
    val words = raw.lowercase()
        .replace(parenthetical, " ")
        .substringBefore(",")
        .replace("all purpose", "all-purpose")
        .replace("to taste", " ")
        .split(whitespace)
        .map { singular(it.trim('.')) }
        .filter { it.isNotEmpty() }
        // Quantities have no ASCII letters, apart from forms like "500g".
        .filterNot { word -> word.none { it in 'a'..'z' } || word.matches(gluedAmount) }
    var start = 0
    while (start < words.lastIndex && (words[start] in measures || words[start] in descriptors)) start++
    val name = words.drop(start).filterNot { it in descriptors }.joinToString(" ")
    return sameItem[name] ?: name
}

// ponytail: word lists, not an ingredient catalog. Unknown wording (brand names on receipts) shows
// as missing; add to the lists above, or move to canonical item ids if they keep growing.
private fun sameIngredient(ingredient: String, pantryName: String): Boolean {
    val have = canonical(pantryName)
    return have.isNotEmpty() && ingredient.lowercase().split(" or ").any {
        val want = canonical(it)
        want == have || generic[want]?.contains(have) == true
    }
}

fun pantryMatch(ingredients: List<String>, pantryNames: List<String>): Set<String> =
    ingredients.filter { ingredient ->
        isAlwaysStocked(ingredient) || pantryNames.any { sameIngredient(ingredient, it) }
    }.toSet()

// One flag per ingredient. Imported recipes keep theirs in `parsed`, leaving `ingredients` empty.
fun RecipeEntity.stockChecks(stock: List<Pair<String, Int>>, factor: Double = 1.0): List<Boolean> =
    parsed?.let { scaleParsed(it, factor).ingredients }
        ?.map { hasEnough(it.name, it.quantity, it.unit, stock) }
        ?: ingredients.map { hasEnough(it, 0.0, "", stock) }

// ponytail: pantry counts have no unit, so a measured ingredient (cups, g) only needs one on hand
// and only unitless counts ("3 eggs") compare numbers. Add pantry units to do better.
fun hasEnough(name: String, quantity: Double, unit: String, stock: List<Pair<String, Int>>): Boolean {
    if (isAlwaysStocked(name)) return true
    val hits = stock.filter { sameIngredient(name, it.first) }
    val need = if (unit.isBlank()) ceil(quantity).toInt() else 1
    return hits.isNotEmpty() && hits.sumOf { it.second } >= need.coerceAtLeast(1)
}
