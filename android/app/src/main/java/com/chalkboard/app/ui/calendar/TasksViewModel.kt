package com.chalkboard.app.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.chalkboard.app.ChalkboardApp
import com.chalkboard.app.data.inbox.PantryDao
import com.chalkboard.app.data.tasks.TaskDao
import com.chalkboard.app.data.tasks.TaskEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class TasksUiState(
    val tasks: List<TaskEntity> = emptyList(),
    val reminders: List<String> = emptyList(),
)

private const val LOW_STOCK_THRESHOLD = 1

class TasksViewModel(
    private val taskDao: TaskDao,
    pantryDao: PantryDao,
    private val prefs: android.content.SharedPreferences,
) : ViewModel() {

    val uiState: StateFlow<TasksUiState> = combine(
        taskDao.observeAll(),
        pantryDao.observeAll(),
    ) { tasks, pantry ->
        val reminders = pantry
            .filter { it.quantity <= LOW_STOCK_THRESHOLD }
            .map { "${it.name} is low - add to grocery" }
        TasksUiState(tasks = tasks, reminders = reminders)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TasksUiState(),
    )

    init {
        viewModelScope.launch {
            // Seed the demo tasks once; a flag keeps cleared tasks from coming back.
            if (!prefs.getBoolean(SEEDED_KEY, false)) {
                if (taskDao.count() == 0) SEED_TASKS.forEach { taskDao.upsert(it) }
                prefs.edit().putBoolean(SEEDED_KEY, true).apply()
            }
        }
    }

    fun addTask(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            taskDao.upsert(
                TaskEntity(
                    id = UUID.randomUUID().toString(),
                    name = trimmed,
                    note = "",
                    tag = "TODAY",
                    done = false,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun deleteTask(task: TaskEntity) {
        viewModelScope.launch { taskDao.delete(task.id) }
    }

    fun clearDone() {
        viewModelScope.launch { taskDao.clearDone() }
    }

    fun toggleDone(task: TaskEntity) {
        viewModelScope.launch {
            taskDao.upsert(task.copy(done = !task.done))
        }
    }

    companion object {
        private const val SEEDED_KEY = "seeded"

        private val SEED_TASKS = listOf(
            TaskEntity("seed-milk", "Buy fresh milk", "triggered by the pantry tracker", "URGENT", false, 4),
            TaskEntity("seed-dishwasher", "Noah: empty the dishwasher", "chore - syncs to his phone", "CHORE", false, 3),
            TaskEntity("seed-warranty", "Claim warranty: robot vacuum", "expires in 18 days", "WARRANTY", false, 2),
            TaskEntity("seed-laundry", "Fold laundry", "today - 10 min", "TODAY", false, 1),
        )

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                TasksViewModel(
                    taskDao = app.database.taskDao(),
                    pantryDao = app.database.pantryDao(),
                    prefs = app.getSharedPreferences("tasks", android.content.Context.MODE_PRIVATE),
                )
            }
        }
    }
}
