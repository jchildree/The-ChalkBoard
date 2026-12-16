package org.greensidegaming.chalkboard.data.auth

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "auth")

private object Keys {
    val TOKEN = stringPreferencesKey("token")
    val USER_ID = stringPreferencesKey("user_id")
    val HOUSEHOLD_ID = stringPreferencesKey("household_id")
    val ROLE = stringPreferencesKey("role")
    val DISPLAY_NAME = stringPreferencesKey("display_name")
}

/** True when the data on the phone belongs to someone other than the account signing in. */
internal fun isDifferentOwner(lastUser: String?, lastHousehold: String?, user: String, household: String): Boolean =
    lastUser != null && (lastUser != user || lastHousehold != household)

class TokenStore(private val context: Context) {

    val token: Flow<String?> = context.dataStore.data.map { it[Keys.TOKEN] }

    val userId: Flow<String?> = context.dataStore.data.map { it[Keys.USER_ID] }

    val householdId: Flow<String?> = context.dataStore.data.map { it[Keys.HOUSEHOLD_ID] }

    val role: Flow<String?> = context.dataStore.data.map { it[Keys.ROLE] }

    val displayName: Flow<String?> = context.dataStore.data.map { it[Keys.DISPLAY_NAME] }

    val isLoggedIn: Flow<Boolean> = token.map { it != null }

    suspend fun saveSession(token: String, userId: String, householdId: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.TOKEN] = token
            prefs[Keys.USER_ID] = userId
            prefs[Keys.HOUSEHOLD_ID] = householdId
        }
    }

    suspend fun saveRole(role: String) {
        context.dataStore.edit { it[Keys.ROLE] = role }
    }

    suspend fun saveDisplayName(name: String) {
        context.dataStore.edit { it[Keys.DISPLAY_NAME] = name }
    }

    /** The server ended the session. Whose data is on the phone is kept, so signing back in keeps it. */
    suspend fun expireSession() {
        context.dataStore.edit { it.remove(Keys.TOKEN) }
    }

    suspend fun clear() {
        context.dataStore.edit { it.clear() }
    }
}
