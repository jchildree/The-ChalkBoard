package org.greensidegaming.chalkboard.ui.randomizer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.data.cookbook.totalMinutes
import org.greensidegaming.chalkboard.data.cookbook.DinnerPin
import org.greensidegaming.chalkboard.data.cookbook.DinnerPinDao
import org.greensidegaming.chalkboard.data.cookbook.RecipeEntity
import org.greensidegaming.chalkboard.data.cookbook.SpinRecipe
import org.greensidegaming.chalkboard.data.cookbook.SpinResult
import org.greensidegaming.chalkboard.data.cookbook.Cooktime
import org.greensidegaming.chalkboard.data.cookbook.cooktimeOf
import org.greensidegaming.chalkboard.data.cookbook.presentCooktimes
import org.greensidegaming.chalkboard.data.cookbook.presentCuisines
import org.greensidegaming.chalkboard.data.cookbook.presentProteins
import org.greensidegaming.chalkboard.data.cookbook.spin
import org.greensidegaming.chalkboard.data.mealplan.isDinnerDish
import org.greensidegaming.chalkboard.data.sync.SyncRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.random.Random

data class WinningRecipe(
    val id: String,
    val title: String,
    val minutes: Int,
    val cuisine: String,
    val protein: String,
)

data class RandomizerUiState(
    val hasRecipes: Boolean = false,
    val spinning: Boolean = false,
    val result: SpinResult? = null,
    val winner: WinningRecipe? = null,
)

// Manual field choices; null means "any". Choosing a field flips to pick mode.
data class SpinFilters(
    val pickMode: Boolean = false,
    val cuisine: String? = null,
    val protein: String? = null,
    val cooktime: Cooktime? = null,
)

data class SpinOptions(
    val cuisines: List<String> = emptyList(),
    val proteins: List<String> = emptyList(),
    val cooktimes: List<Cooktime> = emptyList(),
)

private fun RecipeEntity.matches(f: SpinFilters) =
    (f.cuisine == null || cuisine == f.cuisine) &&
        (f.protein == null || protein == f.protein) &&
        (f.cooktime == null || cooktimeOf(totalMinutes()) == f.cooktime)

class RandomizerViewModel(
    private val syncRepository: SyncRepository,
    private val dinnerPinDao: DinnerPinDao,
    private val onPinned: suspend (String) -> Unit = {},
) : ViewModel() {

    private val recipes: StateFlow<List<RecipeEntity>> = syncRepository.recipes.map { all -> all.filter { isDinnerDish(it.cuisine) } }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val pinnedId: StateFlow<String?> = dinnerPinDao.observe()
        .map { it?.recipeId }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    private val _uiState = MutableStateFlow(RandomizerUiState())
    val uiState: StateFlow<RandomizerUiState> = _uiState.asStateFlow()

    val hasRecipes: StateFlow<Boolean> = recipes
        .map { it.isNotEmpty() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = false,
        )

    private val _filters = MutableStateFlow(SpinFilters())
    val filters: StateFlow<SpinFilters> = _filters.asStateFlow()

    val options: StateFlow<SpinOptions> = recipes.map { all ->
        val r = all.map { SpinRecipe(it.id, it.cuisine, it.protein, it.totalMinutes()) }
        SpinOptions(
            presentCuisines(r).filter { it.isNotBlank() }.sorted(),
            presentProteins(r).filter { it.isNotBlank() }.sorted(),
            presentCooktimes(r).sorted(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SpinOptions())

    val matches: StateFlow<List<WinningRecipe>> = combine(recipes, _filters) { all, f ->
        all.filter { it.matches(f) }.sortedBy { it.title.lowercase() }.map {
            WinningRecipe(it.id, it.title, it.totalMinutes(), it.cuisine, it.protein)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setPickMode(pick: Boolean) {
        _filters.value = _filters.value.copy(pickMode = pick)
    }

    // Selecting any field (or "Any") turns the spin toggle off.
    fun selectCuisine(v: String?) { _filters.value = _filters.value.copy(cuisine = v, pickMode = true) }

    fun selectProtein(v: String?) { _filters.value = _filters.value.copy(protein = v, pickMode = true) }

    fun selectCooktime(v: Cooktime?) { _filters.value = _filters.value.copy(cooktime = v, pickMode = true) }

    fun pinRecipe(id: String) {
        viewModelScope.launch {
            dinnerPinDao.set(DinnerPin(recipeId = id))
            onPinned(id)
        }
    }

    fun spinNow() {
        val f = _filters.value
        val pool = recipes.value.filter { it.matches(f) }
        if (pool.isEmpty() || _uiState.value.spinning) return

        val spinRecipes = pool.map { SpinRecipe(it.id, it.cuisine, it.protein, it.totalMinutes()) }
        val result = spin(spinRecipes, Random(System.nanoTime())) ?: return
        val winnerEntity = pool.firstOrNull { it.id == result.recipeId }
        val winner = winnerEntity?.let {
            WinningRecipe(
                id = it.id,
                title = it.title,
                minutes = it.totalMinutes(),
                cuisine = it.cuisine,
                protein = it.protein,
            )
        }

        _uiState.value = _uiState.value.copy(
            hasRecipes = true,
            spinning = true,
            result = result,
            winner = winner,
        )
    }

    fun onSpinSettled() {
        _uiState.value = _uiState.value.copy(spinning = false)
    }

    fun pinWinner() {
        val winner = _uiState.value.winner ?: return
        viewModelScope.launch {
            dinnerPinDao.set(DinnerPin(recipeId = winner.id))
            onPinned(winner.id)
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                RandomizerViewModel(
                    syncRepository = app.syncRepository,
                    dinnerPinDao = app.database.dinnerPinDao(),
                    onPinned = { app.mealPlanRepository.replacePlannedDinner(java.time.LocalDate.now().toString(), it) },
                )
            }
        }
    }
}
