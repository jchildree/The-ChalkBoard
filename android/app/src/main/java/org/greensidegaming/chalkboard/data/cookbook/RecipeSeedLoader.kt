package org.greensidegaming.chalkboard.data.cookbook

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class SeedRecipe(
    val id: String,
    val title: String,
    val description: String = "",
    val minutes: Int = 0,
    val ingredients: List<String> = emptyList(),
    val steps: List<String> = emptyList(),
    val allergens: List<String> = emptyList(),
    val cuisine: String = "",
    val protein: String = "",
    val cookSource: String = "",
    val isCommunity: Boolean = true,
    val imageUrl: String = "",
    val updatedTs: Long = 0,
    val deleted: Boolean = false,
    val rowVersion: Long = 0,
)

private val seedJson = Json { ignoreUnknownKeys = true }

class RecipeSeedLoader(
    private val context: Context,
    private val recipeDao: RecipeDao,
) {
    suspend fun seedIfNeeded(prefs: SharedPreferences) {
        if (prefs.getBoolean("recipes_seeded", false)) return
        val raw = context.assets.open("recipes_seed.json").bufferedReader().use { it.readText() }
        seedJson.decodeFromString<List<SeedRecipe>>(raw).forEach { seed ->
            recipeDao.upsert(
                RecipeEntity(
                    id = seed.id,
                    title = seed.title,
                    description = seed.description,
                    minutes = seed.minutes,
                    ingredients = seed.ingredients,
                    steps = seed.steps,
                    allergens = seed.allergens,
                    cuisine = seed.cuisine,
                    protein = seed.protein,
                    cookSource = seed.cookSource,
                    parsed = null,
                    isCommunity = seed.isCommunity,
                    imageUrl = seed.imageUrl,
                    updatedTs = seed.updatedTs,
                    deleted = seed.deleted,
                    rowVersion = seed.rowVersion,
                )
            )
        }
        prefs.edit().putBoolean("recipes_seeded", true).apply()
    }
}
