package com.chalkboard.app.data.health

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "weight_entries")
data class WeightEntry(
    @PrimaryKey val id: String,
    val weightLbs: Double,
    val loggedAt: Long,
)

@Dao
interface WeightEntryDao {
    @Query("SELECT * FROM weight_entries ORDER BY loggedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<WeightEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: WeightEntry)

    @Query("SELECT COUNT(*) FROM weight_entries")
    suspend fun count(): Int
}
