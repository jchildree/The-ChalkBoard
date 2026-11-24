package com.chalkboard.app.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.chalkboard.app.ChalkboardApp
import com.chalkboard.app.data.inbox.PantryDao
import com.chalkboard.app.data.tasks.TaskDao
import com.chalkboard.app.data.sync.SyncRepository
import com.chalkboard.app.data.tasks.TaskEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TasksUiState(
    val tasks: List<TaskEntity> = emptyList(),
    val reminders: List<String> = emptyList(),
)

private const val LOW_STOCK_THRESHOLD = 1

class TasksViewModel(
    private val taskDao: TaskDao,
    pantryDao: PantryDao,
    private val syncRepository: SyncRepository,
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
                )
            }
        }
    }
}
