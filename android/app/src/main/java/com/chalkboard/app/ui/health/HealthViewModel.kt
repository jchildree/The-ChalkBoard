package com.chalkboard.app.ui.health

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.chalkboard.app.ChalkboardApp
import com.chalkboard.app.data.health.Equipment
import com.chalkboard.app.data.health.Exercise
import com.chalkboard.app.data.health.Focus
import com.chalkboard.app.data.health.HealthConnectSource
import com.chalkboard.app.data.health.HealthStepsRequest
import com.chalkboard.app.data.health.TodaySteps
import com.chalkboard.app.data.health.WalkEntry
import com.chalkboard.app.data.health.WalkEntryDao
import com.chalkboard.app.data.health.WalkGpsTracker
import com.chalkboard.app.data.health.WalkWeek
import com.chalkboard.app.data.health.WorkoutEntry
import com.chalkboard.app.data.health.WorkoutRepository
import com.chalkboard.app.data.health.WeightEntry
import com.chalkboard.app.data.health.WeightEntryDao
import com.chalkboard.app.data.health.currentStreak
import com.chalkboard.app.data.health.generateWorkout
import com.chalkboard.app.data.health.swapExercise
import com.chalkboard.app.data.health.weekSummary
import com.chalkboard.app.data.remote.ChalkboardApi
import com.chalkboard.app.data.sync.SyncRepository
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

data class HealthUiState(
    val weights: List<WeightEntry> = emptyList(),
    val walks: List<WalkEntry> = emptyList(),
    val week: WalkWeek = WalkWeek(walks = 0, totalMiles = 0.0),
    val streak: Int = 0,
    val equipment: Equipment = Equipment.NONE,
    val focus: Focus = Focus.FULL_BODY,
    val workout: List<Exercise> = generateWorkout(Equipment.NONE, Focus.FULL_BODY),
    val workoutLog: List<WorkoutEntry> = emptyList(),
    val today: TodaySteps? = null,
    val healthAvailable: Boolean = false,
    val healthGranted: Boolean = false,
)

private val zone: ZoneId = ZoneId.systemDefault()

class HealthViewModel(
    private val weightDao: WeightEntryDao,
    private val walkDao: WalkEntryDao,
    private val api: ChalkboardApi,
    private val syncRepository: SyncRepository,
    private val workoutRepository: WorkoutRepository,
    val healthConnect: HealthConnectSource,
    locationClient: FusedLocationProviderClient,
) : ViewModel() {

    private val walkTracker = WalkGpsTracker(locationClient)
    val liveWalkMiles: StateFlow<Double> = walkTracker.liveMiles

    private val equipment = MutableStateFlow(Equipment.NONE)
    private val focus = MutableStateFlow(Focus.FULL_BODY)
    private val workout = MutableStateFlow(generateWorkout(Equipment.NONE, Focus.FULL_BODY))
    private val today = MutableStateFlow<TodaySteps?>(null)
    private val available = MutableStateFlow(false)
    private val granted = MutableStateFlow(false)

    val uiState: StateFlow<HealthUiState> = combine(
        weightDao.observeRecent(30),
        walkDao.observeRecent(60),
        workoutRepository.observeRecent(30),
        combine(equipment, focus, workout) { e, f, w -> Triple(e, f, w) },
        combine(today, available, granted) { t, a, g -> Triple(t, a, g) },
    ) { weights, walks, log, efw, tag ->
        val (e, f, w) = efw
        val (t, a, g) = tag
        val today = LocalDate.now(zone)
        val weekStart = today.with(DayOfWeek.MONDAY)
        val days = walks.map { LocalDate.parse(it.day) }
        val miles = walks.map { it.miles }
        HealthUiState(
            weights = weights,
            walks = walks,
            week = weekSummary(days, miles, weekStart),
            streak = currentStreak(days, today),
            equipment = e,
            focus = f,
            workout = w,
            workoutLog = log,
            today = t,
            healthAvailable = a,
            healthGranted = g,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HealthUiState(),
    )

    init {
        available.value = healthConnect.isAvailable()
        viewModelScope.launch { granted.value = healthConnect.hasPermissions() }
    }

    fun addWorkout(name: String, minutes: Int, notes: String) {
        if (name.isBlank()) return
        viewModelScope.launch { workoutRepository.add(name, minutes, notes, LocalDate.now(zone).toString()) }
    }

    fun updateWorkout(id: String, name: String, minutes: Int, notes: String) {
        viewModelScope.launch { workoutRepository.update(id, name, minutes, notes) }
    }

    fun removeWorkout(id: String) {
        viewModelScope.launch { workoutRepository.remove(id) }
    }

    fun logWeight(lbs: Double) {
        if (lbs <= 0.0) return
        viewModelScope.launch { syncRepository.logWeight(lbs) }
    }

    fun logWalk(miles: Double) {
        if (miles <= 0.0) return
        viewModelScope.launch { syncRepository.logWalk(LocalDate.now(zone).toString(), miles) }
    }

    fun startGpsWalk() {
        walkTracker.start()
    }

    fun stopGpsWalk() {
        val miles = walkTracker.stop()
        if (miles > 0.0) logWalk(miles)
    }

    fun setEquipment(value: Equipment) {
        equipment.value = value
        workout.value = generateWorkout(value, focus.value)
    }

    fun setFocus(value: Focus) {
        focus.value = value
        workout.value = generateWorkout(equipment.value, value)
    }

    fun swap(index: Int) {
        workout.value = swapExercise(workout.value, index, equipment.value, focus.value)
    }

    fun refreshSteps() {
        viewModelScope.launch {
            available.value = healthConnect.isAvailable()
            granted.value = healthConnect.hasPermissions()
            val reading = healthConnect.readToday() ?: return@launch
            today.value = reading
            try {
                api.postHealthSteps(
                    HealthStepsRequest(
                        day = LocalDate.now(zone).toString(),
                        steps = reading.steps,
                        activeKcal = reading.activeKcal,
                        activeMin = reading.activeMin,
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
            } catch (e: Exception) {
                Log.w("HealthViewModel", "health steps post failed", e)
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                HealthViewModel(
                    weightDao = app.database.weightEntryDao(),
                    walkDao = app.database.walkEntryDao(),
                    api = app.api,
                    syncRepository = app.syncRepository,
                    workoutRepository = app.workoutRepository,
                    healthConnect = HealthConnectSource(app),
                    locationClient = LocationServices.getFusedLocationProviderClient(app),
                )
            }
        }
    }
}
