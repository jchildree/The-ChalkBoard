package org.greensidegaming.chalkboard.data.cookbook.allergen

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.allergenDataStore: DataStore<Preferences> by preferencesDataStore(name = "allergens")

private object Keys {
    val AVOIDED = stringSetPreferencesKey("avoided")
    val HIDE = booleanPreferencesKey("hide_flagged")
    val UPDATED_TS = longPreferencesKey("updated_ts")
}

class AllergenPrefs(private val context: Context) {

    val avoided: Flow<Set<String>> = context.allergenDataStore.data.map { it[Keys.AVOIDED] ?: emptySet() }

    val hideFlagged: Flow<Boolean> = context.allergenDataStore.data.map { it[Keys.HIDE] ?: false }

    suspend fun clear() {
        context.allergenDataStore.edit { it.clear() }
    }

    suspend fun snapshot(): Pair<Set<String>, Long> {
        val prefs = context.allergenDataStore.data.first()
        return (prefs[Keys.AVOIDED] ?: emptySet()) to (prefs[Keys.UPDATED_TS] ?: 0L)
    }

    suspend fun toggle(allergen: String, now: Long) {
        val key = normalizeAllergen(allergen)
        if (key.isEmpty()) return
        context.allergenDataStore.edit { prefs ->
            val current = prefs[Keys.AVOIDED] ?: emptySet()
            prefs[Keys.AVOIDED] = if (key in current) current - key else current + key
            prefs[Keys.UPDATED_TS] = now
        }
    }

    suspend fun applyRemote(allergens: Set<String>, updatedTs: Long) {
        context.allergenDataStore.edit { prefs ->
            if (updatedTs > (prefs[Keys.UPDATED_TS] ?: 0L)) {
                prefs[Keys.AVOIDED] = allergens
                prefs[Keys.UPDATED_TS] = updatedTs
            }
        }
    }

    suspend fun setHideFlagged(hide: Boolean) {
        context.allergenDataStore.edit { it[Keys.HIDE] = hide }
    }
}
