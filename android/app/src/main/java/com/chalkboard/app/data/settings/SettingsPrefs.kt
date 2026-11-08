package com.chalkboard.app.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

private object Keys {
    val TIPS = booleanPreferencesKey("chalky_tips")
    val GREETING_CHOICE = stringPreferencesKey("greeting_choice")
    val GREETING_CUSTOM = stringPreferencesKey("greeting_custom")
}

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

class SettingsPrefs(private val context: Context) {

    val tipsEnabled: Flow<Boolean> = context.settingsDataStore.data.map { it[Keys.TIPS] ?: true }

    // "name" (default) | "mama" | "dad" | "custom"
    val greetingChoice: Flow<String> = context.settingsDataStore.data.map { it[Keys.GREETING_CHOICE] ?: GREETING_NAME }

    val greetingCustom: Flow<String> = context.settingsDataStore.data.map { it[Keys.GREETING_CUSTOM] ?: "" }

    suspend fun setGreetingChoice(choice: String) {
        context.settingsDataStore.edit { it[Keys.GREETING_CHOICE] = choice }
    }

    suspend fun setGreetingCustom(name: String) {
        context.settingsDataStore.edit { it[Keys.GREETING_CUSTOM] = name.trim().take(30) }
    }

    suspend fun setTipsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.TIPS] = enabled }
    }
}
