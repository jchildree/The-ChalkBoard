package org.greensidegaming.chalkboard.ui.calendar

import org.greensidegaming.chalkboard.LaunchFlags
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.data.calendar.CalendarEvent
import org.greensidegaming.chalkboard.data.inbox.PaperDao
import org.greensidegaming.chalkboard.data.inbox.PaperEntity
import org.greensidegaming.chalkboard.data.calendar.ScheduledEvent
import org.greensidegaming.chalkboard.data.calendar.resolveConflicts
import org.greensidegaming.chalkboard.data.sync.SyncRepository
import org.greensidegaming.chalkboard.data.remote.ChalkboardApi
import org.greensidegaming.chalkboard.data.cookbook.RecipeEntity
import org.greensidegaming.chalkboard.data.mealplan.MealPlanEntry
import org.greensidegaming.chalkboard.data.mealplan.customMealName
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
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

// recipeId is null for a typed-in meal, which has no recipe to open.
data class PlannedMeal(val date: LocalDate, val mealType: String, val name: String, val recipeId: String? = null)

private val MEAL_ORDER = listOf("breakfast", "lunch", "dinner")

/** Meal plan entries from today on, as the calendar lists them. */
internal fun plannedMeals(
    entries: List<MealPlanEntry>,
    titles: Map<String, String>,
    today: LocalDate,
): List<PlannedMeal> = entries.mapNotNull { e ->
    val date = runCatching { LocalDate.parse(e.plannedDate) }.getOrNull() ?: return@mapNotNull null
    val name = customMealName(e.recipeId) ?: titles[e.recipeId] ?: return@mapNotNull null
    if (e.deleted || date < today) null else PlannedMeal(date, e.mealType, name, e.recipeId.takeIf { customMealName(it) == null })
}.sortedWith(compareBy<PlannedMeal> { it.date }.thenBy { MEAL_ORDER.indexOf(it.mealType) })

class CalendarViewModel(
    private val syncRepository: SyncRepository,
    private val api: ChalkboardApi,
    paperDao: PaperDao,
    mealPlan: Flow<List<MealPlanEntry>>,
    recipes: Flow<List<RecipeEntity>>,
) : ViewModel() {

    val meals: StateFlow<List<PlannedMeal>> = combine(mealPlan, recipes) { entries, all ->
        plannedMeals(entries, all.associate { it.id to it.title }, LocalDate.now())
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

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
        if (LaunchFlags.GOOGLE_CALENDAR) viewModelScope.launch {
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
            org.greensidegaming.chalkboard.ads.Ads.afterUserAdd()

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
                CalendarViewModel(syncRepository = app.syncRepository, api = app.api, paperDao = app.database.paperDao(),
                    mealPlan = app.mealPlanRepository.observeAll(),
                    recipes = app.database.recipeDao().observeAll(),
                )
            }
        }
    }
}
