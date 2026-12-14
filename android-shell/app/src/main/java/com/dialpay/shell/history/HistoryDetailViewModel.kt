package com.dialpay.shell.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.dialpay.shell.HistoryAuditEvent
import com.dialpay.shell.HistoryAuditType
import com.dialpay.shell.HistoryEntry
import com.dialpay.shell.TransactionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

data class HistoryDetailUiState(
    val selectedHistoryId: Long? = null,
    val entry: HistoryEntry? = null,
    val auditEvents: List<HistoryAuditEvent> = emptyList(),
    val noteInput: String = "",
)

class HistoryDetailViewModel(
    private val repository: HistoryRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(HistoryDetailUiState())
    val uiState: StateFlow<HistoryDetailUiState> = _uiState

    fun open(historyId: Long) {
        _uiState.update {
            it.copy(
                selectedHistoryId = historyId,
                entry = repository.findById(historyId),
                auditEvents = repository.listAuditEvents(historyId),
            )
        }
    }

    fun refresh() {
        val selected = _uiState.value.selectedHistoryId ?: return
        _uiState.update {
            it.copy(
                entry = repository.findById(selected),
                auditEvents = repository.listAuditEvents(selected),
            )
        }
    }

    fun setNoteInput(value: String) {
        _uiState.update { it.copy(noteInput = value) }
    }

    fun addNote(): String {
        val current = _uiState.value
        val historyId = current.selectedHistoryId ?: return "No history selected"
        val note = current.noteInput.trim()
        if (note.isBlank()) return "Add a note before saving"

        repository.addAuditEvent(
            historyId = historyId,
            type = HistoryAuditType.Note,
            message = note,
        )
        _uiState.update { it.copy(noteInput = "") }
        refresh()
        return "Audit note saved"
    }

    fun recordRetryPrefill() {
        val historyId = _uiState.value.selectedHistoryId ?: return
        repository.addAuditEvent(
            historyId = historyId,
            type = HistoryAuditType.RetryPrefill,
            message = "Opened retry prefill",
        )
        refresh()
    }

    fun reconcile(state: TransactionState): String {
        val historyId = _uiState.value.selectedHistoryId ?: return "No history selected"
        val label = when (state) {
            TransactionState.Confirmed -> "Manually marked confirmed"
            TransactionState.Failed -> "Manually marked failed"
            TransactionState.Pending -> "Manually marked pending"
            TransactionState.Attempted -> "Manually marked attempted"
            TransactionState.Unknown -> "Manually marked unknown"
        }
        repository.updateState(historyId, state, label)
        repository.addAuditEvent(
            historyId = historyId,
            type = HistoryAuditType.Reconciled,
            message = label,
        )
        refresh()
        return label
    }

    fun receiptPreviewLines(): List<String> {
        val entry = _uiState.value.entry ?: return listOf("No history selected")
        return listOf(
            "DialPay Receipt Preview",
            "Transaction ID: ${entry.id}",
            "Recipient: ${entry.recipient}",
            "Amount Paise: ${entry.amountPaise}",
            "State: ${entry.state.name}",
            "Status: ${entry.statusText}",
            "SIM: ${entry.simLabel}",
            "Completed At Ms: ${entry.completedAtMs}",
            "Response Summary: ${entry.responseSummary}",
        )
    }

    class Factory(
        private val repository: HistoryRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(HistoryDetailViewModel::class.java)) {
                return HistoryDetailViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

