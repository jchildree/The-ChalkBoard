package com.chalkboard.app.ui.cookbook

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.chalkboard.app.ChalkboardApp
import com.chalkboard.app.data.cookbook.DedupCandidate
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
    data class Error(val message: String) : ImportRecipeState
}

class ImportRecipeViewModel(
    private val repository: RecipeImportRepository,
) : ViewModel() {

    private val _state = MutableStateFlow<ImportRecipeState>(ImportRecipeState.Idle)
    val state: StateFlow<ImportRecipeState> = _state

    fun importFromUrl(url: String) {
        viewModelScope.launch {
            _state.value = ImportRecipeState.Loading
            try {
                val imported = repository.importFromUrl(url)
                val dedup = repository.checkDuplicates(imported.title, imported.ingredients)
                _state.value = if (dedup.candidates.isEmpty()) {
                    ImportRecipeState.Ready(imported)
                } else {
                    ImportRecipeState.DedupCheck(dedup.candidates, imported)
                }
            } catch (e: Exception) {
                _state.value = ImportRecipeState.Error(e.message ?: "Unknown error")
            }
        }
    }

    fun confirmImport(imported: ImportedRecipeDto) {
        _state.value = ImportRecipeState.Ready(imported)
    }

    fun cloneCommunity(id: String) {
        viewModelScope.launch {
            _state.value = ImportRecipeState.Loading
            try {
                val cloned = repository.cloneCommunityRecipe(id)
                _state.value = ImportRecipeState.Ready(
                    ImportedRecipeDto(
                        cookSource = cloned.cookSource,
                        title = cloned.title,
                        ingredients = cloned.ingredients.split("\n").filter { it.isNotBlank() },
                    )
                )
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
                ImportRecipeViewModel(
                    repository = RecipeImportRepositoryImpl(app.api),
                )
            }
        }
    }
}
