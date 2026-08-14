package com.chalkboard.app.ui.randomizer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.chalkboard.app.ChalkboardApp
import com.chalkboard.app.data.cookbook.DinnerPin
import com.chalkboard.app.data.cookbook.DinnerPinDao
import com.chalkboard.app.data.cookbook.RecipeEntity
import com.chalkboard.app.data.cookbook.SpinRecipe
import com.chalkboard.app.data.cookbook.SpinResult
import com.chalkboard.app.data.cookbook.spin
import com.chalkboard.app.data.sync.SyncRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

class RandomizerViewModel(
    private val syncRepository: SyncRepository,
    private val dinnerPinDao: DinnerPinDao,
) : ViewModel() {

    private val recipes: StateFlow<List<RecipeEntity>> = syncRepository.recipes.stateIn(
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

    fun spinNow() {
        val pool = recipes.value
        if (pool.isEmpty() || _uiState.value.spinning) return

        val spinRecipes = pool.map { SpinRecipe(it.id, it.cuisine, it.protein, it.minutes) }
        val result = spin(spinRecipes, Random(System.nanoTime())) ?: return
        val winnerEntity = pool.firstOrNull { it.id == result.recipeId }
        val winner = winnerEntity?.let {
            WinningRecipe(
                id = it.id,
                title = it.title,
                minutes = it.minutes,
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
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                RandomizerViewModel(
                    syncRepository = app.syncRepository,
                    dinnerPinDao = app.database.dinnerPinDao(),
                )
            }
        }
    }
}
