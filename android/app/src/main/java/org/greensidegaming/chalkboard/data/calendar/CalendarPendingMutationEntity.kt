package org.greensidegaming.chalkboard.data.calendar

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

@Entity(tableName = "calendar_pending_mutations")
data class CalendarPendingMutationEntity(
    @PrimaryKey val eventId: String,
)

@Dao
interface CalendarPendingMutationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(mutation: CalendarPendingMutationEntity)

    @Query("SELECT eventId FROM calendar_pending_mutations")
    suspend fun pendingIds(): List<String>

    @Query("DELETE FROM calendar_pending_mutations WHERE eventId = :eventId")
    suspend fun clear(eventId: String)

    @Query("DELETE FROM calendar_pending_mutations")
    suspend fun clearAll()
}
