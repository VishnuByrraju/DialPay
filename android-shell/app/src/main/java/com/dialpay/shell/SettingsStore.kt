package com.dialpay.shell

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking

class SettingsStore(context: Context) {
    private val appContext = context.applicationContext

    fun loadThemeMode(): AppThemeMode {
        val raw = runBlocking {
            appContext.dataStore.data.map { prefs ->
                prefs[KEY_THEME_MODE] ?: AppThemeMode.System.name
            }.first()
        }
        return runCatching { AppThemeMode.valueOf(raw) }
            .getOrElse { AppThemeMode.System }
    }

    fun saveThemeMode(mode: AppThemeMode) {
        runBlocking {
            appContext.dataStore.edit { prefs ->
                prefs[KEY_THEME_MODE] = mode.name
            }
        }
    }

    fun loadDefaultMethod(): String {
        return runBlocking {
            appContext.dataStore.data.map { prefs ->
                prefs[KEY_DEFAULT_METHOD] ?: "UpiId"
            }.first()
        }
    }

    fun saveDefaultMethod(method: String) {
        runBlocking {
            appContext.dataStore.edit { prefs ->
                prefs[KEY_DEFAULT_METHOD] = method
            }
        }
    }

    fun loadPreferredSubscriptionId(): Int? {
        return runBlocking {
            appContext.dataStore.data.map { prefs ->
                val value = prefs[KEY_PREFERRED_SUBSCRIPTION_ID] ?: -1
                if (value >= 0) value else null
            }.first()
        }
    }

    fun savePreferredSubscriptionId(subscriptionId: Int?) {
        runBlocking {
            appContext.dataStore.edit { prefs ->
                prefs[KEY_PREFERRED_SUBSCRIPTION_ID] = subscriptionId ?: -1
            }
        }
    }

    fun isAppLockEnabled(): Boolean {
        return runBlocking {
            appContext.dataStore.data.map { prefs ->
                prefs[KEY_APP_LOCK_ENABLED] ?: false
            }.first()
        }
    }

    fun saveAppLockEnabled(enabled: Boolean) {
        runBlocking {
            appContext.dataStore.edit { prefs ->
                prefs[KEY_APP_LOCK_ENABLED] = enabled
            }
        }
    }

    fun isHistoryMigrated(): Boolean {
        return runBlocking {
            appContext.dataStore.data.map { prefs ->
                prefs[KEY_HISTORY_MIGRATED] ?: false
            }.first()
        }
    }

    fun markHistoryMigrated() {
        runBlocking {
            appContext.dataStore.edit { prefs ->
                prefs[KEY_HISTORY_MIGRATED] = true
            }
        }
    }

    fun isRecipientsMigrated(): Boolean {
        return runBlocking {
            appContext.dataStore.data.map { prefs ->
                prefs[KEY_RECIPIENTS_MIGRATED] ?: false
            }.first()
        }
    }

    fun markRecipientsMigrated() {
        runBlocking {
            appContext.dataStore.edit { prefs ->
                prefs[KEY_RECIPIENTS_MIGRATED] = true
            }
        }
    }

    companion object {
        private val Context.dataStore by preferencesDataStore(name = "dialpay_settings")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_DEFAULT_METHOD = stringPreferencesKey("default_method")
        private val KEY_PREFERRED_SUBSCRIPTION_ID = intPreferencesKey("preferred_subscription_id")
        private val KEY_APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        private val KEY_HISTORY_MIGRATED = booleanPreferencesKey("history_migrated")
        private val KEY_RECIPIENTS_MIGRATED = booleanPreferencesKey("recipients_migrated")
    }
}

