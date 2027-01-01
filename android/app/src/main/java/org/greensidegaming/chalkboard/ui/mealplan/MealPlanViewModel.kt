package org.greensidegaming.chalkboard.ui.mealplan

import org.greensidegaming.chalkboard.data.mealplan.CUSTOM_MEAL_PREFIX
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.data.cookbook.RecipeDao
import org.greensidegaming.chalkboard.data.cookbook.RecipeEntity
import org.greensidegaming.chalkboard.data.mealplan.MealPlanEntry
import org.greensidegaming.chalkboard.data.cookbook.allergen.AllergenPrefs
import org.greensidegaming.chalkboard.data.mealplan.MealPlanRepository
import org.greensidegaming.chalkboard.data.mealplan.isDinnerDish
import org.greensidegaming.chalkboard.data.mealplan.pickSpin
import org.greensidegaming.chalkboard.data.shopping.AggregateResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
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
    val note: String? = null,
)

class MealPlanViewModel(
    private val repo: MealPlanRepository,
    private val recipeDao: RecipeDao,
    private val listRepo: org.greensidegaming.chalkboard.data.shopping.ShoppingListRepository,
    private val avoidedAllergens: suspend () -> Set<String> = { emptySet() },
    private val random: kotlin.random.Random = kotlin.random.Random.Default,
) : ViewModel() {

    private val _weekStart = MutableStateFlow(
        LocalDate.now().with(java.time.DayOfWeek.MONDAY)
    )
    private val _shoppingResult = MutableStateFlow<AggregateResponse?>(null)
    private val _loading = MutableStateFlow(false)
    private val _error = MutableStateFlow<String?>(null)
    private val _note = MutableStateFlow<String?>(null)

    val uiState: StateFlow<MealPlanUiState> = combine(
        _weekStart,
        repo.observeAll(),
        recipeDao.observeAll(),
        _shoppingResult,
        _loading,
        _error,
        _note,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        MealPlanUiState(
            weekStart = values[0] as LocalDate,
            entries = values[1] as List<MealPlanEntry>,
            recipes = values[2] as List<RecipeEntity>,
            shoppingResult = values[3] as AggregateResponse?,
            loading = values[4] as Boolean,
            error = values[5] as String?,
            note = values[6] as String?,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MealPlanUiState())

    fun previousWeek() {
        _weekStart.value = _weekStart.value.minusWeeks(1)
    }

    fun nextWeek() {
        _weekStart.value = _weekStart.value.plusWeeks(1)
    }

    fun addEntry(recipeId: String, date: LocalDate, mealType: String) {
        viewModelScope.launch { repo.upsertLocal(newEntry(recipeId, date, mealType)) }
    }

    fun addCustomEntry(name: String, date: LocalDate, mealType: String) {
        val trimmed = name.trim()
        if (trimmed.isNotEmpty()) addEntry(CUSTOM_MEAL_PREFIX + trimmed, date, mealType)
    }

    private fun newEntry(recipeId: String, date: LocalDate, mealType: String) = MealPlanEntry(
        id = UUID.randomUUID().toString(),
        recipeId = recipeId,
        plannedDate = date.format(DateTimeFormatter.ISO_LOCAL_DATE),
        mealType = mealType,
        servings = 2,
        updatedTs = System.currentTimeMillis(),
        deleted = false,
        rowVersion = 0L,
    )

    private suspend fun plannedRecipeIds(weekStart: LocalDate): MutableSet<String> {
        val start = weekStart.format(DateTimeFormatter.ISO_LOCAL_DATE)
        val end = weekStart.plusDays(6).format(DateTimeFormatter.ISO_LOCAL_DATE)
        return repo.observeAll().first()
            .filter { it.plannedDate >= start && it.plannedDate <= end }
            .map { it.recipeId }
            .toMutableSet()
    }

    fun spinSlot(date: LocalDate, mealType: String) {
        viewModelScope.launch {
            _note.value = null
            val used = plannedRecipeIds(date.with(java.time.DayOfWeek.MONDAY))
            val all = recipeDao.getAll()
            val recipes = if (mealType == "dinner") all.filter { isDinnerDish(it.cuisine) } else all
            val pick = pickSpin(recipes, avoidedAllergens(), used, random)
            if (pick == null) {
                _note.value = NO_SAFE_RECIPE
                return@launch
            }
            repo.upsertLocal(newEntry(pick.id, date, mealType))
            _note.value = "Spun " + pick.title + "."
        }
    }

    // Fills only the empty dinner slots, so meals you already chose stay put.
    fun spinDinners(weekStart: LocalDate) {
        viewModelScope.launch {
            _note.value = null
            val used = plannedRecipeIds(weekStart)
            val filled = repo.observeAll().first()
                .filter { it.mealType == "dinner" }
                .map { it.plannedDate }
                .toSet()
            val recipes = recipeDao.getAll().filter { isDinnerDish(it.cuisine) }
            val avoided = avoidedAllergens()
            var added = 0
            var blocked = false
            for (offset in 0L..6L) {
                val date = weekStart.plusDays(offset)
                if (date.format(DateTimeFormatter.ISO_LOCAL_DATE) in filled) continue
                val pick = pickSpin(recipes, avoided, used, random)
                if (pick == null) {
                    blocked = true
                    break
                }
                used += pick.id
                repo.upsertLocal(newEntry(pick.id, date, "dinner"))
                added++
            }
            _note.value = when {
                blocked && added == 0 -> NO_SAFE_RECIPE
                added == 0 -> "Every dinner this week is already planned."
                else -> "Spun " + added + " dinner" + (if (added == 1) "" else "s") + "."
            }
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

    fun clearWeek(weekStart: LocalDate) {
        viewModelScope.launch {
            repo.clearRange(
                weekStart.format(DateTimeFormatter.ISO_LOCAL_DATE),
                weekStart.plusDays(6).format(DateTimeFormatter.ISO_LOCAL_DATE),
            )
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
        private const val NO_SAFE_RECIPE = "No recipes match your allergen settings."

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                MealPlanViewModel(
                    repo = app.mealPlanRepository,
                    recipeDao = app.database.recipeDao(),
                    listRepo = app.shoppingListRepository,
                    avoidedAllergens = { AllergenPrefs(app).snapshot().first },
                )
            }
        }
    }
}
