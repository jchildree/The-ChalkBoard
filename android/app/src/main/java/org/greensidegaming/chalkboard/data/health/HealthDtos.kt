package org.greensidegaming.chalkboard.data.health

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class HealthStepsRequest(
    @SerialName("day") val day: String,
    @SerialName("steps") val steps: Int,
    @SerialName("active_kcal") val activeKcal: Int,
    @SerialName("active_min") val activeMin: Int,
    @SerialName("updated_at") val updatedAt: Long,
)

@Serializable
data class HealthStepsResponse(
    @SerialName("user_id") val userId: String,
    @SerialName("day") val day: String,
    @SerialName("steps") val steps: Int,
    @SerialName("active_kcal") val activeKcal: Int,
    @SerialName("active_min") val activeMin: Int,
)
