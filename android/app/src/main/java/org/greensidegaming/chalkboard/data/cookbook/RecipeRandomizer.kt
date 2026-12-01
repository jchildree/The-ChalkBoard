package org.greensidegaming.chalkboard.data.cookbook

import kotlin.random.Random

/**
 * Pure, decoupled "what's for dinner" slot machine.
 *
 * This file intentionally depends on NOTHING from Room, DTOs, SyncRepository,
 * or Compose. It defines its own input type (SpinRecipe) so it stays fully
 * decoupled from the recipe model that other layers own.
 *
 * The slot machine has three reels: Cuisine, Protein, Cooktime. Each reel is
 * spun in turn against the CURRENT set of surviving recipes, and every reel
 * value is drawn only from values that actually exist among those survivors.
 * Because a reel value is always chosen from the current survivor set, that
 * set can never become empty, so a spin always resolves to a real recipe
 * (it only returns null when there are no recipes to begin with).
 */

/** Decoupled input row. Not tied to any Room entity or DTO. */
data class SpinRecipe(
    val id: String,
    val cuisine: String,
    val protein: String,
    val minutes: Int,
)

/** Cooktime buckets: QUICK < 20, MEDIUM 20..40, LONG > 40. */
enum class Cooktime { QUICK, MEDIUM, LONG }

/** Bucket a minutes value into a Cooktime reel value. */
fun cooktimeOf(minutes: Int): Cooktime = when {
    minutes < 20 -> Cooktime.QUICK
    minutes <= 40 -> Cooktime.MEDIUM
    else -> Cooktime.LONG
}

/** The locked reels plus the resolved recipe id. */
data class SpinResult(
    val cuisine: String,
    val protein: String,
    val cooktime: Cooktime,
    val recipeId: String,
)

/**
 * Distinct present cuisines among the given recipes, preferring non-blank
 * values. If every recipe has a blank cuisine, the blank value is returned
 * so the pool is never empty for a non-empty recipe list.
 */
fun presentCuisines(recipes: List<SpinRecipe>): List<String> =
    presentReelValues(recipes.map { it.cuisine })

/** Distinct present proteins among the given recipes (non-blank preferred). */
fun presentProteins(recipes: List<SpinRecipe>): List<String> =
    presentReelValues(recipes.map { it.protein })

/** Distinct present cooktime buckets among the given recipes. */
fun presentCooktimes(recipes: List<SpinRecipe>): List<Cooktime> =
    recipes.map { cooktimeOf(it.minutes) }.distinct()

/**
 * Spin all three reels and resolve a matching recipe.
 *
 * Algorithm:
 *   1. Pick a random present cuisine from the full pool; keep only recipes
 *      with that cuisine.
 *   2. Pick a random present protein from those survivors; keep only recipes
 *      with that protein.
 *   3. Pick a random present cooktime bucket from those survivors; keep only
 *      recipes in that bucket.
 *   4. The result is a random recipe among the final survivors.
 *
 * Every reel value is chosen from the survivors that remain at that step, so
 * each filter keeps at least one recipe and the survivor set is never empty.
 * The spin therefore always resolves. Given a seeded rng the result is fully
 * deterministic. Returns null only when [recipes] is empty.
 */
fun spin(recipes: List<SpinRecipe>, rng: Random): SpinResult? {
    if (recipes.isEmpty()) return null

    val cuisine = presentCuisines(recipes).random(rng)
    val byCuisine = recipes.filter { it.cuisine == cuisine }

    val protein = presentProteins(byCuisine).random(rng)
    val byProtein = byCuisine.filter { it.protein == protein }

    val cooktime = presentCooktimes(byProtein).random(rng)
    val byCooktime = byProtein.filter { cooktimeOf(it.minutes) == cooktime }

    val recipe = byCooktime.random(rng)

    return SpinResult(
        cuisine = cuisine,
        protein = protein,
        cooktime = cooktime,
        recipeId = recipe.id,
    )
}

/**
 * Distinct reel values, preferring non-blank entries. Falls back to the raw
 * distinct list (which may include "") only when nothing non-blank exists, so
 * the returned list is never empty for a non-empty input.
 */
private fun presentReelValues(values: List<String>): List<String> {
    val nonBlank = values.filter { it.isNotBlank() }.distinct()
    return if (nonBlank.isNotEmpty()) nonBlank else values.distinct()
}
