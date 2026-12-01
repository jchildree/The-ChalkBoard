package org.greensidegaming.chalkboard.data.sync

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

@Entity(tableName = "sync_state")
data class SyncState(
    @PrimaryKey val id: Int = SINGLE_ROW,
    val cursor: Long,
) {
    companion object {
        const val SINGLE_ROW = 0
    }
}

@Dao
interface SyncStateDao {
    @Query("SELECT cursor FROM sync_state WHERE id = 0")
    suspend fun cursor(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(state: SyncState)

    @Query("DELETE FROM sync_state")
    suspend fun clear()
}
