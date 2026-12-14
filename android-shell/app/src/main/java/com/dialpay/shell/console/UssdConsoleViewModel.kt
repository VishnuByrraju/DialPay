package com.dialpay.shell.console

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

data class UssdConsoleEntry(
    val id: Long,
    val request: String,
    val response: String,
    val success: Boolean,
    val atMs: Long,
)

data class UssdConsoleUiState(
    val requestInput: String = "*99#",
    val entries: List<UssdConsoleEntry> = emptyList(),
    val isSending: Boolean = false,
    val statusMessage: String = "Ready",
)

/** Sends one USSD request through the SIM, entirely inside the app. */
fun interface UssdRequestSender {
    suspend fun send(request: String, subscriptionId: Int?): Result<String>
}

object UssdCodeValidator {
    fun validate(code: String): String? {
        val clean = code.trim()
        if (clean.isEmpty()) return "Enter a USSD code"
        if (!clean.startsWith("*") && !clean.startsWith("#")) {
            return "USSD codes start with * or #"
        }
        if (!clean.endsWith("#")) return "USSD codes end with #"
        if (clean.length > MAX_LENGTH) return "USSD code is too long"
        if (clean.any { !it.isDigit() && it != '*' && it != '#' }) {
            return "USSD codes can contain only digits, * and #"
        }
        return null
    }

    const val MAX_LENGTH: Int = 32
}

class UssdConsoleViewModel(
    private val sender: UssdRequestSender,
) : ViewModel() {
    private val _uiState = MutableStateFlow(UssdConsoleUiState())
    val uiState: StateFlow<UssdConsoleUiState> = _uiState

    private var nextEntryId = 1L

    fun setRequestInput(value: String) {
        _uiState.update { it.copy(requestInput = value) }
    }

    suspend fun send(
        subscriptionId: Int?,
        nowMs: Long = System.currentTimeMillis(),
    ): String {
        val state = _uiState.value
        val code = state.requestInput.trim()
        val error = UssdCodeValidator.validate(code)
        if (error != null) {
            _uiState.update { it.copy(statusMessage = error) }
            return error
        }

        _uiState.update { it.copy(isSending = true, statusMessage = "Sending $code") }
        val result = sender.send(code, subscriptionId)
        val entry = result.fold(
            onSuccess = { response ->
                UssdConsoleEntry(
                    id = nextEntryId++,
                    request = code,
                    response = response.ifBlank { "(empty response)" },
                    success = true,
                    atMs = nowMs,
                )
            },
            onFailure = { failure ->
                UssdConsoleEntry(
                    id = nextEntryId++,
                    request = code,
                    response = failure.message ?: "USSD request failed",
                    success = false,
                    atMs = nowMs,
                )
            },
        )

        _uiState.update {
            it.copy(
                isSending = false,
                entries = (listOf(entry) + it.entries).take(MAX_ENTRIES),
                statusMessage = if (entry.success) {
                    "Response received for $code"
                } else {
                    "Request failed: ${entry.response}"
                },
            )
        }
        return _uiState.value.statusMessage
    }

    fun clearHistory() {
        _uiState.update { it.copy(entries = emptyList(), statusMessage = "Console cleared") }
    }

    class Factory(
        private val sender: UssdRequestSender,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(UssdConsoleViewModel::class.java)) {
                return UssdConsoleViewModel(sender) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }

    companion object {
        const val MAX_ENTRIES: Int = 50
    }
}
