package org.greensidegaming.chalkboard.data.shopping

import org.greensidegaming.chalkboard.data.inbox.PantryItemEntity
import kotlin.math.ceil

private val LEADING_NUMBER = Regex("""^\s*(\d+(?:\.\d+)?)""")

/** Pantry counts are whole numbers: "2" -> 2, "1.5 lb" -> 2, blank or "a bunch" -> 1. */
internal fun pantryQuantity(listQuantity: String): Int {
    val n = LEADING_NUMBER.find(listQuantity)?.groupValues?.get(1)?.toDoubleOrNull() ?: return 1
    return ceil(n).toInt().coerceAtLeast(1)
}

/**
 * Folds a finished shopping list into the pantry. Items already in the pantry (same name, any case)
 * get the quantity added and keep their category; new ones use the list aisle as the category.
 * Returns only the rows to upsert.
 */
fun listToPantry(
    existing: List<PantryItemEntity>,
    items: List<ShoppingListItem>,
    now: Long,
    newId: () -> String,
): List<PantryItemEntity> {
    val byName = existing.associateBy { it.name.trim().lowercase() }.toMutableMap()
    val touched = LinkedHashMap<String, PantryItemEntity>()
    for (item in items) {
        val key = item.name.trim().lowercase()
        if (key.isEmpty()) continue
        val qty = pantryQuantity(item.quantity)
        val updated = byName[key]?.let { it.copy(quantity = it.quantity + qty, updatedAt = now) }
            ?: PantryItemEntity(
                id = newId(),
                name = item.name.trim(),
                category = item.aisle.trim().ifEmpty { "Uncategorized" },
                quantity = qty,
                updatedAt = now,
            )
        byName[key] = updated
        touched[key] = updated
    }
    return touched.values.toList()
}
