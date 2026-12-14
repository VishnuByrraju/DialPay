package com.dialpay.shell.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.dialpay.shell.AppThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

data class SettingsUiState(
    val themeMode: AppThemeMode,
    val appLockEnabled: Boolean,
    val preferredSubscriptionId: Int?,
)

class SettingsViewModel(
    private val repository: SettingsRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        SettingsUiState(
            themeMode = repository.loadThemeMode(),
            appLockEnabled = repository.isAppLockEnabled(),
            preferredSubscriptionId = repository.loadPreferredSubscriptionId(),
        )
    )
    val uiState: StateFlow<SettingsUiState> = _uiState

    fun setThemeMode(mode: AppThemeMode) {
        repository.saveThemeMode(mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        repository.saveAppLockEnabled(enabled)
        _uiState.update { it.copy(appLockEnabled = enabled) }
    }

    fun toggleAppLock() {
        setAppLockEnabled(!_uiState.value.appLockEnabled)
    }

    fun setPreferredSubscription(id: Int?) {
        repository.savePreferredSubscriptionId(id)
        _uiState.update { it.copy(preferredSubscriptionId = id) }
    }

    class Factory(
        private val repository: SettingsRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
                return SettingsViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

