package com.dialpay.shell.recipients

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.dialpay.shell.SavedRecipient
import com.dialpay.shell.reminders.PaymentReminder
import com.dialpay.shell.reminders.ReminderPlanner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

data class RecipientUiState(
    val recipients: List<SavedRecipient> = emptyList(),
    val activeReminders: List<PaymentReminder> = emptyList(),
    val nicknameInput: String = "",
    val reminderNoteInput: String = "",
)

class RecipientViewModel(
    private val repository: RecipientRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(RecipientUiState())
    val uiState: StateFlow<RecipientUiState> = _uiState

    init {
        refresh()
    }

    fun refresh() {
        _uiState.update {
            it.copy(
                recipients = repository.listRecipients(),
                activeReminders = repository.listReminders(),
            )
        }
    }

    fun setNicknameInput(value: String) {
        _uiState.update { it.copy(nicknameInput = value) }
    }

    fun setReminderNoteInput(value: String) {
        _uiState.update { it.copy(reminderNoteInput = value) }
    }

    fun saveCurrentRecipient(recipientValue: String): String {
        val cleanValue = recipientValue.trim()
        if (cleanValue.isBlank()) return "Enter recipient value to save"

        repository.saveRecipient(cleanValue, _uiState.value.nicknameInput)
        _uiState.update { it.copy(nicknameInput = "") }
        refresh()
        return "Recipient saved"
    }

    fun useRecipient(recipient: SavedRecipient) {
        repository.touch(recipient.value)
        refresh()
    }

    fun toggleFavorite(recipient: SavedRecipient) {
        repository.toggleFavorite(recipient.value)
        refresh()
    }

    fun delete(recipient: SavedRecipient) {
        repository.deleteRecipient(recipient.value)
        refresh()
    }

    fun scheduleReminder(recipient: SavedRecipient, days: Int, repeatDays: Int = 0): String {
        val reminder = repository.scheduleReminder(
            recipient = recipient,
            days = days,
            note = _uiState.value.reminderNoteInput,
            repeatDays = repeatDays,
        )
        refresh()
        return "Reminder set for ${ReminderPlanner.formatDaysLabel(days)} (${formatDue(reminder.triggerAtMs)}), ${ReminderPlanner.formatRepeatLabel(reminder.repeatIntervalDays)}"
    }

    fun cancelReminder(recipient: SavedRecipient): String {
        repository.cancelReminder(recipient.value)
        refresh()
        return "Reminder canceled"
    }

    fun clearAll() {
        repository.clearReminders()
        repository.clearRecipients()
        _uiState.update { it.copy(nicknameInput = "", reminderNoteInput = "") }
        refresh()
    }

    private fun formatDue(triggerAtMs: Long): String {
        val now = System.currentTimeMillis()
        val deltaMs = (triggerAtMs - now).coerceAtLeast(0L)
        val hours = (deltaMs / (60L * 60L * 1000L)).coerceAtLeast(1L)
        return "~${hours}h"
    }

    class Factory(
        private val repository: RecipientRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(RecipientViewModel::class.java)) {
                return RecipientViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

