package com.chalkboard.app.data.cookbook

// ponytail: naive substring match, not a canonical ingredient catalog.
// Swap for a canonical-item table if false matches show up.
fun pantryMatch(ingredients: List<String>, pantryNames: List<String>): Set<String> {
    val pantry = pantryNames.map { it.lowercase().trim() }.filter { it.isNotEmpty() }
    return ingredients.filter { ingredient ->
        val canonical = ingredient.lowercase().trim()
        canonical.isNotEmpty() && pantry.any { it.contains(canonical) || canonical.contains(it) }
    }.toSet()
}
