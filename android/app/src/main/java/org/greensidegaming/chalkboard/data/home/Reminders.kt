package org.greensidegaming.chalkboard.data.home

import org.greensidegaming.chalkboard.data.inbox.PantryItemEntity
import org.greensidegaming.chalkboard.data.inbox.RequestEntity

enum class ReminderKind { LOW_STOCK, KID_REQUEST }

data class Reminder(val kind: ReminderKind, val text: String, val key: String = "")

// Includes updatedAt, so a cleared item comes back once its stock changes and is still low.
fun pantryReminderKey(item: PantryItemEntity) = "pantry:${item.id}:${item.updatedAt}"

const val LOW_STOCK_THRESHOLD = 1

fun buildReminders(
    pantry: List<PantryItemEntity>,
    pendingRequests: List<RequestEntity>,
    lowStockThreshold: Int = LOW_STOCK_THRESHOLD,
): List<Reminder> {
    val lowStock = pantry
        .filter { it.quantity <= lowStockThreshold }
        .sortedBy { it.quantity }
        .map { Reminder(ReminderKind.LOW_STOCK, "${it.name} is running low", pantryReminderKey(it)) }

    val requests = pendingRequests
        .sortedByDescending { it.createdAt }
        .map { Reminder(ReminderKind.KID_REQUEST, "${it.requestedBy} asked for ${it.text}", "request:${it.id}") }

    return lowStock + requests
}
