package com.dialpay.shell.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.dialpay.shell.HistoryEntry
import com.dialpay.shell.InputValidation
import com.dialpay.shell.TransactionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

data class HistoryUiState(
    val query: String = "",
    val selectedHistoryId: Long? = null,
    val filterState: TransactionState? = null,
    val minAmountInput: String = "",
    val maxAmountInput: String = "",
    val lookbackDays: Int? = null,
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

    fun setFilterState(state: TransactionState?) {
        _uiState.update { it.copy(filterState = state) }
    }

    fun setMinAmountInput(value: String) {
        _uiState.update { it.copy(minAmountInput = value) }
    }

    fun setMaxAmountInput(value: String) {
        _uiState.update { it.copy(maxAmountInput = value) }
    }

    fun setLookbackDays(days: Int?) {
        _uiState.update { it.copy(lookbackDays = days) }
    }

    fun clearFilters() {
        _uiState.update {
            it.copy(
                filterState = null,
                minAmountInput = "",
                maxAmountInput = "",
                lookbackDays = null,
            )
        }
    }

    fun filteredEntries(
        entries: List<HistoryEntry>,
        nowMs: Long = System.currentTimeMillis(),
    ): List<HistoryEntry> {
        val state = _uiState.value
        var result = entries

        val query = state.query.trim().lowercase()
        if (query.isNotBlank()) {
            result = result.filter { item ->
                item.recipient.lowercase().contains(query) ||
                    item.statusText.lowercase().contains(query) ||
                    item.simLabel.lowercase().contains(query) ||
                    item.responseSummary.lowercase().contains(query)
            }
        }

        val targetState = state.filterState
        if (targetState != null) {
            result = result.filter { it.state == targetState }
        }

        val lookbackDays = state.lookbackDays
        if (lookbackDays != null) {
            val cutoff = nowMs - lookbackDays.coerceAtLeast(0) * MILLIS_PER_DAY
            result = result.filter { it.completedAtMs >= cutoff }
        }

        val minAmountPaise = parseAmount(state.minAmountInput)
        if (minAmountPaise != null) {
            result = result.filter { it.amountPaise >= minAmountPaise }
        }

        val maxAmountPaise = parseAmount(state.maxAmountInput)
        if (maxAmountPaise != null) {
            result = result.filter { it.amountPaise <= maxAmountPaise }
        }

        return result
    }

    private fun parseAmount(input: String): Long? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        return InputValidation.amountToPaise(trimmed)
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

    companion object {
        private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L
    }
}

