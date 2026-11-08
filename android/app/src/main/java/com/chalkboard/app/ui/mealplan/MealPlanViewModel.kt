package com.chalkboard.app.ui.mealplan

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.chalkboard.app.ChalkboardApp
import com.chalkboard.app.data.cookbook.RecipeDao
import com.chalkboard.app.data.cookbook.RecipeEntity
import com.chalkboard.app.data.mealplan.MealPlanEntry
import com.chalkboard.app.data.mealplan.MealPlanRepository
import com.chalkboard.app.data.shopping.AggregateResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

data class MealPlanUiState(
    val weekStart: LocalDate = LocalDate.now().with(java.time.DayOfWeek.MONDAY),
    val entries: List<MealPlanEntry> = emptyList(),
    val recipes: List<RecipeEntity> = emptyList(),
    val shoppingResult: AggregateResponse? = null,
    val loading: Boolean = false,
    val error: String? = null,
)

class MealPlanViewModel(
    private val repo: MealPlanRepository,
    private val recipeDao: RecipeDao,
    private val listRepo: com.chalkboard.app.data.shopping.ShoppingListRepository,
) : ViewModel() {

    private val _weekStart = MutableStateFlow(
        LocalDate.now().with(java.time.DayOfWeek.MONDAY)
    )
    private val _shoppingResult = MutableStateFlow<AggregateResponse?>(null)
    private val _loading = MutableStateFlow(false)
    private val _error = MutableStateFlow<String?>(null)

    val uiState: StateFlow<MealPlanUiState> = combine(
        _weekStart,
        repo.observeAll(),
        recipeDao.observeAll(),
        _shoppingResult,
        _loading,
        _error,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        MealPlanUiState(
            weekStart = values[0] as LocalDate,
            entries = values[1] as List<MealPlanEntry>,
            recipes = values[2] as List<RecipeEntity>,
            shoppingResult = values[3] as AggregateResponse?,
            loading = values[4] as Boolean,
            error = values[5] as String?,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MealPlanUiState())

    fun previousWeek() {
        _weekStart.value = _weekStart.value.minusWeeks(1)
    }

    fun nextWeek() {
        _weekStart.value = _weekStart.value.plusWeeks(1)
    }

    fun addEntry(recipeId: String, date: LocalDate, mealType: String) {
        viewModelScope.launch {
            repo.upsertLocal(
                MealPlanEntry(
                    id = UUID.randomUUID().toString(),
                    recipeId = recipeId,
                    plannedDate = date.format(DateTimeFormatter.ISO_LOCAL_DATE),
                    mealType = mealType,
                    servings = 2,
                    updatedTs = System.currentTimeMillis(),
                    deleted = false,
                    rowVersion = 0L,
                )
            )
        }
    }

    fun removeEntry(id: String) {
        viewModelScope.launch {
            repo.deleteLocal(id)
        }
    }

    fun addShoppingResultToList() {
        val result = _shoppingResult.value ?: return
        viewModelScope.launch {
            result.aisles.forEach { aisle -> listRepo.addAll(aisle.items) { aisle.name } }
            listRepo.addAll(result.ungrouped)
            _shoppingResult.value = null
        }
    }

    fun dismissShoppingResult() {
        _shoppingResult.value = null
    }

    fun addToShoppingList(weekStart: LocalDate) {
        if (_loading.value) return
        _loading.value = true
        _error.value = null
        viewModelScope.launch {
            try {
                val start = weekStart.format(DateTimeFormatter.ISO_LOCAL_DATE)
                val end = weekStart.plusDays(6).format(DateTimeFormatter.ISO_LOCAL_DATE)
                _shoppingResult.value = repo.shoppingList(start, end, recipeDao.getAll())
            } catch (e: Exception) {
                _error.value = e.message
            } finally {
                _loading.value = false
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                MealPlanViewModel(
                    repo = app.mealPlanRepository,
                    recipeDao = app.database.recipeDao(),
                    listRepo = app.shoppingListRepository,
                )
            }
        }
    }
}
