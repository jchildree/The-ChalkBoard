package com.chalkboard.app.ui.cookbook

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.chalkboard.app.ChalkboardApp
import com.chalkboard.app.data.cookbook.DinnerPin
import com.chalkboard.app.data.cookbook.DinnerPinDao
import com.chalkboard.app.data.cookbook.RecipeDao
import com.chalkboard.app.data.cookbook.RecipeEntity
import com.chalkboard.app.data.cookbook.pantryMatch
import com.chalkboard.app.data.inbox.PantryDao
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RecipeRow(
    val recipe: RecipeEntity,
    val matched: Set<String>,
)

data class CookbookUiState(
    val rows: List<RecipeRow> = emptyList(),
    val pinnedId: String? = null,
)

class CookbookViewModel(
    private val recipeDao: RecipeDao,
    private val pantryDao: PantryDao,
    private val dinnerPinDao: DinnerPinDao,
) : ViewModel() {

    val uiState: StateFlow<CookbookUiState> = combine(
        recipeDao.observeAll(),
        pantryDao.observeAll(),
        dinnerPinDao.observe(),
    ) { recipes, pantry, pin ->
        val pantryNames = pantry.map { it.name }
        CookbookUiState(
            rows = recipes.map { RecipeRow(it, pantryMatch(it.ingredients, pantryNames)) },
            pinnedId = pin?.recipeId,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CookbookUiState(),
    )

    init {
        viewModelScope.launch {
            if (recipeDao.count() == 0) {
                recipeDao.upsertAll(SEED_RECIPES)
            }
        }
    }

    fun togglePin(recipeId: String) {
        viewModelScope.launch {
            if (uiState.value.pinnedId == recipeId) {
                dinnerPinDao.clear()
            } else {
                dinnerPinDao.set(DinnerPin(recipeId = recipeId))
            }
        }
    }

    companion object {
        private val SEED_RECIPES = listOf(
            RecipeEntity(
                id = "seed-spaghetti",
                title = "Weeknight Spaghetti",
                description = "Simple tomato and garlic pasta the kids will eat.",
                minutes = 25,
                ingredients = listOf("spaghetti", "canned tomatoes", "garlic", "olive oil", "parmesan"),
                allergens = listOf("gluten", "dairy"),
            ),
            RecipeEntity(
                id = "seed-tacos",
                title = "Sheet-Pan Chicken Tacos",
                description = "Roast, shred, wrap. One pan, little cleanup.",
                minutes = 35,
                ingredients = listOf("chicken thighs", "tortillas", "onion", "lime", "cumin"),
                allergens = listOf("gluten"),
            ),
            RecipeEntity(
                id = "seed-stirfry",
                title = "Veggie Fried Rice",
                description = "Use up leftover rice and whatever is in the crisper.",
                minutes = 20,
                ingredients = listOf("cooked rice", "eggs", "peas", "carrots", "soy sauce"),
                allergens = listOf("egg", "soy"),
            ),
            RecipeEntity(
                id = "seed-oats",
                title = "Overnight Oats",
                description = "Grab-and-go breakfast, made the night before.",
                minutes = 5,
                ingredients = listOf("rolled oats", "milk", "chia seeds", "honey"),
                allergens = listOf("dairy"),
            ),
        )

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                CookbookViewModel(
                    recipeDao = app.database.recipeDao(),
                    pantryDao = app.database.pantryDao(),
                    dinnerPinDao = app.database.dinnerPinDao(),
                )
            }
        }
    }
}
