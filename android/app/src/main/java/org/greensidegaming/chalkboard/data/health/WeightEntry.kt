package org.greensidegaming.chalkboard.data.health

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
    val updatedTs: Long = 0,
    val deleted: Boolean = false,
    val rowVersion: Long = 0,
)

@Dao
interface WeightEntryDao {
    @Query("SELECT * FROM weight_entries WHERE deleted = 0 ORDER BY loggedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<WeightEntry>>

    @Query("SELECT * FROM weight_entries WHERE id = :id")
    suspend fun findById(id: String): WeightEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: WeightEntry)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: WeightEntry)

    @Query("SELECT COUNT(*) FROM weight_entries WHERE deleted = 0")
    suspend fun count(): Int
}
