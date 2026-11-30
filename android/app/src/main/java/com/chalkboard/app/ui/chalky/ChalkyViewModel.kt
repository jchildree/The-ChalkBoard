package com.chalkboard.app.ui.chalky

import com.chalkboard.app.LaunchFlags
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.chalkboard.app.ChalkboardApp
import com.chalkboard.app.data.billing.EntitlementRepository
import com.chalkboard.app.data.calendar.CalendarEventDao
import com.chalkboard.app.data.chalky.ChalkyChatRequest
import com.chalkboard.app.data.chalky.ChalkyMessageDto
import com.chalkboard.app.data.chalky.assembleContext
import com.chalkboard.app.data.chalky.buildGeminiPrompt
import com.chalkboard.app.data.cookbook.DinnerPinDao
import com.chalkboard.app.data.cookbook.RecipeDao
import com.chalkboard.app.data.inbox.PantryDao
import com.chalkboard.app.data.projects.ProjectDao
import com.chalkboard.app.data.projects.ProjectStepDao
import com.chalkboard.app.data.projects.ProjectSupplyItemDao
import com.chalkboard.app.data.remote.ChalkboardApi
import com.chalkboard.app.data.sync.ItemDao
import com.chalkboard.app.data.tasks.TaskDao
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ChatMessage(
    val fromUser: Boolean,
    val text: String,
)

data class ChalkyUiState(
    val messages: List<ChatMessage> = listOf(
        ChatMessage(fromUser = false, text = "Hi, I'm Chalky. Ask me anything about your household."),
    ),
    val sending: Boolean = false,
    val error: String? = null,
)

class ChalkyViewModel(
    private val api: ChalkboardApi,
    private val pantryDao: PantryDao,
    private val itemDao: ItemDao,
    private val taskDao: TaskDao,
    private val calendarDao: CalendarEventDao,
    private val dinnerPinDao: DinnerPinDao,
    private val recipeDao: RecipeDao,
    private val projectDao: ProjectDao,
    private val projectStepDao: ProjectStepDao,
    private val projectSupplyItemDao: ProjectSupplyItemDao,
    private val entitlementRepository: EntitlementRepository,
) : ViewModel() {

    // null while loading, false on Free (locked), true on Plus.
    private val _isPlus = MutableStateFlow<Boolean?>(if (LaunchFlags.PLUS) null else false)
    val isPlus: StateFlow<Boolean?> = _isPlus.asStateFlow()

    init {
        if (LaunchFlags.PLUS) viewModelScope.launch {
            val ent = entitlementRepository.get()
            _isPlus.value = ent.plan == "plus" && ent.status == "active"
        }
    }

    private val _uiState = MutableStateFlow(ChalkyUiState())
    val uiState: StateFlow<ChalkyUiState> = _uiState.asStateFlow()

    fun send(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || _uiState.value.sending) return

        _uiState.value = _uiState.value.copy(
            messages = _uiState.value.messages + ChatMessage(fromUser = true, text = trimmed),
            sending = true,
        )

        viewModelScope.launch {
            try {
                val context = assembleContext(
                    pantryDao = pantryDao,
                    itemDao = itemDao,
                    taskDao = taskDao,
                    calendarDao = calendarDao,
                    dinnerPinDao = dinnerPinDao,
                    recipeDao = recipeDao,
                    projectDao = projectDao,
                    projectStepDao = projectStepDao,
                    projectSupplyItemDao = projectSupplyItemDao,
                )
                val history = _uiState.value.messages.map {
                    ChalkyMessageDto(
                        role = if (it.fromUser) "user" else "assistant",
                        text = it.text,
                    )
                }
                val response = api.chalkyChat(ChalkyChatRequest(context = context, messages = history))
                val body = response.body()
                if (response.code() == 403) {
                    _isPlus.value = false
                } else if (response.isSuccessful && body != null) {
                    appendChalky(body.reply)
                } else {
                    _uiState.value = _uiState.value.copy(error = "Couldn't reach server.")
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    sending = false,
                    error = "Couldn't reach server.",
                )
                return@launch
            } finally {
                _uiState.value = _uiState.value.copy(sending = false)
            }
        }
    }

    suspend fun geminiPrompt(question: String): String = buildGeminiPrompt(
        context = assembleContext(
            pantryDao = pantryDao,
            itemDao = itemDao,
            taskDao = taskDao,
            calendarDao = calendarDao,
            dinnerPinDao = dinnerPinDao,
            recipeDao = recipeDao,
            projectDao = projectDao,
            projectStepDao = projectStepDao,
            projectSupplyItemDao = projectSupplyItemDao,
        ),
        question = question,
    )

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    private fun appendChalky(text: String) {
        _uiState.value = _uiState.value.copy(
            messages = _uiState.value.messages + ChatMessage(fromUser = false, text = text),
        )
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                ChalkyViewModel(
                    api = app.api,
                    pantryDao = app.database.pantryDao(),
                    itemDao = app.database.itemDao(),
                    taskDao = app.database.taskDao(),
                    calendarDao = app.database.calendarEventDao(),
                    dinnerPinDao = app.database.dinnerPinDao(),
                    recipeDao = app.database.recipeDao(),
                    projectDao = app.database.projectDao(),
                    projectStepDao = app.database.projectStepDao(),
                    projectSupplyItemDao = app.database.projectSupplyItemDao(),
                    entitlementRepository = app.entitlementRepository,
                )
            }
        }
    }
}
