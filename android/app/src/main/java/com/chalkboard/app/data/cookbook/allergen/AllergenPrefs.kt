package com.chalkboard.app.data.cookbook.allergen

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.allergenDataStore: DataStore<Preferences> by preferencesDataStore(name = "allergens")

private object Keys {
    val AVOIDED = stringSetPreferencesKey("avoided")
    val HIDE = booleanPreferencesKey("hide_flagged")
}

class AllergenPrefs(private val context: Context) {

    val avoided: Flow<Set<String>> = context.allergenDataStore.data.map { it[Keys.AVOIDED] ?: emptySet() }

    val hideFlagged: Flow<Boolean> = context.allergenDataStore.data.map { it[Keys.HIDE] ?: false }

    suspend fun toggle(allergen: String) {
        val key = normalizeAllergen(allergen)
        if (key.isEmpty()) return
        context.allergenDataStore.edit { prefs ->
            val current = prefs[Keys.AVOIDED] ?: emptySet()
            prefs[Keys.AVOIDED] = if (key in current) current - key else current + key
        }
    }

    suspend fun setHideFlagged(hide: Boolean) {
        context.allergenDataStore.edit { it[Keys.HIDE] = hide }
    }
}
