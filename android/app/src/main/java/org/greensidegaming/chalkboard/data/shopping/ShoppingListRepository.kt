package org.greensidegaming.chalkboard.data.shopping

import org.greensidegaming.chalkboard.data.sync.pushInBatches
import org.greensidegaming.chalkboard.data.cookbook.parseAmount
import org.greensidegaming.chalkboard.data.cookbook.formatAmount
import org.greensidegaming.chalkboard.data.remote.ChalkboardApi
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class ShoppingListRepository(
    private val api: ChalkboardApi,
    private val dao: ShoppingListDao,
    private val onLocalMutation: () -> Unit = {},
) {
    fun observe(): Flow<List<ShoppingListItem>> = dao.observeLive()

    // A name already on the list updates that line instead of adding another. Amounts with the same
    // unit are summed; otherwise they are joined ("1 gallon + 2 cartons") so nothing typed is lost.
    // A line already ticked off comes back as still needed.
    suspend fun add(name: String, quantity: String = "", aisle: String = "") {
        val existing = dao.getLive().firstOrNull { isSameItemName(it.name, name) }
        if (existing == null) {
            if (insert(name, quantity, aisle) != null) onLocalMutation()
            return
        }
        val incoming = quantity.trim()
        val merged = mergeQuantity(existing.quantity, incoming) ?: when {
            incoming.isEmpty() -> existing.quantity
            existing.quantity.isBlank() -> incoming
            else -> "${existing.quantity} + $incoming"
        }
        dao.upsert(existing.copy(quantity = merged, checked = false, updatedTs = System.currentTimeMillis(), rowVersion = 0))
        onLocalMutation()
    }

    // Adds one line, merging into an existing line of the same name. Returns that line's id.
    suspend fun addOrMerge(name: String, quantity: String, aisle: String = ""): String? {
        val existing = dao.getLive().firstOrNull { it.name.trim().equals(name.trim(), ignoreCase = true) }
        if (existing == null) {
            return insert(name, quantity, aisle)?.also { onLocalMutation() }
        }
        val merged = mergeQuantity(existing.quantity, quantity)
        if (merged != null) {
            dao.upsert(existing.copy(quantity = merged, updatedTs = System.currentTimeMillis(), rowVersion = 0))
            onLocalMutation()
        }
        return existing.id
    }

    // An ingredient already on the list is merged, not repeated: quantities with the same
    // unit are summed, anything else keeps the existing line. Returns how many lines were
    // added or updated.
    suspend fun addAll(lines: List<LineItemDto>, aisleOf: (LineItemDto) -> String = { "" }): Int {
        val byName = dao.getLive().associateBy { it.name.trim().lowercase() }.toMutableMap()
        var changed = 0
        for (line in lines) {
            val key = line.name.trim().lowercase()
            val existing = byName[key]
            if (existing == null) {
                if (insert(line.name, formatQuantity(line), aisleOf(line)) != null) {
                    changed++
                    byName[key] = dao.getLive().first { it.name.trim().lowercase() == key }
                }
                continue
            }
            val merged = mergeQuantity(existing.quantity, formatQuantity(line)) ?: continue
            val updated = existing.copy(quantity = merged, updatedTs = System.currentTimeMillis(), rowVersion = 0)
            dao.upsert(updated)
            byName[key] = updated
            changed++
        }
        if (changed > 0) onLocalMutation()
        return changed
    }

    // Applies a signed change to a line's amount (e.g. a project supply went from 6 to 4: -2).
    // Skips lines that are gone, have no plain amount, or would drop below 1.
    suspend fun adjustQuantity(id: String, delta: Int) {
        val item = dao.get(id)?.takeIf { !it.deleted } ?: return
        val merged = mergeQuantity(item.quantity, delta.toString()) ?: return
        if ((merged.substringBefore(' ').toDoubleOrNull() ?: 0.0) < 1.0) return
        dao.upsert(item.copy(quantity = merged, updatedTs = System.currentTimeMillis(), rowVersion = 0))
        onLocalMutation()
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

    suspend fun live(): List<ShoppingListItem> = dao.getLive()

    // Deletes the whole list (soft delete, so the removal syncs).
    suspend fun removeAll() {
        val now = System.currentTimeMillis()
        dao.getLive().forEach { dao.upsert(it.copy(deleted = true, updatedTs = now, rowVersion = 0)) }
        onLocalMutation()
    }

    suspend fun clearChecked() {
        val now = System.currentTimeMillis()
        dao.getLive().filter { it.checked }.forEach {
            dao.upsert(it.copy(deleted = true, updatedTs = now, rowVersion = 0))
        }
        onLocalMutation()
    }

    // On logout: an unsynced row must never upload into the next household.
    suspend fun clearLocal() {
        dao.clearItems()
        dao.clearState()
    }

    suspend fun sync(): Boolean {
        val cursor = dao.cursor() ?: 0L
        // The server sorts items that have no aisle; resend any that slipped through.
        val now = System.currentTimeMillis()
        dao.getLive().filter { it.aisle.isBlank() && it.rowVersion != 0L }.forEach {
            dao.upsert(it.copy(updatedTs = now, rowVersion = 0))
        }
        val pending = dao.getPending().map { it.toDto() }
        val response = pushInBatches(pending) { api.syncShoppingList(ShoppingListSyncRequest(since = cursor, mutations = it)) }
        val body = response.body()
        if (!response.isSuccessful || body == null) return false

        dao.upsertAll(body.items.map { it.toEntity() })
        dao.saveState(ShoppingListSyncState(cursor = body.cursor))
        return true
    }

    private suspend fun insert(name: String, quantity: String, aisle: String): String? {
        val clean = name.trim()
        if (clean.isEmpty()) return null
        val id = UUID.randomUUID().toString()
        dao.upsert(
            ShoppingListItem(
                id = id,
                name = clean,
                quantity = quantity.trim(),
                aisle = aisle.trim(),
                checked = false,
                updatedTs = System.currentTimeMillis(),
                deleted = false,
                rowVersion = 0,
            ),
        )
        return id
    }
}

internal fun isSameItemName(a: String, b: String): Boolean =
    a.trim().isNotEmpty() && a.trim().equals(b.trim(), ignoreCase = true)

/**
 * Sums two list quantities such as "2 tbsp" and "1 tbsp" -> "3 tbsp". Returns null when they cannot
 * be added: either is blank or not a number, or the units differ ("clove" and "cloves" count as one).
 */
internal fun mergeQuantity(existing: String, incoming: String): String? {
    val a = parseQuantity(existing) ?: return null
    val b = parseQuantity(incoming) ?: return null
    if (a.unit.lowercase().removeSuffix("s") != b.unit.lowercase().removeSuffix("s")) return null
    val unit = if (b.unit.length > a.unit.length) b.unit else a.unit
    val total = a.amount + b.amount
    val amount = formatAmount(total)
    return if (unit.isEmpty()) amount else "$amount $unit"
}

private class Qty(val amount: Double, val unit: String)

private fun parseQuantity(text: String): Qty? {
    val (amount, unit) = parseAmount(text) ?: return null
    return Qty(amount, unit)
}

internal fun formatQuantity(line: LineItemDto): String {
    val q = line.quantity
    if (q <= 0.0) return line.unit.trim()
    val qty = formatAmount(q)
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
