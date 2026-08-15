package com.chalkboard.app.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

private object Keys {
    val TIPS = booleanPreferencesKey("chalky_tips")
}

class SettingsPrefs(private val context: Context) {

    val tipsEnabled: Flow<Boolean> = context.settingsDataStore.data.map { it[Keys.TIPS] ?: true }

    suspend fun setTipsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.TIPS] = enabled }
    }
}
