package org.greensidegaming.chalkboard.data.cookbook.allergen

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AllergensDto(
    @SerialName("allergens") val allergens: String,
    @SerialName("updated_ts") val updatedTs: Long,
)
