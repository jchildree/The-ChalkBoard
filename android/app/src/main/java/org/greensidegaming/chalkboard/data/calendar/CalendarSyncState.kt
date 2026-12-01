package org.greensidegaming.chalkboard.data.calendar

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

@Entity(tableName = "calendar_sync_state")
data class CalendarSyncState(
    @PrimaryKey val id: Int = SINGLE_ROW,
    val cursor: Long,
) {
    companion object {
        const val SINGLE_ROW = 0
    }
}

@Dao
interface CalendarSyncStateDao {
    @Query("SELECT cursor FROM calendar_sync_state WHERE id = 0")
    suspend fun cursor(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(state: CalendarSyncState)

    @Query("DELETE FROM calendar_sync_state")
    suspend fun clear()
}
