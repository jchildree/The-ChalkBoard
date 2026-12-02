package org.greensidegaming.chalkboard.data.calendar

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "calendar_events")
data class CalendarEvent(
    @PrimaryKey val id: String,
    val title: String,
    val titleTs: Long,
    val startsAt: Long,
    val startsAtTs: Long,
    val endsAt: Long,
    val endsAtTs: Long,
    val priority: Int,
    val priorityTs: Long,
    val kind: String,
    val kindTs: Long,
    val isAppointment: Boolean,
    val isAppointmentTs: Long,
    val provider: String,
    val providerTs: Long,
    val driver: String,
    val driverTs: Long,
    val prepNotes: String,
    val prepNotesTs: Long,
    val documentIds: String = "[]",
    val documentIdsTs: Long = 0,
    val autoShifted: Boolean,
    val autoShiftedTs: Long,
    val deleted: Boolean,
    val deletedTs: Long,
    val source: String = "native",
    val externalId: String? = null,
    val rowVersion: Long,
)

@Dao
interface CalendarEventDao {
    @Query("SELECT * FROM calendar_events WHERE deleted = 0 ORDER BY startsAt")
    fun observeAll(): Flow<List<CalendarEvent>>

    @Query(
        "SELECT * FROM calendar_events WHERE deleted = 0 AND startsAt < :end AND endsAt > :start ORDER BY startsAt",
    )
    fun observeRange(start: Long, end: Long): Flow<List<CalendarEvent>>

    @Query("SELECT * FROM calendar_events WHERE id = :id")
    suspend fun findById(id: String): CalendarEvent?

    @Query("SELECT * FROM calendar_events")
    suspend fun getAll(): List<CalendarEvent>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(event: CalendarEvent)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(events: List<CalendarEvent>)

    @Query("DELETE FROM calendar_events WHERE source = 'device' AND id NOT IN (:keep)")
    suspend fun deleteDeviceExcept(keep: List<String>)
}
