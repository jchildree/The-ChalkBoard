package org.greensidegaming.chalkboard.data.shopping

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AggregateRequest(
    @SerialName("recipe_ids") val recipeIds: List<String>,
    @SerialName("inline") val inline: List<InlineSource> = emptyList(),
    @SerialName("scale") val scale: Double = 1.0,
)

@Serializable
data class InlineSource(
    @SerialName("cook_source") val cookSource: String,
    @SerialName("scale") val scale: Double = 1.0,
)

@Serializable
data class LearnAisleRequest(
    @SerialName("name") val name: String,
    @SerialName("aisle") val aisle: String,
)

@Serializable
data class LineItemDto(
    @SerialName("name") val name: String,
    @SerialName("quantity") val quantity: Double,
    @SerialName("unit") val unit: String = "",
)

@Serializable
data class AisleDto(
    @SerialName("name") val name: String,
    @SerialName("items") val items: List<LineItemDto>,
)

@Serializable
data class AggregateResponse(
    @SerialName("aisles") val aisles: List<AisleDto>,
    @SerialName("ungrouped") val ungrouped: List<LineItemDto>,
)

@Serializable
data class AislesConf(
    @SerialName("conf") val conf: String,
)
