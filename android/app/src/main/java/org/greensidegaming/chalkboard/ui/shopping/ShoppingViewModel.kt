package org.greensidegaming.chalkboard.ui.shopping

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.first
import java.util.UUID
import org.greensidegaming.chalkboard.data.shopping.listToPantry
import org.greensidegaming.chalkboard.data.inbox.PantryDao
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.data.cookbook.RecipeEntity
import org.greensidegaming.chalkboard.data.cookbook.pantryMatch
import org.greensidegaming.chalkboard.data.shopping.AggregateResponse
import org.greensidegaming.chalkboard.data.shopping.ShoppingListItem
import org.greensidegaming.chalkboard.data.shopping.ShoppingListRepository
import org.greensidegaming.chalkboard.data.shopping.ShoppingRepository
import org.greensidegaming.chalkboard.data.sync.SyncRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SourceMode { Calendar, AdHoc }

data class ShoppingUiState(
    val mode: SourceMode = SourceMode.AdHoc,
    val selectedRecipeIds: Set<String> = emptySet(),
    val rangeStartTs: Long? = null,
    val rangeEndTs: Long? = null,
    val scale: Double = 1.0,
    val result: AggregateResponse? = null,
    val struckThrough: Set<String> = emptySet(),
    val loading: Boolean = false,
    val error: String? = null,
    val calendarNote: String? = null,
    val addedNote: String? = null,
)

/** How many generated lines are not crossed off. */
internal fun linesToAdd(result: AggregateResponse, struck: Set<String>): Int =
    (result.aisles.flatMap { it.items } + result.ungrouped).count { it.name !in struck }

class ShoppingViewModel(
    private val repository: ShoppingRepository,
    private val listRepository: ShoppingListRepository,
    syncRepository: SyncRepository,
    private val pantryDao: PantryDao,
) : ViewModel() {

    val recipes: StateFlow<List<RecipeEntity>> = syncRepository.recipes.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val listItems: StateFlow<List<ShoppingListItem>> = listRepository.observe().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val _uiState = MutableStateFlow(ShoppingUiState())
    val uiState: StateFlow<ShoppingUiState> = _uiState.asStateFlow()

    fun setMode(mode: SourceMode) {
        _uiState.value = _uiState.value.copy(mode = mode, error = null)
    }

    fun toggleRecipe(id: String) {
        val current = _uiState.value.selectedRecipeIds
        val next = if (current.contains(id)) current - id else current + id
        _uiState.value = _uiState.value.copy(selectedRecipeIds = next)
    }

    fun setRange(startTs: Long?, endTs: Long?) {
        _uiState.value = _uiState.value.copy(rangeStartTs = startTs, rangeEndTs = endTs)
    }

    fun toggleStruck(name: String) {
        val current = _uiState.value.struckThrough
        val next = if (current.contains(name)) current - name else current + name
        _uiState.value = _uiState.value.copy(struckThrough = next)
    }

    fun setScale(scale: Double) {
        _uiState.value = _uiState.value.copy(scale = scale)
    }

    fun addItem(name: String, quantity: String, aisle: String = "") {
        viewModelScope.launch {
            listRepository.add(name, quantity, aisle)
            org.greensidegaming.chalkboard.ads.Ads.afterUserAdd()
        }
    }

    fun setChecked(id: String, checked: Boolean) {
        viewModelScope.launch { listRepository.setChecked(id, checked) }
    }

    fun moveItem(id: String, aisle: String) {
        viewModelScope.launch { listRepository.setAisle(id, aisle) }
    }

    fun setQuantity(id: String, quantity: String) {
        viewModelScope.launch { listRepository.setQuantity(id, quantity) }
    }

    fun removeItem(id: String) {
        viewModelScope.launch { listRepository.remove(id) }
    }

    // Done shopping: every item and quantity goes into the pantry, then the list is deleted.
    fun finishShopping() {
        viewModelScope.launch {
            val items = listRepository.live()
            if (items.isEmpty()) return@launch
            val existing = pantryDao.observeAll().first()
            listToPantry(existing, items, System.currentTimeMillis()) { UUID.randomUUID().toString() }
                .forEach { pantryDao.upsert(it) }
            listRepository.removeAll()
        }
    }

    fun clearChecked() {
        viewModelScope.launch { listRepository.clearChecked() }
    }

    fun clearAddedNote() {
        _uiState.value = _uiState.value.copy(addedNote = null)
    }

    fun addResultToList() {
        val result = _uiState.value.result ?: return
        viewModelScope.launch {
            val struck = _uiState.value.struckThrough
            var added = 0
            result.aisles.forEach { aisle ->
                added += listRepository.addAll(aisle.items.filter { it.name !in struck }) { aisle.name }
            }
            added += listRepository.addAll(result.ungrouped.filter { it.name !in struck })
            _uiState.value = _uiState.value.copy(
                addedNote = if (added == 0) "Everything is already on your list." else "Added $added to your list.",
                // Clear the result so the same amounts cannot be added twice by a second tap.
                result = null,
                selectedRecipeIds = emptySet(),
            )
        }
    }

    fun generate() {
        val state = _uiState.value
        _uiState.value = state.copy(loading = true, error = null, calendarNote = null, addedNote = null)
        viewModelScope.launch {
            try {
                val ids: List<String>
                var note: String? = null
                when (state.mode) {
                    SourceMode.AdHoc -> ids = state.selectedRecipeIds.toList()
                    SourceMode.Calendar -> {
                        val start = state.rangeStartTs
                        val end = state.rangeEndTs
                        if (start == null || end == null) {
                            _uiState.value = state.copy(loading = false, error = "Pick a start and end date.")
                            return@launch
                        }
                        if (start > end) {
                            _uiState.value = state.copy(loading = false, error = "The end date is before the start date.")
                            return@launch
                        }
                        ids = repository.recipeIdsInRange(start, end)
                    }
                }
                if (ids.isEmpty()) {
                    _uiState.value = state.copy(
                        loading = false,
                        error = if (state.mode == SourceMode.Calendar) {
                            "No recipes are planned on those days. Add them in the Meal Plan first."
                        } else {
                            "Pick at least one recipe."
                        },
                        calendarNote = note,
                    )
                    return@launch
                }
                val sourcesById = recipes.value.associate { it.id to it.cookSource }
                val sources = ids.mapNotNull { sourcesById[it] }.filter { it.isNotBlank() }
                if (sources.isEmpty()) {
                    _uiState.value = state.copy(
                        loading = false,
                        error = "Those recipes have no ingredients to add.",
                        calendarNote = note,
                    )
                    return@launch
                }
                val result = repository.aggregate(sources, state.scale)
                val pantry = repository.pantryNames()
                val allNames = result.aisles.flatMap { it.items }.map { it.name } +
                    result.ungrouped.map { it.name }
                val struck = pantryMatch(allNames, pantry)
                _uiState.value = _uiState.value.copy(
                    loading = false,
                    result = result,
                    struckThrough = struck,
                    calendarNote = note,
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    loading = false,
                    error = e.message ?: "Could not build the list.",
                )
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                ShoppingViewModel(
                    repository = ShoppingRepository(
                        api = app.api,
                        mealPlanEntryDao = app.database.mealPlanEntryDao(),
                        pantryDao = app.database.pantryDao(),
                    ),
                    listRepository = app.shoppingListRepository,
                    syncRepository = app.syncRepository,
                    pantryDao = app.database.pantryDao(),
                )
            }
        }
    }
}
