package org.greensidegaming.chalkboard.data.chalky

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ChalkyMessageDto(
    @SerialName("role") val role: String,
    @SerialName("text") val text: String,
)

@Serializable
data class ChalkyChatRequest(
    @SerialName("context") val context: String,
    @SerialName("messages") val messages: List<ChalkyMessageDto>,
)

@Serializable
data class ChalkyChatResponse(
    @SerialName("reply") val reply: String,
)
