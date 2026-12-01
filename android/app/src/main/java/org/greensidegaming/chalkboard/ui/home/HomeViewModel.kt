package org.greensidegaming.chalkboard.ui.home

import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.data.cookbook.totalMinutes
import org.greensidegaming.chalkboard.data.cookbook.DinnerPinDao
import org.greensidegaming.chalkboard.data.cookbook.RecipeDao
import org.greensidegaming.chalkboard.data.cookbook.stockChecks
import org.greensidegaming.chalkboard.data.home.Reminder
import org.greensidegaming.chalkboard.data.home.buildReminders
import org.greensidegaming.chalkboard.data.inbox.PantryDao
import org.greensidegaming.chalkboard.data.inbox.RequestDao
import org.greensidegaming.chalkboard.data.inbox.RequestStatus
import org.greensidegaming.chalkboard.data.settings.SettingsPrefs
import org.greensidegaming.chalkboard.data.mealplan.MealPlanEntry
import org.greensidegaming.chalkboard.data.mealplan.customMealName
import org.greensidegaming.chalkboard.data.mealplan.tonightId
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class TonightDinner(
    val recipeId: String,
    val title: String,
    val minutes: Int,
    val matchPercent: Int,
    val allergens: List<String>,
    val custom: Boolean = false,
)

class HomeViewModel(
    recipeDao: RecipeDao,
    pantryDao: PantryDao,
    dinnerPinDao: DinnerPinDao,
    requestDao: RequestDao,
    private val settingsPrefs: SettingsPrefs,
    displayName: kotlinx.coroutines.flow.Flow<String?>,
    mealPlan: Flow<List<MealPlanEntry>>,
) : ViewModel() {

    val greetingName: StateFlow<String> = combine(
        settingsPrefs.greetingChoice,
        settingsPrefs.greetingCustom,
        displayName,
    ) { choice, custom, name -> org.greensidegaming.chalkboard.data.settings.greetingName(choice, custom, name) }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = "there",
    )

    val dinnerTime: StateFlow<Int> = settingsPrefs.dinnerTime.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = org.greensidegaming.chalkboard.data.settings.DEFAULT_DINNER_TIME,
    )

    fun setDinnerTime(minutes: Int) {
        viewModelScope.launch { settingsPrefs.setDinnerTime(minutes) }
    }

    val reminders: StateFlow<List<Reminder>> = combine(
        pantryDao.observeAll(),
        requestDao.observeByStatus(RequestStatus.PENDING),
        settingsPrefs.clearedReminders,
    ) { pantry, requests, cleared ->
        buildReminders(pantry, requests).filterNot { it.key in cleared }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    fun clearReminders(shown: List<Reminder>) {
        viewModelScope.launch { settingsPrefs.clearReminders(shown.map { it.key }) }
    }

    val tonight: StateFlow<TonightDinner?> = combine(
        dinnerPinDao.observe(),
        recipeDao.observeAll(),
        pantryDao.observeAll(),
        mealPlan,
    ) { pin, recipes, pantry, planned ->
        val id = tonightId(planned, LocalDate.now().toString(), pin?.recipeId) ?: return@combine null
        customMealName(id)?.let { return@combine TonightDinner(id, it, 0, 0, emptyList(), custom = true) }
        val recipe = recipes.firstOrNull { it.id == id } ?: return@combine null
        val checks = recipe.stockChecks(pantry.map { it.name to it.quantity })
        val percent = if (checks.isEmpty()) 0 else checks.count { it } * 100 / checks.size
        TonightDinner(recipe.id, recipe.title, recipe.totalMinutes(), percent, recipe.allergens)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                HomeViewModel(
                    recipeDao = app.database.recipeDao(),
                    pantryDao = app.database.pantryDao(),
                    dinnerPinDao = app.database.dinnerPinDao(),
                    requestDao = app.database.requestDao(),
                    settingsPrefs = app.settingsPrefs,
                    displayName = app.authRepository.displayName,
                    mealPlan = app.mealPlanRepository.observeAll(),
                )
            }
        }
    }
}
