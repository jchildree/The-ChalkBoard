package org.greensidegaming.chalkboard.data.inbox

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

@Entity(tableName = "request_pending_mutations")
data class RequestPendingMutationEntity(
    @PrimaryKey val requestId: String,
)

@Dao
interface RequestPendingMutationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(mutation: RequestPendingMutationEntity)

    @Query("SELECT requestId FROM request_pending_mutations")
    suspend fun pendingIds(): List<String>

    @Query("DELETE FROM request_pending_mutations WHERE requestId = :id")
    suspend fun clear(id: String)

    @Query("DELETE FROM request_pending_mutations")
    suspend fun clearAll()
}

@Entity(tableName = "requests_sync_state")
data class RequestSyncState(
    @PrimaryKey val id: Int = SINGLE_ROW,
    val cursor: Long,
) {
    companion object {
        const val SINGLE_ROW = 0
    }
}

@Dao
interface RequestSyncStateDao {
    @Query("SELECT cursor FROM requests_sync_state WHERE id = 0")
    suspend fun cursor(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(state: RequestSyncState)

    @Query("DELETE FROM requests_sync_state")
    suspend fun clear()
}
