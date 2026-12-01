package org.greensidegaming.chalkboard.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GoogleStatusResponse(
    @SerialName("connected") val connected: Boolean,
)

@Serializable
data class GoogleConnectUrlResponse(
    @SerialName("url") val url: String,
)
