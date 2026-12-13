package org.greensidegaming.chalkboard.ui.cookbook

import kotlinx.coroutines.CancellationException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.data.billing.EntitlementDto
import org.greensidegaming.chalkboard.data.billing.EntitlementRepository
import org.greensidegaming.chalkboard.data.cookbook.CommunityRecipeDto
import org.greensidegaming.chalkboard.data.cookbook.DedupCandidate
import org.greensidegaming.chalkboard.data.cookbook.ForbiddenException
import org.greensidegaming.chalkboard.data.cookbook.ImportRecipeResponse
import org.greensidegaming.chalkboard.data.cookbook.ImportedRecipeDto
import org.greensidegaming.chalkboard.data.cookbook.RecipeImportRepository
import org.greensidegaming.chalkboard.data.cookbook.RecipeImportRepositoryImpl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

sealed interface ImportRecipeState {
    data object Idle : ImportRecipeState
    data object Loading : ImportRecipeState
    data class Added(val count: Int) : ImportRecipeState
    /** Picks left unadded because the cookbook already has that title; they stay selected. */
    data class Duplicate(val titles: List<String>, val added: Int) : ImportRecipeState
    data class Error(val message: String) : ImportRecipeState
}

/** One link on the From URL tab, waiting for the user to add or skip it. */
data class UrlImport(
    val url: String,
    val recipe: ImportedRecipeDto? = null,
    val duplicates: List<DedupCandidate> = emptyList(),
    val error: String? = null,
    val added: Boolean = false,
)

private const val MAX_LINKS = 10

sealed interface CommunityUiState {
    data object Loading : CommunityUiState
    data object Locked : CommunityUiState
    data class Loaded(
        val recipes: List<CommunityRecipeDto>,
        val nextCursor: String,
        val isLoadingMore: Boolean = false,
    ) : CommunityUiState
    data class Error(val message: String) : CommunityUiState
}

class ImportRecipeViewModel(
    private val repository: RecipeImportRepository,
    private val getEntitlement: suspend () -> EntitlementDto,
    // Local-first add: file the copy on the phone, let normal sync carry it to the server.
    private val saveLocal: suspend (CommunityRecipeDto) -> Unit = {},
    private val localTitles: suspend () -> List<String> = { emptyList() },
) : ViewModel() {

    private val _state = MutableStateFlow<ImportRecipeState>(ImportRecipeState.Idle)
    val state: StateFlow<ImportRecipeState> = _state

    private val _urlImports = MutableStateFlow<List<UrlImport>>(emptyList())
    val urlImports: StateFlow<List<UrlImport>> = _urlImports

    private val _urlLoading = MutableStateFlow(false)
    val urlLoading: StateFlow<Boolean> = _urlLoading

    private val _communityState = MutableStateFlow<CommunityUiState>(CommunityUiState.Loading)
    val communityState: StateFlow<CommunityUiState> = _communityState

    // Keyed by id and holding the recipe, so picks survive a new search or filter.
    private val _selected = MutableStateFlow<Map<String, CommunityRecipeDto>>(emptyMap())
    val selected: StateFlow<Map<String, CommunityRecipeDto>> = _selected

    private var activeSearch = ""
    private var activeCuisine = ""
    private var activeProtein = ""
    private var activeDietary = ""

    init {
        loadCommunity()
    }

    fun loadCommunity(
        search: String = activeSearch,
        cuisine: String = activeCuisine,
        protein: String = activeProtein,
        dietary: String = activeDietary,
    ) {
        activeSearch = search
        activeCuisine = cuisine
        activeProtein = protein
        activeDietary = dietary
        _communityState.value = CommunityUiState.Loading
        viewModelScope.launch {
            val ent = getEntitlement()
            if (ent.plan != "plus" || ent.status != "active") {
                _communityState.value = CommunityUiState.Locked
                return@launch
            }
            try {
                val result = repository.listCommunity(search, cuisine, protein, dietary, "")
                _communityState.value = CommunityUiState.Loaded(result.recipes, result.nextCursor)
            } catch (e: ForbiddenException) {
                _communityState.value = CommunityUiState.Locked
            } catch (e: Exception) {
                _communityState.value = CommunityUiState.Error(e.message ?: "Unknown error")
            }
        }
    }

    fun loadMoreCommunity() {
        val current = _communityState.value as? CommunityUiState.Loaded ?: return
        if (current.nextCursor.isEmpty() || current.isLoadingMore) return
        _communityState.value = current.copy(isLoadingMore = true)
        viewModelScope.launch {
            try {
                val result = repository.listCommunity(
                    activeSearch, activeCuisine, activeProtein, activeDietary, current.nextCursor,
                )
                _communityState.value = CommunityUiState.Loaded(
                    recipes = current.recipes + result.recipes,
                    nextCursor = result.nextCursor,
                )
            } catch (e: Exception) {
                _communityState.value = current.copy(isLoadingMore = false)
            }
        }
    }

    fun flagRecipe(id: String, onHiddenGlobally: () -> Unit) {
        val current = _communityState.value as? CommunityUiState.Loaded ?: return
        _communityState.value = current.copy(recipes = current.recipes.filter { it.id != id })
        _selected.value = _selected.value - id
        viewModelScope.launch {
            try {
                val resp = repository.flagRecipe(id)
                if (resp.hiddenGlobally) onHiddenGlobally()
            } catch (_: Exception) {
                // flag is best-effort; local removal already applied
            }
        }
    }

    /** Reads each link in turn; results appear as they arrive. */
    fun importFromUrls(text: String) {
        if (_urlLoading.value) return
        val urls = text.split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .map { if ("://" in it) it else "https://$it" }
            .distinct()
            .take(MAX_LINKS)
        _urlLoading.value = true
        _urlImports.value = emptyList()
        viewModelScope.launch {
            for (url in urls) {
                val result = try {
                    val resp = repository.importFromUrl(url)
                    UrlImport(url, recipe = resp.recipe, duplicates = resp.duplicates)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: ForbiddenException) {
                    UrlImport(url, error = "This site has no standard recipe data, so it cannot be imported.")
                } catch (e: Exception) {
                    UrlImport(url, error = "No recipe could be read from this link.")
                }
                _urlImports.value = _urlImports.value + result
            }
            _urlLoading.value = false
        }
    }

    fun markAdded(url: String) {
        _urlImports.value = _urlImports.value.map { if (it.url == url) it.copy(added = true) else it }
    }

    fun skipImport(url: String) {
        _urlImports.value = _urlImports.value.filter { it.url != url }
    }

    fun toggleSelected(recipe: CommunityRecipeDto) {
        val picks = _selected.value
        _selected.value = if (recipe.id in picks) picks - recipe.id else picks + (recipe.id to recipe)
    }

    fun clearSelected() {
        _selected.value = emptyMap()
        resetToIdle()
    }

    // Copies are saved on the phone first, so they show in the cookbook at once; sync sends them to the server after.
    fun addSelected(force: Boolean = false) {
        if (_state.value == ImportRecipeState.Loading) return
        _state.value = ImportRecipeState.Loading
        viewModelScope.launch {
            try {
                val held = localTitles().map { it.trim().lowercase() }.toMutableSet()
                val skipped = mutableListOf<String>()
                var added = 0
                for (recipe in _selected.value.values.toList()) {
                    val title = recipe.title.trim().lowercase()
                    if (!force && title in held) {
                        skipped += recipe.title
                        continue
                    }
                    saveLocal(recipe)
                    held += title
                    added++
                    _selected.value = _selected.value - recipe.id
                }
                _state.value = if (skipped.isEmpty()) {
                    ImportRecipeState.Added(added)
                } else {
                    ImportRecipeState.Duplicate(skipped, added)
                }
            } catch (e: Exception) {
                _state.value = ImportRecipeState.Error(e.message ?: "Unknown error")
            }
        }
    }

    fun resetToIdle() {
        _state.value = ImportRecipeState.Idle
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                val entRepo = EntitlementRepository(app.api)
                ImportRecipeViewModel(
                    repository = RecipeImportRepositoryImpl(app.api),
                    getEntitlement = { entRepo.get() },
                    saveLocal = { c ->
                        app.syncRepository.createRecipe(
                            title = c.title,
                            description = c.description,
                            minutes = c.minutes,
                            ingredients = c.ingredients.split("\n").filter { it.isNotBlank() },
                            steps = c.steps.split("\n").filter { it.isNotBlank() },
                            allergens = c.allergens.split("\n").filter { it.isNotBlank() },
                            cuisine = c.cuisine,
                            protein = c.protein,
                            cookSource = c.cookSource,
                            imageUrl = c.imageUrl,
                        )
                    },
                    localTitles = { app.syncRepository.recipes.first().map { it.title } },
                )
            }
        }
    }
}
