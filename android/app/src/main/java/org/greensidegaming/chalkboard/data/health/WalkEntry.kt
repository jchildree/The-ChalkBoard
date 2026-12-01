package org.greensidegaming.chalkboard.data.health

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "walk_entries")
data class WalkEntry(
    @PrimaryKey val id: String,
    val day: String,
    val miles: Double,
    val loggedAt: Long,
    val updatedTs: Long = 0,
    val deleted: Boolean = false,
    val rowVersion: Long = 0,
)

@Dao
interface WalkEntryDao {
    @Query("SELECT * FROM walk_entries WHERE deleted = 0 ORDER BY loggedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<WalkEntry>>

    @Query("SELECT * FROM walk_entries WHERE id = :id")
    suspend fun findById(id: String): WalkEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: WalkEntry)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: WalkEntry)

    @Query("SELECT COUNT(*) FROM walk_entries WHERE deleted = 0")
    suspend fun count(): Int
}
