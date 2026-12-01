package org.greensidegaming.chalkboard.ui.auth

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.data.auth.AuthRepository
import org.greensidegaming.chalkboard.data.auth.AuthResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val loading: Boolean = false,
    val error: String? = null,
)

private const val DEV_EMAIL = "admin@chalkboard.dev"
private const val DEV_PASSWORD = "chalkboard-dev"
private const val DEV_HOUSEHOLD = "Dev Household"
private const val DEV_NAME = "Admin"

class AuthViewModel(private val repo: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    val isLoggedIn: StateFlow<Boolean> = repo.isLoggedIn.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = false,
    )

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            val result = repo.login(email, password)
            _uiState.update { it.copy(loading = false, error = result.toErrorMessage()) }
        }
    }

    fun signup(householdName: String, email: String, displayName: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            val result = repo.signup(householdName, email, displayName, password)
            _uiState.update { it.copy(loading = false, error = result.toErrorMessage()) }
        }
    }

    fun acceptInvite(code: String, email: String, displayName: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            val result = repo.acceptInvite(code, email, displayName, password)
            _uiState.update { it.copy(loading = false, error = result.toErrorMessage()) }
        }
    }

    // ponytail: temporary dev-only shortcut, DEBUG-gated at the call site. Logs
    // into a fixed admin account, creating it on first run. Delete before release.
    fun devLogin() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            var result = repo.login(DEV_EMAIL, DEV_PASSWORD)
            if (result !is AuthResult.Success) {
                result = repo.signup(DEV_HOUSEHOLD, DEV_EMAIL, DEV_NAME, DEV_PASSWORD)
            }
            _uiState.update { it.copy(loading = false, error = result.toErrorMessage()) }
        }
    }

    fun logout() {
        viewModelScope.launch { repo.logout() }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                AuthViewModel(app.authRepository)
            }
        }
    }
}

private fun AuthResult.toErrorMessage(): String? = when (this) {
    is AuthResult.Success -> null
    is AuthResult.InvalidCredentials -> "Incorrect email or password"
    is AuthResult.Duplicate -> "That email is already registered"
    is AuthResult.InvalidInvite -> "Invalid invite code"
    is AuthResult.Error -> {
        Log.w("AuthViewModel", message)
        "Something went wrong. Please try again."
    }
}
