package org.greensidegaming.chalkboard.data.inbox

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RequestDto(
    @SerialName("id") val id: String,
    @SerialName("text") val text: String,
    @SerialName("requested_by") val requestedBy: String,
    @SerialName("status") val status: String,
    @SerialName("updated_ts") val updatedTs: Long,
    @SerialName("deleted") val deleted: Boolean,
    @SerialName("row_version") val rowVersion: Long,
)

@Serializable
data class RequestSyncRequest(
    @SerialName("since") val since: Long,
    @SerialName("mutations") val mutations: List<RequestDto>,
)

@Serializable
data class RequestSyncResponse(
    @SerialName("cursor") val cursor: Long,
    @SerialName("requests") val requests: List<RequestDto>,
)
