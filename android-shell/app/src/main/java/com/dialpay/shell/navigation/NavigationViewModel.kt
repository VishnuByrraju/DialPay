package com.dialpay.shell.navigation

import androidx.lifecycle.ViewModel
import com.dialpay.shell.DialPayScreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

data class NavigationUiState(
    val screen: DialPayScreen = DialPayScreen.Home,
)

class NavigationViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(NavigationUiState())
    val uiState: StateFlow<NavigationUiState> = _uiState

    fun navigate(screen: DialPayScreen) {
        _uiState.update { it.copy(screen = screen) }
    }
}

