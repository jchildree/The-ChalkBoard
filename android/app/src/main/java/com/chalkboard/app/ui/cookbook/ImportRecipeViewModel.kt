package com.chalkboard.app.ui.cookbook

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.chalkboard.app.ChalkboardApp
import com.chalkboard.app.data.billing.EntitlementDto
import com.chalkboard.app.data.billing.EntitlementRepository
import com.chalkboard.app.data.cookbook.CommunityRecipeDto
import com.chalkboard.app.data.cookbook.DuplicateRecipeException
import com.chalkboard.app.data.cookbook.DedupCandidate
import com.chalkboard.app.data.cookbook.ForbiddenException
import com.chalkboard.app.data.cookbook.ImportRecipeResponse
import com.chalkboard.app.data.cookbook.ImportedRecipeDto
import com.chalkboard.app.data.cookbook.RecipeImportRepository
import com.chalkboard.app.data.cookbook.RecipeImportRepositoryImpl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface ImportRecipeState {
    data object Idle : ImportRecipeState
    data object Loading : ImportRecipeState
    data class DedupCheck(
        val candidates: List<DedupCandidate>,
        val imported: ImportedRecipeDto,
    ) : ImportRecipeState
    data class Ready(val imported: ImportedRecipeDto) : ImportRecipeState
    data class Added(val title: String) : ImportRecipeState
    data class Duplicate(val id: String, val title: String) : ImportRecipeState
    data class Error(val message: String) : ImportRecipeState
}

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
) : ViewModel() {

    private val _state = MutableStateFlow<ImportRecipeState>(ImportRecipeState.Idle)
    val state: StateFlow<ImportRecipeState> = _state

    private val _communityState = MutableStateFlow<CommunityUiState>(CommunityUiState.Loading)
    val communityState: StateFlow<CommunityUiState> = _communityState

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
        viewModelScope.launch {
            try {
                val resp = repository.flagRecipe(id)
                if (resp.hiddenGlobally) onHiddenGlobally()
            } catch (_: Exception) {
                // flag is best-effort; local removal already applied
            }
        }
    }

    fun importFromUrl(url: String) {
        viewModelScope.launch {
            _state.value = ImportRecipeState.Loading
            try {
                val resp = repository.importFromUrl(url)
                _state.value = if (resp.duplicates.isEmpty()) {
                    ImportRecipeState.Ready(resp.recipe)
                } else {
                    ImportRecipeState.DedupCheck(resp.duplicates, resp.recipe)
                }
            } catch (e: ForbiddenException) {
                _state.value = ImportRecipeState.Error(
                    "This site has no standard recipe data. Importing it needs ChalkBoard Plus.",
                )
            } catch (e: Exception) {
                _state.value = ImportRecipeState.Error(e.message ?: "Unknown error")
            }
        }
    }

    fun confirmImport(imported: ImportedRecipeDto) {
        _state.value = ImportRecipeState.Ready(imported)
    }

    // The server already files the copy in the household; the app only needs to sync.
    fun cloneCommunity(id: String, force: Boolean = false) {
        viewModelScope.launch {
            _state.value = ImportRecipeState.Loading
            try {
                val cloned = repository.cloneCommunityRecipe(id, force)
                _state.value = ImportRecipeState.Added(cloned.title)
            } catch (e: DuplicateRecipeException) {
                _state.value = ImportRecipeState.Duplicate(id, e.title)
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
                )
            }
        }
    }
}
