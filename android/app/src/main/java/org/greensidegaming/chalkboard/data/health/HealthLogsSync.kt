package org.greensidegaming.chalkboard.data.health

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class WalkDto(
    @SerialName("id") val id: String,
    @SerialName("day") val day: String,
    @SerialName("miles") val miles: Double,
    @SerialName("logged_at") val loggedAt: Long,
    @SerialName("updated_ts") val updatedTs: Long,
    @SerialName("deleted") val deleted: Boolean,
    @SerialName("row_version") val rowVersion: Long,
)

@Serializable
data class WeightDto(
    @SerialName("id") val id: String,
    @SerialName("weight_lbs") val weightLbs: Double,
    @SerialName("logged_at") val loggedAt: Long,
    @SerialName("updated_ts") val updatedTs: Long,
    @SerialName("deleted") val deleted: Boolean,
    @SerialName("row_version") val rowVersion: Long,
)

@Serializable
data class HealthLogsSyncRequest(
    @SerialName("since_walks") val sinceWalks: Long,
    @SerialName("since_weights") val sinceWeights: Long,
    @SerialName("walks") val walks: List<WalkDto>,
    @SerialName("weights") val weights: List<WeightDto>,
)

@Serializable
data class HealthLogsSyncResponse(
    @SerialName("cursor_walks") val cursorWalks: Long,
    @SerialName("cursor_weights") val cursorWeights: Long,
    @SerialName("walks") val walks: List<WalkDto>,
    @SerialName("weights") val weights: List<WeightDto>,
)

@Entity(tableName = "walk_pending_mutations")
data class WalkPendingMutationEntity(@PrimaryKey val walkId: String)

@Dao
interface WalkPendingMutationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(mutation: WalkPendingMutationEntity)

    @Query("SELECT walkId FROM walk_pending_mutations")
    suspend fun pendingIds(): List<String>

    @Query("DELETE FROM walk_pending_mutations WHERE walkId = :id")
    suspend fun clear(id: String)

    @Query("DELETE FROM walk_pending_mutations")
    suspend fun clearAll()
}

@Entity(tableName = "weight_pending_mutations")
data class WeightPendingMutationEntity(@PrimaryKey val weightId: String)

@Dao
interface WeightPendingMutationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(mutation: WeightPendingMutationEntity)

    @Query("SELECT weightId FROM weight_pending_mutations")
    suspend fun pendingIds(): List<String>

    @Query("DELETE FROM weight_pending_mutations WHERE weightId = :id")
    suspend fun clear(id: String)

    @Query("DELETE FROM weight_pending_mutations")
    suspend fun clearAll()
}

@Entity(tableName = "health_logs_sync_state")
data class HealthLogsSyncState(
    @PrimaryKey val id: Int = SINGLE_ROW,
    val cursorWalks: Long,
    val cursorWeights: Long,
) {
    companion object {
        const val SINGLE_ROW = 0
    }
}

@Dao
interface HealthLogsSyncStateDao {
    @Query("SELECT * FROM health_logs_sync_state WHERE id = 0")
    suspend fun state(): HealthLogsSyncState?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(state: HealthLogsSyncState)

    @Query("DELETE FROM health_logs_sync_state")
    suspend fun clear()
}
