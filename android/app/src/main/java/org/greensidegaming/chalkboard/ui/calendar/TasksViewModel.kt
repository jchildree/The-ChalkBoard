package org.greensidegaming.chalkboard.ui.calendar

import org.greensidegaming.chalkboard.data.home.pantryReminderKey
import org.greensidegaming.chalkboard.data.home.ReminderKind
import org.greensidegaming.chalkboard.data.home.Reminder
import org.greensidegaming.chalkboard.data.settings.SettingsPrefs
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.data.inbox.PantryDao
import org.greensidegaming.chalkboard.data.tasks.TaskDao
import org.greensidegaming.chalkboard.data.sync.SyncRepository
import org.greensidegaming.chalkboard.data.tasks.TaskEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TasksUiState(
    val tasks: List<TaskEntity> = emptyList(),
    val reminders: List<Reminder> = emptyList(),
)

private const val LOW_STOCK_THRESHOLD = 1

class TasksViewModel(
    private val taskDao: TaskDao,
    pantryDao: PantryDao,
    private val syncRepository: SyncRepository,
    private val settingsPrefs: SettingsPrefs,
) : ViewModel() {

    val uiState: StateFlow<TasksUiState> = combine(
        taskDao.observeAll(),
        pantryDao.observeAll(),
        settingsPrefs.clearedReminders,
    ) { tasks, pantry, cleared ->
        val reminders = pantry
            .filter { it.quantity <= LOW_STOCK_THRESHOLD && pantryReminderKey(it) !in cleared }
            .map { Reminder(ReminderKind.LOW_STOCK, "${it.name} is low - add to grocery", pantryReminderKey(it)) }
        TasksUiState(tasks = tasks, reminders = reminders)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TasksUiState(),
    )

    fun clearReminders(shown: List<Reminder>) {
        viewModelScope.launch { settingsPrefs.clearReminders(shown.map { it.key }) }
    }

    fun addTask(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch { syncRepository.createTask(trimmed) }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch { syncRepository.deleteTask(task.id) }
    }

    fun clearDone() {
        viewModelScope.launch { syncRepository.clearDoneTasks() }
    }

    fun toggleDone(task: TaskEntity) {
        viewModelScope.launch { syncRepository.toggleTask(task.id) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                TasksViewModel(
                    taskDao = app.database.taskDao(),
                    pantryDao = app.database.pantryDao(),
                    syncRepository = app.syncRepository,
                    settingsPrefs = app.settingsPrefs,
                )
            }
        }
    }
}
