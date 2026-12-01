package org.greensidegaming.chalkboard.data.billing

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class EntitlementDto(
    @SerialName("plan") val plan: String,
    @SerialName("status") val status: String,
    @SerialName("updated_ts") val updatedTs: Long = 0,
)

@Serializable
data class VerifyPurchaseRequest(
    @SerialName("plan") val plan: String,
    @SerialName("purchase_token") val purchaseToken: String,
)

val EntitlementDto.isActive: Boolean
    get() = status == "active"
