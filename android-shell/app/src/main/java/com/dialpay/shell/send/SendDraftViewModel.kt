package com.dialpay.shell.send

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.dialpay.shell.HistoryEntry
import com.dialpay.shell.InputValidation
import com.dialpay.shell.UpiQrParser
import com.dialpay.shell.payment.PaymentDraft
import com.dialpay.shell.payment.RecipientMethod
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

data class SendDraftUiState(
    val method: RecipientMethod,
    val recipient: String = "",
    val amount: String = "",
    val note: String = "",
    val pin: String = "",
    val qrPayload: String = "",
)

class SendDraftViewModel(
    private val repository: SendDraftRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        SendDraftUiState(method = repository.loadDefaultMethod())
    )
    val uiState: StateFlow<SendDraftUiState> = _uiState

    fun setMethod(method: RecipientMethod) {
        repository.saveDefaultMethod(method)
        _uiState.update { it.copy(method = method) }
    }

    fun setRecipient(value: String) {
        _uiState.update { it.copy(recipient = value) }
    }

    fun setAmount(value: String) {
        _uiState.update { it.copy(amount = value) }
    }

    fun setNote(value: String) {
        _uiState.update { it.copy(note = value) }
    }

    fun setPin(value: String) {
        _uiState.update { it.copy(pin = value) }
    }

    fun setQrPayload(value: String) {
        _uiState.update { it.copy(qrPayload = value) }
    }

    fun validateDraft(): String? {
        val state = _uiState.value
        val validationMethod = when (state.method) {
            RecipientMethod.MobileNumber -> InputValidation.RecipientMethod.MobileNumber
            RecipientMethod.UpiId -> InputValidation.RecipientMethod.UpiId
        }
        return InputValidation.validateDraft(
            recipient = state.recipient,
            amount = state.amount,
            pin = state.pin,
            method = validationMethod,
            note = state.note,
        )
    }

    fun buildPaymentDraft(subscriptionId: Int?): PaymentDraft {
        val state = _uiState.value
        return PaymentDraft(
            method = state.method,
            recipient = state.recipient,
            amount = state.amount,
            note = state.note,
            pin = state.pin,
            subscriptionId = subscriptionId,
        )
    }

    fun applyQrPayload(): Result<String> {
        val payload = _uiState.value.qrPayload
        return UpiQrParser.parse(payload).map { parsed ->
            repository.saveDefaultMethod(RecipientMethod.UpiId)
            _uiState.update {
                it.copy(
                    method = RecipientMethod.UpiId,
                    recipient = parsed.payeeAddress,
                    amount = if (parsed.amount.isNotEmpty()) parsed.amount else it.amount,
                    note = if (parsed.note.isNotEmpty()) parsed.note else it.note,
                )
            }
            if (parsed.payeeName.isNotEmpty()) {
                "QR parsed for ${parsed.payeeName}"
            } else {
                "QR parsed"
            }
        }
    }

    fun prefillRecipient(value: String) {
        val method = if (InputValidation.isVpa(value)) {
            RecipientMethod.UpiId
        } else {
            RecipientMethod.MobileNumber
        }
        repository.saveDefaultMethod(method)
        _uiState.update {
            it.copy(
                method = method,
                recipient = value,
            )
        }
    }

    fun prefillFromHistory(entry: HistoryEntry) {
        val method = if (InputValidation.isVpa(entry.recipient)) {
            RecipientMethod.UpiId
        } else {
            RecipientMethod.MobileNumber
        }
        repository.saveDefaultMethod(method)
        _uiState.update {
            it.copy(
                method = method,
                recipient = entry.recipient,
                amount = InputValidation.formatRupees(entry.amountPaise),
                note = "",
            )
        }
    }

    fun clearPin() {
        _uiState.update { it.copy(pin = "") }
    }

    class Factory(
        private val repository: SendDraftRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(SendDraftViewModel::class.java)) {
                return SendDraftViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

