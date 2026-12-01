package org.greensidegaming.chalkboard.data.inbox.ocr

import org.greensidegaming.chalkboard.data.inbox.PantryItemEntity

fun restockPantry(
    existing: List<PantryItemEntity>,
    items: List<OcrLineItem>,
    now: Long,
    newId: () -> String,
): List<PantryItemEntity> {
    val byName = existing.associateBy { it.name.trim().lowercase() }.toMutableMap()
    val result = mutableListOf<PantryItemEntity>()
    for (item in items) {
        val key = item.name.trim().lowercase()
        if (key.isEmpty()) continue
        val match = byName[key]
        val updated = if (match != null) {
            match.copy(quantity = match.quantity + item.quantity, updatedAt = now)
        } else {
            PantryItemEntity(
                id = newId(),
                name = item.name.trim(),
                category = "Uncategorized",
                quantity = item.quantity,
                updatedAt = now,
            )
        }
        byName[key] = updated
        result += updated
    }
    return result
}
