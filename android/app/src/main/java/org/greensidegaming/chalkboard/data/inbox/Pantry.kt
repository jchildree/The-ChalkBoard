package org.greensidegaming.chalkboard.data.inbox

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "pantry_items")
data class PantryItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val quantity: Int,
    val updatedAt: Long,
    val deleted: Boolean = false,
    // 0 means a local change the server has not seen.
    val rowVersion: Long = 0,
)

@Entity(tableName = "pantry_sync_state")
data class PantrySyncState(
    @PrimaryKey val id: Int = 0,
    val cursor: Long,
)

@Dao
interface PantryDao {
    @Query("SELECT * FROM pantry_items WHERE deleted = 0 ORDER BY name")
    fun observeAll(): Flow<List<PantryItemEntity>>

    // Local writes go through these two so every change is marked for upload.
    suspend fun upsert(item: PantryItemEntity) = save(item.copy(deleted = false, rowVersion = 0))

    suspend fun delete(id: String) = markDeleted(id, System.currentTimeMillis())

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(item: PantryItemEntity)

    @Query("UPDATE pantry_items SET deleted = 1, rowVersion = 0, updatedAt = :now WHERE id = :id")
    suspend fun markDeleted(id: String, now: Long)

    @Query("SELECT * FROM pantry_items WHERE id = :id")
    suspend fun get(id: String): PantryItemEntity?

    @Query("SELECT * FROM pantry_items WHERE rowVersion = 0")
    suspend fun getPending(): List<PantryItemEntity>

    @Query("SELECT COUNT(*) FROM pantry_items WHERE rowVersion = 0")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT cursor FROM pantry_sync_state WHERE id = 0")
    suspend fun cursor(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveState(state: PantrySyncState)

    @Query("DELETE FROM pantry_items")
    suspend fun clearItems()

    @Query("DELETE FROM pantry_sync_state")
    suspend fun clearState()
}
