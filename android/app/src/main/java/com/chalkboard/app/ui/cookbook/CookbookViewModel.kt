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
import com.chalkboard.app.data.cookbook.allergen.AllergenPrefs
import com.chalkboard.app.data.cookbook.allergen.allAllergens
import com.chalkboard.app.data.cookbook.allergen.avoidedInRecipe
import com.chalkboard.app.data.cookbook.pantryMatch
import com.chalkboard.app.data.inbox.PantryDao
import com.chalkboard.app.data.sync.SyncRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RecipeRow(
    val recipe: RecipeEntity,
    val matched: Set<String>,
    val warnings: List<String> = emptyList(),
)

data class CookbookUiState(
    val rows: List<RecipeRow> = emptyList(),
    val pinnedId: String? = null,
    val allAllergens: List<String> = emptyList(),
    val avoided: Set<String> = emptySet(),
    val hideFlagged: Boolean = false,
)

class CookbookViewModel(
    private val recipeDao: RecipeDao,
    private val pantryDao: PantryDao,
    private val dinnerPinDao: DinnerPinDao,
    private val syncRepository: SyncRepository,
    private val allergenPrefs: AllergenPrefs,
) : ViewModel() {

    val uiState: StateFlow<CookbookUiState> = combine(
        recipeDao.observeAll(),
        pantryDao.observeAll(),
        dinnerPinDao.observe(),
        allergenPrefs.avoided,
        allergenPrefs.hideFlagged,
    ) { recipes, pantry, pin, avoided, hideFlagged ->
        val pantryNames = pantry.map { it.name }
        val rows = recipes
            .map { RecipeRow(it, pantryMatch(it.ingredients, pantryNames), avoidedInRecipe(it.allergens, avoided)) }
            .filterNot { hideFlagged && it.warnings.isNotEmpty() }
        CookbookUiState(
            rows = rows,
            pinnedId = pin?.recipeId,
            allAllergens = allAllergens(recipes.map { it.allergens }),
            avoided = avoided,
            hideFlagged = hideFlagged,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CookbookUiState(),
    )

    fun toggleAvoid(allergen: String) {
        viewModelScope.launch { syncRepository.toggleAllergen(allergen) }
    }

    fun setHideFlagged(hide: Boolean) {
        viewModelScope.launch { allergenPrefs.setHideFlagged(hide) }
    }

    init {
        viewModelScope.launch {
            if (recipeDao.count() == 0) {
                for (recipe in SEED_RECIPES) {
                    recipeDao.upsert(recipe)
                }
            }
        }
    }

    fun addRecipe(
        title: String,
        description: String,
        minutes: Int,
        cuisine: String,
        protein: String,
        ingredients: List<String>,
        steps: List<String>,
        allergens: List<String>,
        cookSource: String = "",
    ) {
        // ponytail: server parses cook_source; the edited recipe shows raw
        // source until the next sync returns parsed. Add a Kotlin parser only if
        // offline structured preview is requested.
        viewModelScope.launch {
            syncRepository.createRecipe(
                title = title,
                description = description,
                minutes = minutes,
                ingredients = ingredients,
                steps = steps,
                allergens = allergens,
                cuisine = cuisine,
                protein = protein,
                cookSource = cookSource,
            )
        }
    }

    fun editRecipe(recipe: RecipeEntity) {
        viewModelScope.launch {
            syncRepository.updateRecipe(recipe)
        }
    }

    fun deleteRecipe(id: String) {
        viewModelScope.launch {
            syncRepository.deleteRecipe(id)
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
                steps = listOf(
                    "Boil the spaghetti until al dente.",
                    "Simmer tomatoes with garlic in olive oil.",
                    "Toss pasta in sauce and top with parmesan.",
                ),
                allergens = listOf("gluten", "dairy"),
                cuisine = "Italian",
                protein = "none",
                updatedTs = 0L,
                deleted = false,
                rowVersion = 0,
            ),
            RecipeEntity(
                id = "seed-tacos",
                title = "Sheet-Pan Chicken Tacos",
                description = "Roast, shred, wrap. One pan, little cleanup.",
                minutes = 35,
                ingredients = listOf("chicken thighs", "tortillas", "onion", "lime", "cumin"),
                steps = listOf(
                    "Season chicken with cumin and roast on a sheet pan.",
                    "Shred the chicken and squeeze lime over it.",
                    "Warm tortillas and fill with chicken and onion.",
                ),
                allergens = listOf("gluten"),
                cuisine = "Mexican",
                protein = "chicken",
                updatedTs = 0L,
                deleted = false,
                rowVersion = 0,
            ),
            RecipeEntity(
                id = "seed-stirfry",
                title = "Veggie Fried Rice",
                description = "Use up leftover rice and whatever is in the crisper.",
                minutes = 20,
                ingredients = listOf("cooked rice", "eggs", "peas", "carrots", "soy sauce"),
                steps = listOf(
                    "Scramble the eggs and set aside.",
                    "Stir-fry peas and carrots, then add rice.",
                    "Fold in eggs and soy sauce and heat through.",
                ),
                allergens = listOf("egg", "soy"),
                cuisine = "Asian",
                protein = "egg",
                updatedTs = 0L,
                deleted = false,
                rowVersion = 0,
            ),
            RecipeEntity(
                id = "seed-oats",
                title = "Overnight Oats",
                description = "Grab-and-go breakfast, made the night before.",
                minutes = 5,
                ingredients = listOf("rolled oats", "milk", "chia seeds", "honey"),
                steps = listOf(
                    "Combine oats, milk, chia seeds, and honey in a jar.",
                    "Stir well and refrigerate overnight.",
                ),
                allergens = listOf("dairy"),
                cuisine = "American",
                protein = "none",
                updatedTs = 0L,
                deleted = false,
                rowVersion = 0,
            ),
        )

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                CookbookViewModel(
                    recipeDao = app.database.recipeDao(),
                    pantryDao = app.database.pantryDao(),
                    dinnerPinDao = app.database.dinnerPinDao(),
                    syncRepository = app.syncRepository,
                    allergenPrefs = AllergenPrefs(app),
                )
            }
        }
    }
}
