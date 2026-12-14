package com.dialpay.shell.permissions

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

sealed interface PendingCallAction {
    data object SendMoney : PendingCallAction
    data class QuickUssd(
        val title: String,
        val code: String,
    ) : PendingCallAction
}

data class PendingReminderAction(
    val recipientValue: String,
    val days: Int,
    val repeatDays: Int,
)

data class PermissionUiState(
    val pendingCallAction: PendingCallAction? = null,
    val pendingReminderAction: PendingReminderAction? = null,
)

class PermissionViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(PermissionUiState())
    val uiState: StateFlow<PermissionUiState> = _uiState

    fun setPendingSendMoney() {
        _uiState.update { it.copy(pendingCallAction = PendingCallAction.SendMoney) }
    }

    fun setPendingQuickUssd(title: String, code: String) {
        _uiState.update {
            it.copy(
                pendingCallAction = PendingCallAction.QuickUssd(
                    title = title,
                    code = code,
                )
            )
        }
    }

    fun consumePendingCallAction(): PendingCallAction? {
        val action = _uiState.value.pendingCallAction
        _uiState.update { it.copy(pendingCallAction = null) }
        return action
    }

    fun setPendingReminder(recipientValue: String, days: Int, repeatDays: Int) {
        _uiState.update {
            it.copy(
                pendingReminderAction = PendingReminderAction(
                    recipientValue = recipientValue,
                    days = days,
                    repeatDays = repeatDays,
                )
            )
        }
    }

    fun consumePendingReminderAction(): PendingReminderAction? {
        val action = _uiState.value.pendingReminderAction
        _uiState.update { it.copy(pendingReminderAction = null) }
        return action
    }

    fun clearAll() {
        _uiState.value = PermissionUiState()
    }
}

