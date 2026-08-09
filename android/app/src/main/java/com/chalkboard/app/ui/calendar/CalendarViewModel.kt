package com.chalkboard.app.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.chalkboard.app.ChalkboardApp
import com.chalkboard.app.data.calendar.CalendarEvent
import com.chalkboard.app.data.calendar.ScheduledEvent
import com.chalkboard.app.data.calendar.resolveConflicts
import com.chalkboard.app.data.sync.SyncRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CalendarUiState(
    val events: List<CalendarEvent> = emptyList(),
)

class CalendarViewModel(
    private val syncRepository: SyncRepository,
) : ViewModel() {

    val uiState: StateFlow<CalendarUiState> = syncRepository.calendarEvents
        .map { CalendarUiState(events = it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CalendarUiState(),
        )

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

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                CalendarViewModel(syncRepository = app.syncRepository)
            }
        }
    }
}
