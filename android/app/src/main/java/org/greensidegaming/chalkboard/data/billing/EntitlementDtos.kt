package org.greensidegaming.chalkboard.data.billing

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class EntitlementDto(
    @SerialName("plan") val plan: String,
    @SerialName("status") val status: String,
    @SerialName("updated_ts") val updatedTs: Long = 0,
    @SerialName("expires_ts") val expiresTs: Long = 0,
    @SerialName("founder") val founder: Boolean = false,
)

@Serializable
data class VerifyPurchaseRequest(
    @SerialName("purchase_token") val purchaseToken: String,
)

@Serializable
data class FounderRequest(
    @SerialName("code") val code: String,
)

val EntitlementDto.isActive: Boolean
    get() = status == "active"
