package com.chalkboard.app.data.cookbook

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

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
