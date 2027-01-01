package org.greensidegaming.chalkboard.data.cookbook

// Blank query or category matches everything.
fun matchesSearch(recipe: RecipeEntity, query: String, category: String): Boolean {
    if (category.isNotEmpty() && recipe.cuisine != category) return false
    val q = query.trim()
    return recipe.title.contains(q, ignoreCase = true) ||
        recipe.ingredients.any { it.contains(q, ignoreCase = true) } ||
        recipe.parsed?.ingredients.orEmpty().any { it.name.contains(q, ignoreCase = true) }
}
