package com.dialpay.shell

import android.content.Context

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadThemeMode(): AppThemeMode {
        val raw = prefs.getString(KEY_THEME_MODE, AppThemeMode.System.name)
        return runCatching { AppThemeMode.valueOf(raw ?: AppThemeMode.System.name) }
            .getOrElse { AppThemeMode.System }
    }

    fun saveThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun loadDefaultMethod(): String {
        return prefs.getString(KEY_DEFAULT_METHOD, "UpiId") ?: "UpiId"
    }

    fun saveDefaultMethod(method: String) {
        prefs.edit().putString(KEY_DEFAULT_METHOD, method).apply()
    }

    companion object {
        private const val PREFS_NAME = "dialpay_settings"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DEFAULT_METHOD = "default_method"
    }
}

