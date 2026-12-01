package org.greensidegaming.chalkboard.data.sync

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ItemDto(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("name_ts") val nameTs: Long,
    @SerialName("checked") val checked: Boolean,
    @SerialName("checked_ts") val checkedTs: Long,
    @SerialName("quantity") val quantity: Int,
    @SerialName("quantity_ts") val quantityTs: Long,
    @SerialName("deleted") val deleted: Boolean,
    @SerialName("deleted_ts") val deletedTs: Long,
    @SerialName("row_version") val rowVersion: Long,
)

@Serializable
data class SyncRequest(
    @SerialName("since") val since: Long,
    @SerialName("mutations") val mutations: List<ItemDto>,
)

@Serializable
data class SyncResponse(
    @SerialName("cursor") val cursor: Long,
    @SerialName("items") val items: List<ItemDto>,
)
