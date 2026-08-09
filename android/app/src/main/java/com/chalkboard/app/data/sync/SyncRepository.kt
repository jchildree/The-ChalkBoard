package com.chalkboard.app.data.sync

import com.chalkboard.app.data.calendar.CalendarEvent
import com.chalkboard.app.data.calendar.CalendarEventDao
import com.chalkboard.app.data.calendar.CalendarEventDto
import com.chalkboard.app.data.calendar.CalendarMerge
import com.chalkboard.app.data.calendar.CalendarPendingMutationDao
import com.chalkboard.app.data.calendar.CalendarPendingMutationEntity
import com.chalkboard.app.data.calendar.CalendarState
import com.chalkboard.app.data.calendar.CalendarSyncRequest
import com.chalkboard.app.data.calendar.CalendarSyncState
import com.chalkboard.app.data.calendar.CalendarSyncStateDao
import com.chalkboard.app.data.remote.ChalkboardApi
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class SyncRepository(
    private val api: ChalkboardApi,
    private val itemDao: ItemDao,
    private val pendingDao: PendingMutationDao,
    private val syncStateDao: SyncStateDao,
    private val calendarDao: CalendarEventDao,
    private val calendarPendingDao: CalendarPendingMutationDao,
    private val calendarSyncStateDao: CalendarSyncStateDao,
    private val now: () -> Long = { System.currentTimeMillis() },
    private val onLocalMutation: () -> Unit = {},
) {
    val items: Flow<List<ItemEntity>> = itemDao.observeActive()

    val calendarEvents: Flow<List<CalendarEvent>> = calendarDao.observeAll()

    suspend fun create(name: String, quantity: Int = 1): String {
        val ts = now()
        val id = UUID.randomUUID().toString()
        val entity = ItemEntity(
            id = id,
            name = name,
            nameTs = ts,
            checked = false,
            checkedTs = ts,
            quantity = quantity,
            quantityTs = ts,
            deleted = false,
            deletedTs = ts,
            rowVersion = 0,
        )
        itemDao.upsert(entity)
        markPending(id)
        return id
    }

    suspend fun rename(id: String, name: String) {
        val current = itemDao.findById(id) ?: return
        itemDao.upsert(current.copy(name = name, nameTs = now()))
        markPending(id)
    }

    suspend fun setChecked(id: String, checked: Boolean) {
        val current = itemDao.findById(id) ?: return
        itemDao.upsert(current.copy(checked = checked, checkedTs = now()))
        markPending(id)
    }

    suspend fun setQuantity(id: String, quantity: Int) {
        val current = itemDao.findById(id) ?: return
        itemDao.upsert(current.copy(quantity = quantity, quantityTs = now()))
        markPending(id)
    }

    suspend fun delete(id: String) {
        val current = itemDao.findById(id) ?: return
        itemDao.upsert(current.copy(deleted = true, deletedTs = now()))
        markPending(id)
    }

    private suspend fun markPending(id: String) {
        pendingDao.enqueue(PendingMutationEntity(id))
        onLocalMutation()
    }

    suspend fun sync(): Boolean {
        val pendingIds = pendingDao.pendingIds()
        val mutations = pendingIds.mapNotNull { id -> itemDao.findById(id)?.toDto() }
        val since = syncStateDao.cursor() ?: 0L

        val response = try {
            val resp = api.sync(SyncRequest(since = since, mutations = mutations))
            if (!resp.isSuccessful) return false
            resp.body() ?: return false
        } catch (e: Exception) {
            return false
        }

        for (dto in response.items) {
            val local = itemDao.findById(dto.id)
            val merged = ItemMerge.merge(local?.toState(), dto.toState())
            itemDao.upsert(merged.toEntity())
        }

        for (id in pendingIds) {
            val serverDto = response.items.firstOrNull { it.id == id } ?: continue
            val merged = itemDao.findById(id) ?: continue
            if (ItemMerge.serverHasCaughtUp(merged.toState(), serverDto.toState())) {
                pendingDao.clear(id)
            }
        }

        syncStateDao.save(SyncState(cursor = response.cursor))
        return true
    }

    suspend fun createCalendarEvent(
        title: String,
        startsAt: Long,
        endsAt: Long,
        priority: Int = 0,
        kind: String = "normal",
        isAppointment: Boolean = false,
        provider: String = "",
        driver: String = "",
        prepNotes: String = "",
    ): String {
        val ts = now()
        val id = UUID.randomUUID().toString()
        val event = CalendarEvent(
            id = id,
            title = title,
            titleTs = ts,
            startsAt = startsAt,
            startsAtTs = ts,
            endsAt = endsAt,
            endsAtTs = ts,
            priority = priority,
            priorityTs = ts,
            kind = kind,
            kindTs = ts,
            isAppointment = isAppointment,
            isAppointmentTs = ts,
            provider = provider,
            providerTs = ts,
            driver = driver,
            driverTs = ts,
            prepNotes = prepNotes,
            prepNotesTs = ts,
            autoShifted = false,
            autoShiftedTs = ts,
            deleted = false,
            deletedTs = ts,
            source = "native",
            externalId = null,
            rowVersion = 0,
        )
        calendarDao.upsert(event)
        markCalendarPending(event)
        return id
    }

    suspend fun updateCalendarEvent(event: CalendarEvent) {
        val current = calendarDao.findById(event.id) ?: return
        if (current.source == "google") return
        calendarDao.upsert(event)
        markCalendarPending(event)
    }

    suspend fun deleteCalendarEvent(id: String) {
        val current = calendarDao.findById(id) ?: return
        if (current.source == "google") return
        val updated = current.copy(deleted = true, deletedTs = now())
        calendarDao.upsert(updated)
        markCalendarPending(updated)
    }

    private suspend fun markCalendarPending(event: CalendarEvent) {
        if (event.source == "google") return
        calendarPendingDao.enqueue(CalendarPendingMutationEntity(event.id))
        onLocalMutation()
    }

    suspend fun syncCalendar(): Boolean {
        val pendingIds = calendarPendingDao.pendingIds()
        val mutations = pendingIds.mapNotNull { id ->
            calendarDao.findById(id)?.takeIf { it.source != "google" }?.toDto()
        }
        val since = calendarSyncStateDao.cursor() ?: 0L

        val response = try {
            val resp = api.syncCalendar(CalendarSyncRequest(since = since, mutations = mutations))
            if (!resp.isSuccessful) return false
            resp.body() ?: return false
        } catch (e: Exception) {
            return false
        }

        for (dto in response.events) {
            val local = calendarDao.findById(dto.id)
            val merged = CalendarMerge.merge(local?.toState(), dto.toState())
            calendarDao.upsert(merged.toEntity())
        }

        for (id in pendingIds) {
            val serverDto = response.events.firstOrNull { it.id == id } ?: continue
            val merged = calendarDao.findById(id) ?: continue
            if (CalendarMerge.serverHasCaughtUp(merged.toState(), serverDto.toState())) {
                calendarPendingDao.clear(id)
            }
        }

        calendarSyncStateDao.save(CalendarSyncState(cursor = response.cursor))
        return true
    }
}

private fun ItemEntity.toState() = ItemState(
    id = id,
    name = name,
    nameTs = nameTs,
    checked = checked,
    checkedTs = checkedTs,
    quantity = quantity,
    quantityTs = quantityTs,
    deleted = deleted,
    deletedTs = deletedTs,
    rowVersion = rowVersion,
)

private fun ItemDto.toState() = ItemState(
    id = id,
    name = name,
    nameTs = nameTs,
    checked = checked,
    checkedTs = checkedTs,
    quantity = quantity,
    quantityTs = quantityTs,
    deleted = deleted,
    deletedTs = deletedTs,
    rowVersion = rowVersion,
)

private fun ItemState.toEntity() = ItemEntity(
    id = id,
    name = name,
    nameTs = nameTs,
    checked = checked,
    checkedTs = checkedTs,
    quantity = quantity,
    quantityTs = quantityTs,
    deleted = deleted,
    deletedTs = deletedTs,
    rowVersion = rowVersion,
)

// Push always sends row_version=0; the server owns version assignment.
private fun ItemEntity.toDto() = ItemDto(
    id = id,
    name = name,
    nameTs = nameTs,
    checked = checked,
    checkedTs = checkedTs,
    quantity = quantity,
    quantityTs = quantityTs,
    deleted = deleted,
    deletedTs = deletedTs,
    rowVersion = 0,
)

private fun CalendarEvent.toState() = CalendarState(
    id = id,
    title = title,
    titleTs = titleTs,
    startsAt = startsAt,
    startsAtTs = startsAtTs,
    endsAt = endsAt,
    endsAtTs = endsAtTs,
    priority = priority,
    priorityTs = priorityTs,
    kind = kind,
    kindTs = kindTs,
    isAppointment = isAppointment,
    isAppointmentTs = isAppointmentTs,
    provider = provider,
    providerTs = providerTs,
    driver = driver,
    driverTs = driverTs,
    prepNotes = prepNotes,
    prepNotesTs = prepNotesTs,
    autoShifted = autoShifted,
    autoShiftedTs = autoShiftedTs,
    deleted = deleted,
    deletedTs = deletedTs,
    source = source,
    externalId = externalId,
    rowVersion = rowVersion,
)

private fun CalendarEventDto.toState() = CalendarState(
    id = id,
    title = title,
    titleTs = titleTs,
    startsAt = startsAt,
    startsAtTs = startsAtTs,
    endsAt = endsAt,
    endsAtTs = endsAtTs,
    priority = priority,
    priorityTs = priorityTs,
    kind = kind,
    kindTs = kindTs,
    isAppointment = isAppointment,
    isAppointmentTs = isAppointmentTs,
    provider = provider,
    providerTs = providerTs,
    driver = driver,
    driverTs = driverTs,
    prepNotes = prepNotes,
    prepNotesTs = prepNotesTs,
    autoShifted = autoShifted,
    autoShiftedTs = autoShiftedTs,
    deleted = deleted,
    deletedTs = deletedTs,
    source = source,
    externalId = externalId,
    rowVersion = rowVersion,
)

private fun CalendarState.toEntity() = CalendarEvent(
    id = id,
    title = title,
    titleTs = titleTs,
    startsAt = startsAt,
    startsAtTs = startsAtTs,
    endsAt = endsAt,
    endsAtTs = endsAtTs,
    priority = priority,
    priorityTs = priorityTs,
    kind = kind,
    kindTs = kindTs,
    isAppointment = isAppointment,
    isAppointmentTs = isAppointmentTs,
    provider = provider,
    providerTs = providerTs,
    driver = driver,
    driverTs = driverTs,
    prepNotes = prepNotes,
    prepNotesTs = prepNotesTs,
    autoShifted = autoShifted,
    autoShiftedTs = autoShiftedTs,
    deleted = deleted,
    deletedTs = deletedTs,
    source = source,
    externalId = externalId,
    rowVersion = rowVersion,
)

private fun CalendarEvent.toDto() = CalendarEventDto(
    id = id,
    title = title,
    titleTs = titleTs,
    startsAt = startsAt,
    startsAtTs = startsAtTs,
    endsAt = endsAt,
    endsAtTs = endsAtTs,
    priority = priority,
    priorityTs = priorityTs,
    kind = kind,
    kindTs = kindTs,
    isAppointment = isAppointment,
    isAppointmentTs = isAppointmentTs,
    provider = provider,
    providerTs = providerTs,
    driver = driver,
    driverTs = driverTs,
    prepNotes = prepNotes,
    prepNotesTs = prepNotesTs,
    autoShifted = autoShifted,
    autoShiftedTs = autoShiftedTs,
    deleted = deleted,
    deletedTs = deletedTs,
    source = source,
    externalId = externalId,
    rowVersion = 0,
)
