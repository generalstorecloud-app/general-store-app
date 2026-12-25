package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "general_store_prefs")

data class UserPrefsState(
    val themeMode: String = "SYSTEM", // SYSTEM, LIGHT, DARK
    val language: String = "en", // en, ur, hi
    val currency: String = "PKR",
    val appLockEnabled: Boolean = false,
    val lastBackupAt: Long = 0L,
    val lastSyncAt: Long = 0L
)

class AppPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val CURRENCY = stringPreferencesKey("currency")
        val APP_LOCK = booleanPreferencesKey("app_lock_enabled")
        val LAST_BACKUP = longPreferencesKey("last_backup_at")
        val LAST_SYNC = longPreferencesKey("last_sync_at")
    }

    val prefsFlow: Flow<UserPrefsState> = context.dataStore.data.map { prefs ->
        UserPrefsState(
            themeMode = prefs[Keys.THEME_MODE] ?: "SYSTEM",
            language = prefs[Keys.LANGUAGE] ?: "en",
            currency = prefs[Keys.CURRENCY] ?: "PKR",
            appLockEnabled = prefs[Keys.APP_LOCK] ?: false,
            lastBackupAt = prefs[Keys.LAST_BACKUP] ?: 0L,
            lastSyncAt = prefs[Keys.LAST_SYNC] ?: 0L
        )
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setLanguage(lang: String) {
        context.dataStore.edit { it[Keys.LANGUAGE] = lang }
    }

    suspend fun setCurrency(currency: String) {
        context.dataStore.edit { it[Keys.CURRENCY] = currency }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.APP_LOCK] = enabled }
    }

    suspend fun setLastBackupAt(epochMillis: Long) {
        context.dataStore.edit { it[Keys.LAST_BACKUP] = epochMillis }
    }

    suspend fun setLastSyncAt(epochMillis: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNC] = epochMillis }
    }
}
