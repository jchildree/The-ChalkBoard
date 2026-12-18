package org.greensidegaming.chalkboard.data.settings

import androidx.datastore.preferences.core.stringSetPreferencesKey
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

private object Keys {
    val GREETING_CHOICE = stringPreferencesKey("greeting_choice")
    val GREETING_CUSTOM = stringPreferencesKey("greeting_custom")
    val HUE_SHIFT = intPreferencesKey("accent_hue_shift")
    val PREMIUM_STYLE = stringPreferencesKey("premium_style")
    val TEXT_SCALE = floatPreferencesKey("text_scale")
    val HIGH_CONTRAST = booleanPreferencesKey("high_contrast")
    val LARGE_TARGETS = booleanPreferencesKey("large_targets")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val ASK_CHALKY = booleanPreferencesKey("ask_chalky")
    val DINNER_TIME = intPreferencesKey("dinner_time_minutes")
    val CLEARED_EVENTS = stringSetPreferencesKey("cleared_events")
    val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    val TOUR_DONE = booleanPreferencesKey("tour_done")
    val CLEARED_REMINDERS = stringSetPreferencesKey("cleared_reminders")
    val ALTITUDE_FEET = intPreferencesKey("altitude_feet")
    val ALTITUDE_ASKED = booleanPreferencesKey("altitude_asked")
    val RECIPE_PARTS_RESYNC = booleanPreferencesKey("recipe_parts_resync")
    val SYNC_FAILED = booleanPreferencesKey("sync_failed")
}

data class AppearanceSettings(
    val hueShift: Int = 0,
    val textScale: Float = 1f,
    val highContrast: Boolean = false,
    val largeTargets: Boolean = false,
    val themeMode: String = THEME_SYSTEM,
    val premiumStyle: String = "",
)

/** Minutes after midnight: 7:15 PM. */
const val DEFAULT_DINNER_TIME = 19 * 60 + 15

const val THEME_SYSTEM = "system"
const val THEME_LIGHT = "light"
const val THEME_DARK = "dark"

const val GREETING_NAME = "name"
const val GREETING_MAMA = "mama"
const val GREETING_DAD = "dad"
const val GREETING_CUSTOM = "custom"

// What Home calls the person: their own first name unless they picked Mama, Dad or a custom name.
fun greetingName(choice: String, custom: String, displayName: String?): String = when {
    choice == GREETING_MAMA -> "Mama"
    choice == GREETING_DAD -> "Dad"
    choice == GREETING_CUSTOM && custom.isNotBlank() -> custom.trim()
    else -> displayName?.trim()?.substringBefore(" ")?.takeIf { it.isNotEmpty() } ?: "there"
}

/** Only an explicit "false" means the tour is waiting; no stored value is someone from before the tour. */
internal fun isTourPending(stored: Boolean?): Boolean = stored == false

class SettingsPrefs(private val context: Context) {

    // The Ask Chalky shortcuts inside the tabs; the icon in the top bar always stays.
    val askChalky: Flow<Boolean> = context.settingsDataStore.data.map { it[Keys.ASK_CHALKY] ?: true }

    suspend fun setAskChalky(show: Boolean) { context.settingsDataStore.edit { it[Keys.ASK_CHALKY] = show } }

    // Imported calendar events hidden on this phone only; the phone's calendar is untouched.
    val clearedEvents: Flow<Set<String>> = context.settingsDataStore.data.map { it[Keys.CLEARED_EVENTS] ?: emptySet() }

    suspend fun clearEvent(id: String) {
        context.settingsDataStore.edit { it[Keys.CLEARED_EVENTS] = it[Keys.CLEARED_EVENTS].orEmpty() + id }
    }

    // Feet above sea level; 0 means below 3,000 ft and null means never answered. Per phone.
    val altitudeFeet: Flow<Int?> = context.settingsDataStore.data.map { it[Keys.ALTITUDE_FEET] }

    // True once the baking-recipe prompt has been answered or dismissed, so it asks only once.
    val altitudeAsked: Flow<Boolean> = context.settingsDataStore.data.map { it[Keys.ALTITUDE_ASKED] ?: false }

    suspend fun setAltitude(feet: Int) {
        context.settingsDataStore.edit {
            it[Keys.ALTITUDE_FEET] = feet.coerceAtLeast(0)
            it[Keys.ALTITUDE_ASKED] = true
        }
    }

    val syncFailed: Flow<Boolean> = context.settingsDataStore.data.map { it[Keys.SYNC_FAILED] ?: false }

    suspend fun setSyncFailed(failed: Boolean) { context.settingsDataStore.edit { it[Keys.SYNC_FAILED] = failed } }

    /** True once the one-time recipe re-download (for step amounts) has been queued. */
    val recipePartsResync: Flow<Boolean> = context.settingsDataStore.data.map { it[Keys.RECIPE_PARTS_RESYNC] ?: false }

    suspend fun setRecipePartsResync() { context.settingsDataStore.edit { it[Keys.RECIPE_PARTS_RESYNC] = true } }

    suspend fun setAltitudeAsked() { context.settingsDataStore.edit { it[Keys.ALTITUDE_ASKED] = true } }

    val onboardingDone: Flow<Boolean> = context.settingsDataStore.data.map { it[Keys.ONBOARDING_DONE] ?: false }

    // A new signup finishes setup and then sees the intro tour once. People who set up before the tour
    // existed have no stored value, which means "not pending".
    suspend fun setOnboardingDone() {
        context.settingsDataStore.edit {
            it[Keys.ONBOARDING_DONE] = true
            it[Keys.TOUR_DONE] = false
        }
    }

    val tourPending: Flow<Boolean> = context.settingsDataStore.data.map { isTourPending(it[Keys.TOUR_DONE]) }

    suspend fun setTourDone() { context.settingsDataStore.edit { it[Keys.TOUR_DONE] = true } }

    /** Settings "Replay intro tour". */
    suspend fun replayTour() { context.settingsDataStore.edit { it[Keys.TOUR_DONE] = false } }

    // Cleared on this phone only.
    // ponytail: old keys are never pruned; drop ones with no matching item if this grows.
    val clearedReminders: Flow<Set<String>> =
        context.settingsDataStore.data.map { it[Keys.CLEARED_REMINDERS] ?: emptySet() }

    suspend fun clearReminders(keys: List<String>) {
        context.settingsDataStore.edit { it[Keys.CLEARED_REMINDERS] = it[Keys.CLEARED_REMINDERS].orEmpty() + keys }
    }

    // "name" (default) | "mama" | "dad" | "custom"
    val greetingChoice: Flow<String> = context.settingsDataStore.data.map { it[Keys.GREETING_CHOICE] ?: GREETING_NAME }

    val greetingCustom: Flow<String> = context.settingsDataStore.data.map { it[Keys.GREETING_CUSTOM] ?: "" }

    suspend fun setGreetingChoice(choice: String) {
        context.settingsDataStore.edit { it[Keys.GREETING_CHOICE] = choice }
    }

    suspend fun setGreetingCustom(name: String) {
        context.settingsDataStore.edit { it[Keys.GREETING_CUSTOM] = name.trim().take(30) }
    }

    val dinnerTime: Flow<Int> = context.settingsDataStore.data.map { it[Keys.DINNER_TIME] ?: DEFAULT_DINNER_TIME }

    suspend fun setDinnerTime(minutes: Int) { context.settingsDataStore.edit { it[Keys.DINNER_TIME] = minutes } }

    val appearance: Flow<AppearanceSettings> = context.settingsDataStore.data.map {
        AppearanceSettings(
            hueShift = it[Keys.HUE_SHIFT] ?: 0,
            textScale = it[Keys.TEXT_SCALE] ?: 1f,
            highContrast = it[Keys.HIGH_CONTRAST] ?: false,
            largeTargets = it[Keys.LARGE_TARGETS] ?: false,
            themeMode = it[Keys.THEME_MODE] ?: THEME_SYSTEM,
            premiumStyle = it[Keys.PREMIUM_STYLE].orEmpty(),
        )
    }

    suspend fun setThemeMode(v: String) { context.settingsDataStore.edit { it[Keys.THEME_MODE] = v } }
    // Picking a plain color leaves the Plus theme.
    suspend fun setHueShift(v: Int) {
        context.settingsDataStore.edit { it[Keys.HUE_SHIFT] = v; it.remove(Keys.PREMIUM_STYLE) }
    }
    suspend fun setPremiumStyle(id: String) { context.settingsDataStore.edit { it[Keys.PREMIUM_STYLE] = id } }
    suspend fun setTextScale(v: Float) { context.settingsDataStore.edit { it[Keys.TEXT_SCALE] = v } }
    suspend fun setHighContrast(v: Boolean) { context.settingsDataStore.edit { it[Keys.HIGH_CONTRAST] = v } }
    suspend fun setLargeTargets(v: Boolean) { context.settingsDataStore.edit { it[Keys.LARGE_TARGETS] = v } }
}
