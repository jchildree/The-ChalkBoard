package org.greensidegaming.chalkboard.data.sync

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

@Entity(tableName = "pending_mutations")
data class PendingMutationEntity(
    @PrimaryKey val itemId: String,
)

@Dao
interface PendingMutationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(mutation: PendingMutationEntity)

    @Query("SELECT itemId FROM pending_mutations")
    suspend fun pendingIds(): List<String>

    @Query("DELETE FROM pending_mutations WHERE itemId = :itemId")
    suspend fun clear(itemId: String)

    @Query("DELETE FROM pending_mutations")
    suspend fun clearAll()
}
