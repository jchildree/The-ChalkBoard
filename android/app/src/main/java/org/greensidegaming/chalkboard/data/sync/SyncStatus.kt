package org.greensidegaming.chalkboard.data.sync

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncStatusDao {
    /** Local changes the server has not confirmed. A new synced table needs adding here. */
    @Query(
        """SELECT (SELECT COUNT(*) FROM pending_mutations)
            + (SELECT COUNT(*) FROM calendar_pending_mutations)
            + (SELECT COUNT(*) FROM recipe_pending_mutations)
            + (SELECT COUNT(*) FROM project_pending_mutations)
            + (SELECT COUNT(*) FROM request_pending_mutations)
            + (SELECT COUNT(*) FROM document_pending_mutations)
            + (SELECT COUNT(*) FROM task_pending_mutations)
            + (SELECT COUNT(*) FROM walk_pending_mutations)
            + (SELECT COUNT(*) FROM weight_pending_mutations)
            + (SELECT COUNT(*) FROM allergen_pending_mutations)
            + (SELECT COUNT(*) FROM pantry_items WHERE rowVersion = 0)
            + (SELECT COUNT(*) FROM shopping_list_items WHERE rowVersion = 0)
            + (SELECT COUNT(*) FROM meal_plan_entries WHERE rowVersion = 0)
            + (SELECT COUNT(*) FROM workout_entries WHERE rowVersion = 0)""",
    )
    fun observePendingCount(): Flow<Int>
}

/** What to tell the person, or null when there is nothing wrong. */
fun syncMessage(failed: Boolean, pending: Int, waitingLong: Boolean): String? {
    val changes = if (pending == 1) "1 change" else "$pending changes"
    return when {
        failed && pending > 0 -> "Sync failed - $changes waiting. Tap to retry."
        failed -> "Sync failed. Tap to retry."
        waitingLong && pending > 0 -> "$changes waiting to upload. Tap to retry."
        else -> null
    }
}
