package org.greensidegaming.chalkboard.data.health

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One logged workout. rowVersion 0 means the row has a local change the server has not seen. */
@Entity(tableName = "workout_entries")
data class WorkoutEntry(
    @PrimaryKey val id: String,
    val name: String,
    val day: String,
    val minutes: Int,
    val notes: String,
    val loggedAt: Long,
    val updatedTs: Long,
    val deleted: Boolean = false,
    val rowVersion: Long = 0,
)

@Entity(tableName = "workout_sync_state")
data class WorkoutSyncState(
    @PrimaryKey val id: Int = 0,
    val cursor: Long,
)

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM workout_entries WHERE deleted = 0 ORDER BY day DESC, loggedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<WorkoutEntry>>

    @Query("SELECT * FROM workout_entries WHERE id = :id")
    suspend fun get(id: String): WorkoutEntry?

    @Query("SELECT * FROM workout_entries WHERE rowVersion = 0")
    suspend fun getPending(): List<WorkoutEntry>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: WorkoutEntry)

    @Query("SELECT cursor FROM workout_sync_state WHERE id = 0")
    suspend fun cursor(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveState(state: WorkoutSyncState)

    @Query("DELETE FROM workout_entries")
    suspend fun clearEntries()

    @Query("DELETE FROM workout_sync_state")
    suspend fun clearState()
}

@Serializable
data class WorkoutDto(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("day") val day: String,
    @SerialName("minutes") val minutes: Int,
    @SerialName("notes") val notes: String,
    @SerialName("logged_at") val loggedAt: Long,
    @SerialName("updated_ts") val updatedTs: Long,
    @SerialName("deleted") val deleted: Boolean,
    @SerialName("row_version") val rowVersion: Long,
)

@Serializable
data class WorkoutSyncRequest(
    @SerialName("since") val since: Long,
    @SerialName("mutations") val mutations: List<WorkoutDto>,
)

@Serializable
data class WorkoutSyncResponse(
    @SerialName("cursor") val cursor: Long,
    @SerialName("workouts") val workouts: List<WorkoutDto>,
)

fun WorkoutEntry.toDto() = WorkoutDto(id, name, day, minutes, notes, loggedAt, updatedTs, deleted, rowVersion)

fun WorkoutDto.toEntity() = WorkoutEntry(id, name, day, minutes, notes, loggedAt, updatedTs, deleted, rowVersion)

/**
 * Row to store for an incoming server workout, or null to keep the local one: a local edit the server
 * has not seen yet (rowVersion 0) that is newer than the incoming copy must not be overwritten.
 */
fun mergeIncomingWorkout(local: WorkoutEntry?, incoming: WorkoutDto): WorkoutEntry? =
    if (local != null && local.rowVersion == 0L && local.updatedTs > incoming.updatedTs) null else incoming.toEntity()
