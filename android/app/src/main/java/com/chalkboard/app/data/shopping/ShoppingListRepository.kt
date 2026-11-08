package com.chalkboard.app.data.shopping

import com.chalkboard.app.data.remote.ChalkboardApi
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class ShoppingListRepository(
    private val api: ChalkboardApi,
    private val dao: ShoppingListDao,
    private val onLocalMutation: () -> Unit = {},
) {
    fun observe(): Flow<List<ShoppingListItem>> = dao.observeLive()

    suspend fun add(name: String, quantity: String = "", aisle: String = "") {
        if (insert(name, quantity, aisle)) onLocalMutation()
    }

    // Skips names already on the list (case-insensitive) so re-adding a recipe
    // does not duplicate lines. Returns how many lines were added.
    suspend fun addAll(lines: List<LineItemDto>, aisleOf: (LineItemDto) -> String = { "" }): Int {
        val seen = dao.getLive().map { it.name.trim().lowercase() }.toMutableSet()
        var added = 0
        for (line in lines) {
            if (!seen.add(line.name.trim().lowercase())) continue
            if (insert(line.name, formatQuantity(line), aisleOf(line))) added++
        }
        if (added > 0) onLocalMutation()
        return added
    }

    suspend fun setChecked(id: String, checked: Boolean) {
        val item = dao.get(id) ?: return
        dao.upsert(item.copy(checked = checked, updatedTs = System.currentTimeMillis(), rowVersion = 0))
        onLocalMutation()
    }

    // Moves the item, then tells the server so future items with this name land in
    // the same aisle. Learning is best effort: the move itself works offline.
    suspend fun setAisle(id: String, aisle: String) {
        val item = dao.get(id) ?: return
        dao.upsert(item.copy(aisle = aisle.trim(), updatedTs = System.currentTimeMillis(), rowVersion = 0))
        onLocalMutation()
        runCatching { api.learnAisle(LearnAisleRequest(name = item.name, aisle = aisle.trim())) }
    }

    suspend fun setQuantity(id: String, quantity: String) {
        val item = dao.get(id) ?: return
        dao.upsert(item.copy(quantity = quantity.trim(), updatedTs = System.currentTimeMillis(), rowVersion = 0))
        onLocalMutation()
    }

    suspend fun remove(id: String) {
        val item = dao.get(id) ?: return
        dao.upsert(item.copy(deleted = true, updatedTs = System.currentTimeMillis(), rowVersion = 0))
        onLocalMutation()
    }

    suspend fun clearChecked() {
        val now = System.currentTimeMillis()
        dao.getLive().filter { it.checked }.forEach {
            dao.upsert(it.copy(deleted = true, updatedTs = now, rowVersion = 0))
        }
        onLocalMutation()
    }

    suspend fun sync(): Boolean {
        val cursor = dao.cursor() ?: 0L
        // The server sorts items that have no aisle; resend any that slipped through.
        val now = System.currentTimeMillis()
        dao.getLive().filter { it.aisle.isBlank() && it.rowVersion != 0L }.forEach {
            dao.upsert(it.copy(updatedTs = now, rowVersion = 0))
        }
        val pending = dao.getPending().map { it.toDto() }
        val response = api.syncShoppingList(ShoppingListSyncRequest(since = cursor, mutations = pending))
        val body = response.body()
        if (!response.isSuccessful || body == null) return false

        dao.upsertAll(body.items.map { it.toEntity() })
        dao.saveState(ShoppingListSyncState(cursor = body.cursor))
        return true
    }

    private suspend fun insert(name: String, quantity: String, aisle: String): Boolean {
        val clean = name.trim()
        if (clean.isEmpty()) return false
        dao.upsert(
            ShoppingListItem(
                id = UUID.randomUUID().toString(),
                name = clean,
                quantity = quantity.trim(),
                aisle = aisle.trim(),
                checked = false,
                updatedTs = System.currentTimeMillis(),
                deleted = false,
                rowVersion = 0,
            ),
        )
        return true
    }
}

internal fun formatQuantity(line: LineItemDto): String {
    val q = line.quantity
    if (q <= 0.0) return line.unit.trim()
    val qty = if (q == q.toLong().toDouble()) q.toLong().toString() else q.toString()
    val unit = line.unit.trim()
    return if (unit.isEmpty()) qty else "$qty $unit"
}

private fun ShoppingListItem.toDto() = ShoppingListItemDto(
    id = id, name = name, quantity = quantity, aisle = aisle, checked = checked,
    updatedTs = updatedTs, deleted = deleted, rowVersion = rowVersion,
)

private fun ShoppingListItemDto.toEntity() = ShoppingListItem(
    id = id, name = name, quantity = quantity, aisle = aisle, checked = checked,
    updatedTs = updatedTs, deleted = deleted, rowVersion = rowVersion,
)
