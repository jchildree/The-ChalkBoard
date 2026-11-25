package com.chalkboard.app.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.chalkboard.app.ChalkboardApp
import com.chalkboard.app.data.calendar.CalendarEvent
import com.chalkboard.app.data.inbox.PaperDao
import com.chalkboard.app.data.inbox.PaperEntity
import com.chalkboard.app.data.calendar.ScheduledEvent
import com.chalkboard.app.data.calendar.resolveConflicts
import com.chalkboard.app.data.sync.SyncRepository
import com.chalkboard.app.data.remote.ChalkboardApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CalendarUiState(
    val events: List<CalendarEvent> = emptyList(),
    val googleConnected: Boolean? = null,
)

class CalendarViewModel(
    private val syncRepository: SyncRepository,
    private val api: ChalkboardApi,
    paperDao: PaperDao,
) : ViewModel() {

    val documents: StateFlow<List<PaperEntity>> = paperDao.observeAll().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    fun editEvent(event: CalendarEvent, fields: EventFields) {
        viewModelScope.launch {
            syncRepository.updateCalendarEvent(event.withEdit(fields, System.currentTimeMillis()))
        }
    }

    fun deleteEvent(id: String) {
        viewModelScope.launch { syncRepository.deleteCalendarEvent(id) }
    }

    fun setLinkedDocuments(event: CalendarEvent, ids: List<String>) {
        viewModelScope.launch {
            syncRepository.updateCalendarEvent(
                event.copy(documentIds = encodeDocumentIds(ids), documentIdsTs = System.currentTimeMillis()),
            )
        }
    }

    private val _googleConnected = MutableStateFlow<Boolean?>(null)

    val uiState: StateFlow<CalendarUiState> = combine(
        syncRepository.calendarEvents,
        _googleConnected,
    ) { events, connected ->
        CalendarUiState(events = events, googleConnected = connected)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CalendarUiState(),
    )

    init {
        viewModelScope.launch {
            try {
                val resp = api.googleStatus()
                if (resp.isSuccessful) {
                    _googleConnected.value = resp.body()?.connected
                }
            } catch (_: Exception) {
                // status is optional; failure leaves indicator as null
            }
        }
    }

    fun addEvent(
        title: String,
        startsAt: Long,
        endsAt: Long,
        priority: Int,
        kind: String,
        isAppointment: Boolean,
        provider: String,
        driver: String,
        prepNotes: String,
    ) {
        viewModelScope.launch {
            val existing = uiState.value.events
            val addedId = syncRepository.createCalendarEvent(
                title = title,
                startsAt = startsAt,
                endsAt = endsAt,
                priority = priority,
                kind = kind,
                isAppointment = isAppointment,
                provider = provider,
                driver = driver,
                prepNotes = prepNotes,
            )

            val added = ScheduledEvent(
                id = addedId,
                startsAt = startsAt,
                endsAt = endsAt,
                priority = priority,
            )
            val before = existing.map {
                ScheduledEvent(
                    id = it.id,
                    startsAt = it.startsAt,
                    endsAt = it.endsAt,
                    priority = it.priority,
                    autoShifted = it.autoShifted,
                )
            }
            val resolved = resolveConflicts(before, added)

            val byId = existing.associateBy { it.id }
            for (scheduled in resolved) {
                if (scheduled.id == addedId) continue
                val original = byId[scheduled.id] ?: continue
                if (scheduled.startsAt != original.startsAt ||
                    scheduled.endsAt != original.endsAt ||
                    scheduled.autoShifted != original.autoShifted
                ) {
                    syncRepository.updateCalendarEvent(
                        original.copy(
                            startsAt = scheduled.startsAt,
                            endsAt = scheduled.endsAt,
                            autoShifted = scheduled.autoShifted,
                        ),
                    )
                }
            }
        }
    }

    fun getConnectUrl(onResult: (String?) -> Unit) {
        viewModelScope.launch {
            try {
                val resp = api.googleConnectUrl()
                onResult(if (resp.isSuccessful) resp.body()?.url else null)
            } catch (_: Exception) {
                onResult(null)
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                CalendarViewModel(syncRepository = app.syncRepository, api = app.api, paperDao = app.database.paperDao())
            }
        }
    }
}
