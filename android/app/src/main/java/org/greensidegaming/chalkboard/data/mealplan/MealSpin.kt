package org.greensidegaming.chalkboard.data.mealplan

import org.greensidegaming.chalkboard.data.cookbook.RecipeEntity
import org.greensidegaming.chalkboard.data.cookbook.allergen.avoidedInRecipe
import kotlin.random.Random

// Library recipes carry their category in `cuisine`. These are not a dinner on their own.
private val NOT_DINNER = setOf(
    "desserts", "dessert", "cookies & bars", "breads", "bread",
    "beverages", "beverage", "drinks", "sauces & dressings", "sides",
)

fun isDinnerDish(category: String): Boolean = category.trim().lowercase() !in NOT_DINNER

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
