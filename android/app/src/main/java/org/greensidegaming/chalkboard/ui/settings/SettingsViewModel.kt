package org.greensidegaming.chalkboard.ui.settings

import org.greensidegaming.chalkboard.LaunchFlags
import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.data.billing.EntitlementDto
import org.greensidegaming.chalkboard.data.auth.AuthRepository
import org.greensidegaming.chalkboard.data.billing.EntitlementRepository
import org.greensidegaming.chalkboard.data.billing.PlayBilling
import org.greensidegaming.chalkboard.data.billing.isActive
import org.greensidegaming.chalkboard.data.settings.AppearanceSettings
import org.greensidegaming.chalkboard.data.settings.SettingsPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val entitlementRepository: EntitlementRepository,
    private val billing: PlayBilling,
    authRepository: AuthRepository,
    private val settingsPrefs: SettingsPrefs,
) : ViewModel() {

    private val _entitlement = MutableStateFlow(EntitlementDto(plan = "free", status = "inactive"))
    val entitlement: StateFlow<EntitlementDto> = _entitlement.asStateFlow()

    private val _cancelled = MutableStateFlow(false)
    val cancelled: StateFlow<Boolean> = _cancelled.asStateFlow()

    private val _subscribing = MutableStateFlow(false)
    val subscribing: StateFlow<Boolean> = _subscribing.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    val isAdmin: StateFlow<Boolean> = authRepository.role.map { it == "admin" }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = false,
    )

    init {
        if (LaunchFlags.PLUS) {
            viewModelScope.launch {
                _entitlement.value = entitlementRepository.get()
                _cancelled.value = _entitlement.value.isActive && billing.isCancelled()
                val token = billing.existingToken()
                if (!_entitlement.value.isActive && token != null && authRepository.role.first() == "admin") confirm(token)
            }
            viewModelScope.launch { billing.purchases.collect { confirm(it) } }
        }
    }

    private suspend fun confirm(token: String) {
        val ent = entitlementRepository.subscribe(token)
        _entitlement.value = ent
        org.greensidegaming.chalkboard.ads.Ads.refresh()
        _message.value = if (ent.isActive) null else "We could not confirm your purchase yet. Reopen Settings to try again."
    }

    fun redeemFounder(code: String) {
        if (code.isBlank()) return
        viewModelScope.launch {
            entitlementRepository.redeemFounder(code.trim())
                .onSuccess {
                    _entitlement.value = it
                    _cancelled.value = false
                    _message.value = null
                    org.greensidegaming.chalkboard.ads.Ads.refresh()
                }
                .onFailure { _message.value = it.message }
        }
    }

    fun subscribe(activity: Activity) {
        if (_subscribing.value) return
        viewModelScope.launch {
            _subscribing.value = true
            try {
                _message.value = billing.launch(activity)
            } finally {
                _subscribing.value = false
            }
        }
    }

    val greetingChoice: StateFlow<String> = settingsPrefs.greetingChoice.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = org.greensidegaming.chalkboard.data.settings.GREETING_NAME,
    )

    val greetingCustom: StateFlow<String> = settingsPrefs.greetingCustom.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = "",
    )

    fun setGreetingChoice(choice: String) {
        viewModelScope.launch { settingsPrefs.setGreetingChoice(choice) }
    }

    fun setGreetingCustom(name: String) {
        viewModelScope.launch { settingsPrefs.setGreetingCustom(name) }
    }

    val appearance: StateFlow<AppearanceSettings> = settingsPrefs.appearance.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppearanceSettings(),
    )

    fun setThemeMode(v: String) { viewModelScope.launch { settingsPrefs.setThemeMode(v) } }
    fun setHueShift(v: Int) { viewModelScope.launch { settingsPrefs.setHueShift(v) } }
    fun setPremiumStyle(id: String) { viewModelScope.launch { settingsPrefs.setPremiumStyle(id) } }
    fun setTextScale(v: Float) { viewModelScope.launch { settingsPrefs.setTextScale(v) } }
    fun setHighContrast(v: Boolean) { viewModelScope.launch { settingsPrefs.setHighContrast(v) } }
    fun setLargeTargets(v: Boolean) { viewModelScope.launch { settingsPrefs.setLargeTargets(v) } }

    val altitudeFeet: StateFlow<Int?> = settingsPrefs.altitudeFeet.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    fun setAltitude(feet: Int) { viewModelScope.launch { settingsPrefs.setAltitude(feet) } }

    val dinnerTime: StateFlow<Int> = settingsPrefs.dinnerTime.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = org.greensidegaming.chalkboard.data.settings.DEFAULT_DINNER_TIME,
    )

    fun setDinnerTime(minutes: Int) {
        viewModelScope.launch { settingsPrefs.setDinnerTime(minutes) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                SettingsViewModel(app.entitlementRepository, app.playBilling, app.authRepository, app.settingsPrefs)
            }
        }
    }
}
