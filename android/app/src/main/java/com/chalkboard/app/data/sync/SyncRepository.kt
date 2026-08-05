package com.chalkboard.app.data.sync

import com.chalkboard.app.data.remote.ChalkboardApi
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class SyncRepository(
    private val api: ChalkboardApi,
    private val itemDao: ItemDao,
    private val pendingDao: PendingMutationDao,
    private val syncStateDao: SyncStateDao,
    private val now: () -> Long = { System.currentTimeMillis() },
    private val onLocalMutation: () -> Unit = {},
) {
    val items: Flow<List<ItemEntity>> = itemDao.observeActive()

    suspend fun create(name: String, quantity: Int = 1): String {
        val ts = now()
        val id = UUID.randomUUID().toString()
        val entity = ItemEntity(
            id = id,
            name = name,
            nameTs = ts,
            checked = false,
            checkedTs = ts,
            quantity = quantity,
            quantityTs = ts,
            deleted = false,
            deletedTs = ts,
            rowVersion = 0,
        )
        itemDao.upsert(entity)
        markPending(id)
        return id
    }

    suspend fun rename(id: String, name: String) {
        val current = itemDao.findById(id) ?: return
        itemDao.upsert(current.copy(name = name, nameTs = now()))
        markPending(id)
    }

    suspend fun setChecked(id: String, checked: Boolean) {
        val current = itemDao.findById(id) ?: return
        itemDao.upsert(current.copy(checked = checked, checkedTs = now()))
        markPending(id)
    }

    suspend fun setQuantity(id: String, quantity: Int) {
        val current = itemDao.findById(id) ?: return
        itemDao.upsert(current.copy(quantity = quantity, quantityTs = now()))
        markPending(id)
    }

    suspend fun delete(id: String) {
        val current = itemDao.findById(id) ?: return
        itemDao.upsert(current.copy(deleted = true, deletedTs = now()))
        markPending(id)
    }

    private suspend fun markPending(id: String) {
        pendingDao.enqueue(PendingMutationEntity(id))
        onLocalMutation()
    }

    suspend fun sync(): Boolean {
        val pendingIds = pendingDao.pendingIds()
        val mutations = pendingIds.mapNotNull { id -> itemDao.findById(id)?.toDto() }
        val since = syncStateDao.cursor() ?: 0L

        val response = try {
            val resp = api.sync(SyncRequest(since = since, mutations = mutations))
            if (!resp.isSuccessful) return false
            resp.body() ?: return false
        } catch (e: Exception) {
            return false
        }

        for (dto in response.items) {
            val local = itemDao.findById(dto.id)
            val merged = ItemMerge.merge(local?.toState(), dto.toState())
            itemDao.upsert(merged.toEntity())
        }

        for (id in pendingIds) {
            val serverDto = response.items.firstOrNull { it.id == id } ?: continue
            val merged = itemDao.findById(id) ?: continue
            if (ItemMerge.serverHasCaughtUp(merged.toState(), serverDto.toState())) {
                pendingDao.clear(id)
            }
        }

        syncStateDao.save(SyncState(cursor = response.cursor))
        return true
    }
}

private fun ItemEntity.toState() = ItemState(
    id = id,
    name = name,
    nameTs = nameTs,
    checked = checked,
    checkedTs = checkedTs,
    quantity = quantity,
    quantityTs = quantityTs,
    deleted = deleted,
    deletedTs = deletedTs,
    rowVersion = rowVersion,
)

private fun ItemDto.toState() = ItemState(
    id = id,
    name = name,
    nameTs = nameTs,
    checked = checked,
    checkedTs = checkedTs,
    quantity = quantity,
    quantityTs = quantityTs,
    deleted = deleted,
    deletedTs = deletedTs,
    rowVersion = rowVersion,
)

private fun ItemState.toEntity() = ItemEntity(
    id = id,
    name = name,
    nameTs = nameTs,
    checked = checked,
    checkedTs = checkedTs,
    quantity = quantity,
    quantityTs = quantityTs,
    deleted = deleted,
    deletedTs = deletedTs,
    rowVersion = rowVersion,
)

// Push always sends row_version=0; the server owns version assignment.
private fun ItemEntity.toDto() = ItemDto(
    id = id,
    name = name,
    nameTs = nameTs,
    checked = checked,
    checkedTs = checkedTs,
    quantity = quantity,
    quantityTs = quantityTs,
    deleted = deleted,
    deletedTs = deletedTs,
    rowVersion = 0,
)
