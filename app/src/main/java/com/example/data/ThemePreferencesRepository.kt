package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.neoSettingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "neocart_settings")

class ThemePreferencesRepository(private val context: Context) {
    private val darkModeKey = booleanPreferencesKey("dark_mode_enabled")

    // Default to true (futuristic gaming dark mode) if not yet toggled, or read saved value
    val isDarkModeFlow: Flow<Boolean> = context.neoSettingsDataStore.data.map { prefs ->
        prefs[darkModeKey] ?: true
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.neoSettingsDataStore.edit { prefs ->
            prefs[darkModeKey] = enabled
        }
    }
}
