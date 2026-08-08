package com.chalkboard.app.ui.cookbook

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.chalkboard.app.ChalkboardApp
import com.chalkboard.app.data.cookbook.RecipeDao
import com.chalkboard.app.data.cookbook.RecipeEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CookbookUiState(
    val recipes: List<RecipeEntity> = emptyList(),
)

class CookbookViewModel(
    private val recipeDao: RecipeDao,
) : ViewModel() {

    val uiState: StateFlow<CookbookUiState> = recipeDao.observeAll()
        .map { CookbookUiState(recipes = it) }
        .stateIn(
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
                CookbookViewModel(app.database.recipeDao())
            }
        }
    }
}
