package com.dialpay.shell.settings

import com.dialpay.shell.AppThemeMode
import com.dialpay.shell.SettingsStore

interface SettingsRepository {
    fun loadThemeMode(): AppThemeMode
    fun saveThemeMode(mode: AppThemeMode)

    fun isAppLockEnabled(): Boolean
    fun saveAppLockEnabled(enabled: Boolean)

    fun loadPreferredSubscriptionId(): Int?
    fun savePreferredSubscriptionId(subscriptionId: Int?)
}

class LocalSettingsRepository(
    private val settingsStore: SettingsStore,
) : SettingsRepository {
    override fun loadThemeMode(): AppThemeMode = settingsStore.loadThemeMode()

    override fun saveThemeMode(mode: AppThemeMode) {
        settingsStore.saveThemeMode(mode)
    }

    override fun isAppLockEnabled(): Boolean = settingsStore.isAppLockEnabled()

    override fun saveAppLockEnabled(enabled: Boolean) {
        settingsStore.saveAppLockEnabled(enabled)
    }

    override fun loadPreferredSubscriptionId(): Int? = settingsStore.loadPreferredSubscriptionId()

    override fun savePreferredSubscriptionId(subscriptionId: Int?) {
        settingsStore.savePreferredSubscriptionId(subscriptionId)
    }
}

