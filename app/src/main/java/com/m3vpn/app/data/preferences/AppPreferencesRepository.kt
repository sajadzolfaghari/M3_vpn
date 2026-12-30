package com.m3vpn.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.File
import java.io.IOException

private val Context.appPreferencesDataStore by preferencesDataStore(name = "m3vpn_preferences")

class AppPreferencesRepository(
    private val dataStore: DataStore<Preferences>
) {
    constructor(context: Context) : this(context.appPreferencesDataStore)

    val preferences: Flow<AppPreferences> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw error
        }
        .map { values ->
            val language = values[Keys.LANGUAGE]
                ?.takeIf { it in AppPreferences.supportedLanguages }
                ?: AppPreferences.LANGUAGE_SYSTEM
            val profile = values[Keys.PROFILE]
                ?.takeIf { it in AppPreferences.supportedProfiles }
                ?: AppPreferences.PROFILE_GEMINI
            AppPreferences(
                language = language,
                selectedProfile = profile,
                confirmBeforeClear = values[Keys.CONFIRM_BEFORE_CLEAR] ?: true,
                selectedServerId = values[Keys.SELECTED_SERVER_ID]
            )
        }

    suspend fun setLanguage(language: String) {
        require(language in AppPreferences.supportedLanguages)
        dataStore.edit { it[Keys.LANGUAGE] = language }
    }

    suspend fun setSelectedProfile(profile: String) {
        require(profile in AppPreferences.supportedProfiles)
        dataStore.edit { it[Keys.PROFILE] = profile }
    }

    suspend fun setConfirmBeforeClear(enabled: Boolean) {
        dataStore.edit { it[Keys.CONFIRM_BEFORE_CLEAR] = enabled }
    }

    suspend fun setSelectedServerId(serverId: String?) {
        dataStore.edit { preferences ->
            if (serverId.isNullOrBlank()) preferences.remove(Keys.SELECTED_SERVER_ID)
            else preferences[Keys.SELECTED_SERVER_ID] = serverId
        }
    }

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val PROFILE = stringPreferencesKey("selected_profile")
        val CONFIRM_BEFORE_CLEAR = booleanPreferencesKey("confirm_before_clear")
        val SELECTED_SERVER_ID = stringPreferencesKey("selected_server_id")
    }
}
