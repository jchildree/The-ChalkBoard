package org.greensidegaming.chalkboard.data.tasks

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.EncodeDefault
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Entity(tableName = "task_pending_mutations")
data class TaskPendingMutationEntity(
    @PrimaryKey val taskId: String,
)

@Dao
interface TaskPendingMutationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(mutation: TaskPendingMutationEntity)

    @Query("SELECT taskId FROM task_pending_mutations")
    suspend fun pendingIds(): List<String>

    @Query("DELETE FROM task_pending_mutations WHERE taskId = :id")
    suspend fun clear(id: String)

    @Query("DELETE FROM task_pending_mutations")
    suspend fun clearAll()
}

@Entity(tableName = "tasks_sync_state")
data class TaskSyncState(
    @PrimaryKey val id: Int = SINGLE_ROW,
    val cursor: Long,
) {
    companion object {
        const val SINGLE_ROW = 0
    }
}

@Dao
interface TaskSyncStateDao {
    @Query("SELECT cursor FROM tasks_sync_state WHERE id = 0")
    suspend fun cursor(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(state: TaskSyncState)

    @Query("DELETE FROM tasks_sync_state")
    suspend fun clear()
}

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class TaskDto(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("note") val note: String,
    @SerialName("tag") val tag: String,
    @SerialName("done") val done: Boolean,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_ts") val updatedTs: Long,
    @SerialName("deleted") val deleted: Boolean,
    @SerialName("row_version") val rowVersion: Long,
    // Always sent: the server reads an omitted field as "keep what is stored".
    @EncodeDefault @SerialName("assignee_id") val assigneeId: String = "",
    @EncodeDefault @SerialName("assignee_name") val assigneeName: String = "",
    @EncodeDefault @SerialName("days") val days: Int = 0,
    @EncodeDefault @SerialName("done_days") val doneDays: String = "",
)

@Serializable
data class TaskSyncRequest(
    @SerialName("since") val since: Long,
    @SerialName("mutations") val mutations: List<TaskDto>,
)

@Serializable
data class TaskSyncResponse(
    @SerialName("cursor") val cursor: Long,
    @SerialName("tasks") val tasks: List<TaskDto>,
)

fun TaskEntity.toDto() = TaskDto(
    id, name, note, tag, done, createdAt, updatedTs, deleted, rowVersion,
    assigneeId, assigneeName, days, doneDays,
)

fun TaskDto.toEntity() = TaskEntity(
    id, name, note, tag, done, createdAt, updatedTs, deleted, rowVersion,
    assigneeId, assigneeName, days, doneDays,
)

/** Row to store for an incoming server task, or null to keep the local row (local is newer or equal). */
fun mergeIncomingTask(local: TaskEntity?, incoming: TaskDto): TaskEntity? =
    if (local == null || incoming.updatedTs > local.updatedTs) incoming.toEntity() else null

/** True once the server copy has caught up with the local edit, so the pending entry can be dropped. */
fun taskSettled(local: TaskEntity, server: TaskDto): Boolean = server.updatedTs >= local.updatedTs
