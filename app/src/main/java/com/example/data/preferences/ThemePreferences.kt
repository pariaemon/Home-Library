package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.libraryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sanchaita_preferences"
)

class ThemePreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_LOCATION = stringPreferencesKey("default_location")
        val LAST_IMPORT_SUMMARY = stringPreferencesKey("last_import_summary")
        val LAST_BACKUP_TIMESTAMP = stringPreferencesKey("last_backup_timestamp")
    }

    val themeMode: Flow<ThemeMode> = context.libraryDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
        runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.DARK)
    }

    val defaultLocation: Flow<String> = context.libraryDataStore.data.map { prefs ->
        prefs[Keys.DEFAULT_LOCATION] ?: "Main Library"
    }

    val lastImportSummary: Flow<String> = context.libraryDataStore.data.map { prefs ->
        prefs[Keys.LAST_IMPORT_SUMMARY] ?: ""
    }

    val lastBackupTimestamp: Flow<String> = context.libraryDataStore.data.map { prefs ->
        prefs[Keys.LAST_BACKUP_TIMESTAMP] ?: ""
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.libraryDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setDefaultLocation(location: String) {
        context.libraryDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_LOCATION] = location.trim()
        }
    }

    suspend fun setLastImportSummary(summary: String) {
        context.libraryDataStore.edit { prefs ->
            prefs[Keys.LAST_IMPORT_SUMMARY] = summary
        }
    }

    suspend fun setLastBackupTimestamp(timestamp: String) {
        context.libraryDataStore.edit { prefs ->
            prefs[Keys.LAST_BACKUP_TIMESTAMP] = timestamp
        }
    }
}
