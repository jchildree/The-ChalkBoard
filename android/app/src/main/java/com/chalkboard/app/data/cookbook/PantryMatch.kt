package com.chalkboard.app.data.cookbook

import kotlin.math.ceil

// ponytail: naive substring match, not a canonical ingredient catalog.
// Swap for a canonical-item table if false matches show up.
fun pantryMatch(ingredients: List<String>, pantryNames: List<String>): Set<String> {
    val pantry = pantryNames.map { it.lowercase().trim() }.filter { it.isNotEmpty() }
    return ingredients.filter { ingredient ->
        val canonical = ingredient.lowercase().trim()
        canonical.isNotEmpty() && pantry.any { it.contains(canonical) || canonical.contains(it) }
    }.toSet()
}

// One flag per ingredient. Imported recipes keep theirs in `parsed`, leaving `ingredients` empty.
fun RecipeEntity.stockChecks(stock: List<Pair<String, Int>>, factor: Double = 1.0): List<Boolean> =
    parsed?.let { scaleParsed(it, factor).ingredients }
        ?.map { hasEnough(it.name, it.quantity, it.unit, stock) }
        ?: ingredients.map { hasEnough(it, 0.0, "", stock) }

// ponytail: pantry counts have no unit, so a measured ingredient (cups, g) only needs one on hand
// and only unitless counts ("3 eggs") compare numbers. Add pantry units to do better.
fun hasEnough(name: String, quantity: Double, unit: String, stock: List<Pair<String, Int>>): Boolean {
    val hits = stock.filter { pantryMatch(listOf(name), listOf(it.first)).isNotEmpty() }
    if (hits.isEmpty()) return false
    // Same-name rows add up; loose matches ("milk" and "coconut milk") must not.
    val exact = hits.filter { it.first.trim().equals(name.trim(), ignoreCase = true) }
    val onHand = if (exact.isNotEmpty()) exact.sumOf { it.second } else hits.maxOf { it.second }
    val need = if (unit.isBlank()) ceil(quantity).toInt() else 1
    return onHand >= need.coerceAtLeast(1)
}
