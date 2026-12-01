package org.greensidegaming.chalkboard.data.sync

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Local Room row for a syncable grocery item.
 *
 * Each mergeable field carries its own last-write wall-clock timestamp
 * (millis from System.currentTimeMillis()) captured at edit time. This is
 * the per-field last-writer-wins (LWW) metadata used by [ItemMerge].
 *
 * rowVersion mirrors the server's monotonic version for the row; it is 0
 * until the server has acknowledged the row at least once.
 */
@Entity(tableName = "items")
data class ItemEntity(
    @PrimaryKey val id: String,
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
