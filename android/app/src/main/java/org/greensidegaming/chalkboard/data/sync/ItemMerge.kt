package org.greensidegaming.chalkboard.data.sync

data class ItemState(
    val id: String,
    val name: String,
    val nameTs: Long,
    val checked: Boolean,
    val checkedTs: Long,
    val quantity: Int,
    val quantityTs: Long,
    val deleted: Boolean,
    val deletedTs: Long,
    val rowVersion: Long,
)

object ItemMerge {

    fun merge(local: ItemState?, server: ItemState): ItemState {
        if (local == null) return server

        val name: String
        val nameTs: Long
        if (server.nameTs > local.nameTs) {
            name = server.name
            nameTs = server.nameTs
        } else {
            name = local.name
            nameTs = local.nameTs
        }

        // checked LWW, but on an exact tie checked=true wins (concurrent-shopper
        // safety: two shoppers checking off the same item should not un-check it).
        val checked: Boolean
        val checkedTs: Long
        when {
            server.checkedTs > local.checkedTs -> {
                checked = server.checked
                checkedTs = server.checkedTs
            }
            server.checkedTs < local.checkedTs -> {
                checked = local.checked
                checkedTs = local.checkedTs
            }
            else -> {
                checked = server.checked || local.checked
                checkedTs = local.checkedTs
            }
        }

        val quantity: Int
        val quantityTs: Long
        if (server.quantityTs > local.quantityTs) {
            quantity = server.quantity
            quantityTs = server.quantityTs
        } else {
            quantity = local.quantity
            quantityTs = local.quantityTs
        }

        val deleted: Boolean
        val deletedTs: Long
        if (server.deletedTs > local.deletedTs) {
            deleted = server.deleted
            deletedTs = server.deletedTs
        } else {
            deleted = local.deleted
            deletedTs = local.deletedTs
        }

        return ItemState(
            id = local.id,
            name = name,
            nameTs = nameTs,
            checked = checked,
            checkedTs = checkedTs,
            quantity = quantity,
            quantityTs = quantityTs,
            deleted = deleted,
            deletedTs = deletedTs,
            rowVersion = maxOf(local.rowVersion, server.rowVersion),
        )
    }

    // Ack rule: a pending mutation is settled once the server's copy is at or
    // ahead of every field the client pushed. If all merged field timestamps
    // are <= the server row's field timestamps, the server has caught up and
    // there is nothing left to push.
    fun serverHasCaughtUp(merged: ItemState, server: ItemState): Boolean =
        merged.nameTs <= server.nameTs &&
            merged.checkedTs <= server.checkedTs &&
            merged.quantityTs <= server.quantityTs &&
            merged.deletedTs <= server.deletedTs
}
