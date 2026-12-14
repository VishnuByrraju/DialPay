package com.dialpay.shell.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

data class HistoryUiState(
    val query: String = "",
    val selectedHistoryId: Long? = null,
)

class HistoryViewModel(
    private val repository: HistoryRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState

    fun setQuery(query: String) {
        _uiState.update { it.copy(query = query) }
    }

    fun selectHistory(id: Long?) {
        _uiState.update { it.copy(selectedHistoryId = id) }
    }

    fun exportPreviewLines(limit: Int = 40): List<String> {
        return repository.exportCsv().lines().take(limit)
    }

    class Factory(
        private val repository: HistoryRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(HistoryViewModel::class.java)) {
                return HistoryViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

