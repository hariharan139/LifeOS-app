package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.lifeOSDataStore: DataStore<Preferences> by preferencesDataStore(name = "lifeos_prefs")

data class LocalAppPreferences(
    val themeMode: String = "SYSTEM",
    val currency: String = "INR",
    val biometricVaultLock: Boolean = false,
    val aiHistoryEnabled: Boolean = true,
    val lastSyncMillis: Long = 0L
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CURRENCY = stringPreferencesKey("currency")
        val BIOMETRIC_VAULT_LOCK = booleanPreferencesKey("biometric_vault_lock")
        val AI_HISTORY_ENABLED = booleanPreferencesKey("ai_history_enabled")
        val LAST_SYNC_MILLIS = longPreferencesKey("last_sync_millis")
    }

    val preferences: Flow<LocalAppPreferences> = context.lifeOSDataStore.data.map { prefs ->
        LocalAppPreferences(
            themeMode = prefs[Keys.THEME_MODE] ?: "SYSTEM",
            currency = prefs[Keys.CURRENCY] ?: "INR",
            biometricVaultLock = prefs[Keys.BIOMETRIC_VAULT_LOCK] ?: false,
            aiHistoryEnabled = prefs[Keys.AI_HISTORY_ENABLED] ?: true,
            lastSyncMillis = prefs[Keys.LAST_SYNC_MILLIS] ?: 0L
        )
    }

    suspend fun setThemeMode(mode: String) {
        context.lifeOSDataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setCurrency(currency: String) {
        context.lifeOSDataStore.edit { it[Keys.CURRENCY] = currency }
    }

    suspend fun setBiometricVaultLock(enabled: Boolean) {
        context.lifeOSDataStore.edit { it[Keys.BIOMETRIC_VAULT_LOCK] = enabled }
    }

    suspend fun setAiHistoryEnabled(enabled: Boolean) {
        context.lifeOSDataStore.edit { it[Keys.AI_HISTORY_ENABLED] = enabled }
    }

    suspend fun setLastSyncMillis(millis: Long) {
        context.lifeOSDataStore.edit { it[Keys.LAST_SYNC_MILLIS] = millis }
    }
}
