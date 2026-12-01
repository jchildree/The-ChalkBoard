package org.greensidegaming.chalkboard.data.cookbook.allergen

val CANONICAL_ALLERGENS = listOf(
    "milk", "egg", "peanut", "tree nut", "soy", "wheat", "fish", "shellfish", "sesame",
)

fun normalizeAllergen(raw: String): String = raw.trim().lowercase()

fun avoidedInRecipe(recipeAllergens: List<String>, avoided: Set<String>): List<String> =
    recipeAllergens.filter { normalizeAllergen(it) in avoided }

fun allAllergens(recipeAllergenLists: List<List<String>>): List<String> =
    (CANONICAL_ALLERGENS + recipeAllergenLists.flatten().map { normalizeAllergen(it) })
        .filter { it.isNotEmpty() && it != "none" }
        .distinct()
        .sorted()
