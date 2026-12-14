package com.dialpay.shell.settings

import com.dialpay.shell.AppThemeMode
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsViewModelTest {

    @Test
    fun setPreferredSubscription_updates_state() {
        val repo = FakeSettingsRepository()
        val vm = SettingsViewModel(repo)

        vm.setPreferredSubscription(2)

        assertEquals(2, vm.uiState.value.preferredSubscriptionId)
    }

    @Test
    fun setAppLockEnabled_updates_state() {
        val repo = FakeSettingsRepository()
        val vm = SettingsViewModel(repo)

        vm.setAppLockEnabled(true)

        assertEquals(true, vm.uiState.value.appLockEnabled)
    }

    private class FakeSettingsRepository : SettingsRepository {
        private var theme = AppThemeMode.System
        private var appLock = false
        private var preferredSub: Int? = null

        override fun loadThemeMode(): AppThemeMode = theme

        override fun saveThemeMode(mode: AppThemeMode) {
            theme = mode
        }

        override fun isAppLockEnabled(): Boolean = appLock

        override fun saveAppLockEnabled(enabled: Boolean) {
            appLock = enabled
        }

        override fun loadPreferredSubscriptionId(): Int? = preferredSub

        override fun savePreferredSubscriptionId(subscriptionId: Int?) {
            preferredSub = subscriptionId
        }
    }
}

