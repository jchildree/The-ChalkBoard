package com.chalkboard.app.data.cookbook.allergen

fun normalizeAllergen(raw: String): String = raw.trim().lowercase()

fun avoidedInRecipe(recipeAllergens: List<String>, avoided: Set<String>): List<String> =
    recipeAllergens.filter { normalizeAllergen(it) in avoided }

fun allAllergens(recipeAllergenLists: List<List<String>>): List<String> =
    recipeAllergenLists.flatten().map { normalizeAllergen(it) }.filter { it.isNotEmpty() }.distinct().sorted()
