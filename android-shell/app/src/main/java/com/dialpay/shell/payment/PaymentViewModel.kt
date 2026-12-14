package com.dialpay.shell.payment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

data class PaymentUiState(
    val isProcessing: Boolean = false,
    val message: String = "Ready",
    val trace: List<String> = emptyList(),
)

class PaymentViewModel(
    private val ussdRepository: UssdSessionRepository,
    private val flowRunner: PaymentFlowRunner,
) : ViewModel() {
    private val _uiState = MutableStateFlow(PaymentUiState())
    val uiState: StateFlow<PaymentUiState> = _uiState

    fun canAttemptUssd(): Boolean = ussdRepository.canAttemptUssd()

    fun setProcessing(message: String = "Processing USSD flow...") {
        _uiState.update { it.copy(isProcessing = true, message = message) }
    }

    suspend fun runSendMoney(draft: PaymentDraft): UssdRunResult {
        _uiState.update { it.copy(isProcessing = true, message = "Processing USSD flow...") }
        val result = flowRunner.runSendMoneyFlow(draft)
        _uiState.update {
            it.copy(
                isProcessing = false,
                message = result.message,
                trace = result.trace,
            )
        }
        return result
    }

    suspend fun runQuickAction(
        title: String,
        requestCode: String,
        subscriptionId: Int?,
    ): UssdRunResult {
        _uiState.update { it.copy(isProcessing = true, message = "Dialing $requestCode") }
        val result = flowRunner.runQuickAction(title, requestCode, subscriptionId)
        _uiState.update {
            it.copy(
                isProcessing = false,
                message = result.message,
                trace = result.trace,
            )
        }
        return result
    }

    class Factory(
        private val ussdRepository: UssdSessionRepository,
        private val flowRunner: PaymentFlowRunner,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(PaymentViewModel::class.java)) {
                return PaymentViewModel(ussdRepository, flowRunner) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

