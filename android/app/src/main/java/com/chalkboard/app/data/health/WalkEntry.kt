package com.chalkboard.app.data.health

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
)

@Dao
interface WalkEntryDao {
    @Query("SELECT * FROM walk_entries ORDER BY loggedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<WalkEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: WalkEntry)

    @Query("SELECT COUNT(*) FROM walk_entries")
    suspend fun count(): Int
}
