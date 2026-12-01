package org.greensidegaming.chalkboard.data.inbox

import org.greensidegaming.chalkboard.data.remote.ChalkboardApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PantryItemDto(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("category") val category: String,
    @SerialName("quantity") val quantity: Int,
    @SerialName("updated_ts") val updatedTs: Long,
    @SerialName("deleted") val deleted: Boolean,
    @SerialName("row_version") val rowVersion: Long,
)

@Serializable
data class PantrySyncRequest(
    @SerialName("since") val since: Long,
    @SerialName("mutations") val mutations: List<PantryItemDto>,
)

@Serializable
data class PantrySyncResponse(
    @SerialName("cursor") val cursor: Long,
    @SerialName("items") val items: List<PantryItemDto>,
)

fun PantryItemEntity.toDto() = PantryItemDto(id, name, category, quantity, updatedAt, deleted, rowVersion)

fun PantryItemDto.toEntity() = PantryItemEntity(id, name, category, quantity, updatedTs, deleted, rowVersion)

/** Row to store for an incoming server item, or null to keep a newer local edit not yet uploaded. */
fun mergeIncomingPantry(local: PantryItemEntity?, incoming: PantryItemDto): PantryItemEntity? =
    if (local != null && local.rowVersion == 0L && local.updatedAt > incoming.updatedTs) null else incoming.toEntity()

// The server's per-request mutation limit; the rest goes on the next sync.
private const val MAX_PUSH = 500

class PantryRepository(private val api: ChalkboardApi, private val dao: PantryDao) {
    suspend fun sync(): Boolean {
        val pending = dao.getPending().take(MAX_PUSH).map { it.toDto() }
        val response = api.syncPantry(PantrySyncRequest(since = dao.cursor() ?: 0L, mutations = pending))
        val body = response.body()
        if (!response.isSuccessful || body == null) return false

        body.items.forEach { dto -> mergeIncomingPantry(dao.get(dto.id), dto)?.let { dao.save(it) } }
        dao.saveState(PantrySyncState(cursor = body.cursor))
        return true
    }

    // On logout: one household's pantry must not show up in, or upload into, another.
    suspend fun clearLocal() {
        dao.clearItems()
        dao.clearState()
    }
}
