package org.greensidegaming.chalkboard.data.inbox.ocr

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class OcrRequest(
    @SerialName("image_base64") val imageBase64: String,
    @SerialName("media_type") val mediaType: String,
)

@Serializable
data class OcrLineItemDto(
    @SerialName("name") val name: String,
    @SerialName("quantity") val quantity: Int,
    @SerialName("unit") val unit: String,
    @SerialName("price_cents") val priceCents: Int,
)

@Serializable
data class OcrResponse(
    @SerialName("items") val items: List<OcrLineItemDto>,
)

data class OcrLineItem(
    val name: String,
    val quantity: Int,
    val unit: String,
    val priceCents: Int,
)

fun OcrLineItemDto.toDomain(): OcrLineItem =
    OcrLineItem(name = name, quantity = quantity.coerceAtLeast(1), unit = unit, priceCents = priceCents)
