package org.greensidegaming.chalkboard.data.pricing

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PriceObservationDto(
    @SerialName("item") val item: String,
    @SerialName("store") val store: String,
    @SerialName("price_cents") val priceCents: Long,
    @SerialName("observed_ts") val observedTs: Long,
)

@Serializable
data class RecordPricesRequest(
    @SerialName("observations") val observations: List<PriceObservationDto>,
)

@Serializable
data class TypicalPriceDto(
    @SerialName("item") val item: String,
    @SerialName("store") val store: String,
    @SerialName("price_cents") val priceCents: Long,
)

@Serializable
data class TypicalPricesResponse(
    @SerialName("prices") val prices: List<TypicalPriceDto> = emptyList(),
)
