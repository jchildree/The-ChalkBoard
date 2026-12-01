package org.greensidegaming.chalkboard.ui.settings

import org.greensidegaming.chalkboard.LaunchFlags
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.data.billing.EntitlementDto
import org.greensidegaming.chalkboard.data.billing.EntitlementRepository
import org.greensidegaming.chalkboard.data.settings.AppearanceSettings
import org.greensidegaming.chalkboard.data.settings.SettingsPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val entitlementRepository: EntitlementRepository,
    private val settingsPrefs: SettingsPrefs,
) : ViewModel() {

    private val _entitlement = MutableStateFlow(EntitlementDto(plan = "free", status = "inactive"))
    val entitlement: StateFlow<EntitlementDto> = _entitlement.asStateFlow()

    private val _subscribing = MutableStateFlow(false)
    val subscribing: StateFlow<Boolean> = _subscribing.asStateFlow()

    init {
        if (LaunchFlags.PLUS) viewModelScope.launch { _entitlement.value = entitlementRepository.get() }
    }

    fun subscribe() {
        if (_subscribing.value) return
        viewModelScope.launch {
            _subscribing.value = true
            try {
                // ponytail: placeholder token; a real Play Billing purchase supplies
                // the actual token on-device. Backend verify is a stub for now.
                _entitlement.value = entitlementRepository.subscribe("plus", "stub-purchase-token")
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
    fun setTextScale(v: Float) { viewModelScope.launch { settingsPrefs.setTextScale(v) } }
    fun setHighContrast(v: Boolean) { viewModelScope.launch { settingsPrefs.setHighContrast(v) } }
    fun setLargeTargets(v: Boolean) { viewModelScope.launch { settingsPrefs.setLargeTargets(v) } }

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
                SettingsViewModel(app.entitlementRepository, app.settingsPrefs)
            }
        }
    }
}
