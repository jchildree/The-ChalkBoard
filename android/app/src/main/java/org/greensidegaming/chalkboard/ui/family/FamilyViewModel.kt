package org.greensidegaming.chalkboard.ui.family

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.data.family.FamilyRepository
import org.greensidegaming.chalkboard.data.family.MemberDto
import org.greensidegaming.chalkboard.data.family.PendingInviteDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

data class FamilyUiState(
    val members: List<MemberDto> = emptyList(),
    val invites: List<PendingInviteDto> = emptyList(),
    val newInvite: PendingInviteDto? = null,
    val message: String? = null,
    val loading: Boolean = true,
)

class FamilyViewModel(
    private val repo: FamilyRepository,
    private val isAdmin: suspend () -> Boolean,
) : ViewModel() {

    private val _state = MutableStateFlow(FamilyUiState())
    val state: StateFlow<FamilyUiState> = _state

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val (members, error) = repo.members()
            val invites = if (isAdmin()) repo.invites() else emptyList()
            _state.value = _state.value.copy(members = members, invites = invites, message = error, loading = false)
        }
    }

    fun createInvite(role: String) {
        viewModelScope.launch {
            val (invite, error) = repo.createInvite(role)
            _state.value = _state.value.copy(newInvite = invite, message = error)
            if (invite != null) refresh()
        }
    }

    fun dismissInvite() {
        _state.value = _state.value.copy(newInvite = null)
    }

    fun revokeInvite(id: String) = change { repo.revokeInvite(id) }

    fun setRole(id: String, role: String) = change { repo.setRole(id, role) }

    fun rename(id: String, name: String) = change { repo.setName(id, name) }

    fun remove(id: String) = change { repo.remove(id) }

    fun setPassword(member: MemberDto, password: String) {
        viewModelScope.launch {
            val error = repo.setPassword(member.id, password)
            _state.value = _state.value.copy(message = error ?: "New password set for " + member.displayName + ".")
        }
    }

    private fun change(block: suspend () -> String?) {
        viewModelScope.launch {
            val error = block()
            _state.value = _state.value.copy(message = error)
            refresh()
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                FamilyViewModel(
                    repo = app.familyRepository,
                    isAdmin = { app.authRepository.role.firstOrNull() == "admin" },
                )
            }
        }
    }
}
