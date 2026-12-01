package org.greensidegaming.chalkboard.data.mealplan

import org.greensidegaming.chalkboard.data.cookbook.RecipeEntity
import org.greensidegaming.chalkboard.data.cookbook.allergen.avoidedInRecipe
import kotlin.random.Random

// Never returns a recipe containing an avoided allergen. Prefers recipes not in
// usedIds and falls back to repeats only when every safe recipe is already used.
fun pickSpin(
    recipes: List<RecipeEntity>,
    avoided: Set<String>,
    usedIds: Set<String>,
    random: Random,
): RecipeEntity? {
    val safe = recipes.filter { !it.deleted && avoidedInRecipe(it.allergens, avoided).isEmpty() }
    val pool = safe.filter { it.id !in usedIds }.ifEmpty { safe }
    return if (pool.isEmpty()) null else pool[random.nextInt(pool.size)]
}
