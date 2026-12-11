package org.greensidegaming.chalkboard.data.cookbook

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ParsedIngredientDto(
    @SerialName("name") val name: String,
    @SerialName("quantity") val quantity: Double = 0.0,
    @SerialName("unit") val unit: String = "",
)

@Serializable
data class ParsedCookwareDto(
    @SerialName("name") val name: String,
    @SerialName("quantity") val quantity: Double = 0.0,
)

@Serializable
data class ParsedTimerDto(
    @SerialName("name") val name: String,
    @SerialName("seconds") val seconds: Double = 0.0,
    @SerialName("raw") val raw: String = "",
)

/** One piece of a step in reading order; kind is text, ingredient, cookware or timer. */
@Serializable
data class ParsedStepPartDto(
    @SerialName("kind") val kind: String,
    @SerialName("text") val text: String = "",
    @SerialName("quantity") val quantity: Double = 0.0,
    @SerialName("unit") val unit: String = "",
)

@Serializable
data class ParsedRecipeDto(
    @SerialName("ingredients") val ingredients: List<ParsedIngredientDto> = emptyList(),
    @SerialName("cookware") val cookware: List<ParsedCookwareDto> = emptyList(),
    @SerialName("timers") val timers: List<ParsedTimerDto> = emptyList(),
    @SerialName("steps") val steps: List<String> = emptyList(),
    @SerialName("metadata") val metadata: Map<String, String> = emptyMap(),
    @SerialName("servings") val servings: Int = 0,
    @SerialName("step_parts") val stepParts: List<List<ParsedStepPartDto>> = emptyList(),
)

@Serializable
data class RecipeDto(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String,
    @SerialName("description") val description: String,
    @SerialName("minutes") val minutes: Int,
    @SerialName("cuisine") val cuisine: String,
    @SerialName("protein") val protein: String,
    @SerialName("ingredients") val ingredients: String,
    @SerialName("steps") val steps: String = "",
    @SerialName("allergens") val allergens: String,
    @SerialName("cook_source") val cookSource: String = "",
    @SerialName("parsed") val parsed: ParsedRecipeDto? = null,
    @SerialName("is_community") val isCommunity: Boolean = false,
    @SerialName("image_url") val imageUrl: String = "",
    @SerialName("updated_ts") val updatedTs: Long,
    @SerialName("deleted") val deleted: Boolean,
    @SerialName("row_version") val rowVersion: Long,
)

@Serializable
data class RecipeSyncRequest(
    @SerialName("since") val since: Long,
    @SerialName("mutations") val mutations: List<RecipeDto>,
)

@Serializable
data class RecipeSyncResponse(
    @SerialName("cursor") val cursor: Long,
    @SerialName("recipes") val recipes: List<RecipeDto>,
)

@Serializable
data class ImportedRecipeDto(
    @SerialName("cookSource") val cookSource: String,
    @SerialName("title") val title: String,
    @SerialName("ingredients") val ingredients: List<String> = emptyList(),
    @SerialName("steps") val steps: List<String> = emptyList(),
    @SerialName("description") val description: String = "",
    @SerialName("minutes") val minutes: Int = 0,
    @SerialName("cuisine") val cuisine: String = "",
    @SerialName("imageUrl") val imageUrl: String = "",
)

@Serializable
data class ImportRecipeResponse(
    @SerialName("recipe") val recipe: ImportedRecipeDto,
    @SerialName("duplicates") val duplicates: List<DedupCandidate> = emptyList(),
)

@Serializable
data class DedupCandidate(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String,
    @SerialName("titleSimilarity") val titleSimilarity: Double,
    @SerialName("ingredientOverlap") val ingredientOverlap: Double,
)

@Serializable
data class DedupResponse(
    @SerialName("candidates") val candidates: List<DedupCandidate>,
)

@Serializable
data class ImportUrlRequest(
    @SerialName("url") val url: String,
)

@Serializable
data class ContactRequest(
    @SerialName("message") val message: String,
)

@Serializable
data class DedupCheckRequest(
    @SerialName("title") val title: String,
    @SerialName("ingredients") val ingredients: List<String>,
)

@Serializable
data class CommunityListResponse(
    @SerialName("recipes") val recipes: List<CommunityRecipeDto>,
    @SerialName("next_cursor") val nextCursor: String = "",
)

@Serializable
data class PublishCommunityRequest(
    @SerialName("recipe_id") val recipeId: String,
)

@Serializable
data class FlagResponse(
    @SerialName("hidden_globally") val hiddenGlobally: Boolean,
)

@Serializable
data class CommunityRecipeDto(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String,
    @SerialName("description") val description: String = "",
    @SerialName("minutes") val minutes: Int = 0,
    @SerialName("cuisine") val cuisine: String = "",
    @SerialName("protein") val protein: String = "",
    @SerialName("ingredients") val ingredients: String = "",
    @SerialName("steps") val steps: String = "",
    @SerialName("allergens") val allergens: String = "",
    @SerialName("cook_source") val cookSource: String = "",
    @SerialName("is_community") val isCommunity: Boolean = false,
    @SerialName("image_url") val imageUrl: String = "",
)
