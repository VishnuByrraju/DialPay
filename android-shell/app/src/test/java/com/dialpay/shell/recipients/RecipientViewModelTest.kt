package com.dialpay.shell.recipients

import com.dialpay.shell.SavedRecipient
import com.dialpay.shell.reminders.PaymentReminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipientViewModelTest {

    @Test
    fun saveCurrentRecipient_requires_non_blank_value() {
        val repo = FakeRecipientRepository()
        val vm = RecipientViewModel(repo)

        val message = vm.saveCurrentRecipient("   ")
        assertEquals("Enter recipient value to save", message)
    }

    @Test
    fun scheduleReminder_adds_active_reminder() {
        val repo = FakeRecipientRepository()
        val vm = RecipientViewModel(repo)
        val target = repo.recipients.first()

        vm.setReminderNoteInput("Pay electricity")
        val message = vm.scheduleReminder(target, 3, repeatDays = 7)

        assertTrue(message.contains("Reminder set"))
        assertTrue(message.contains("Repeats"))
        assertEquals(1, vm.uiState.value.activeReminders.size)
    }

    @Test
    fun cancelReminder_removes_existing_reminder() {
        val repo = FakeRecipientRepository()
        val vm = RecipientViewModel(repo)
        val target = repo.recipients.first()
        vm.scheduleReminder(target, 1, repeatDays = 0)

        val message = vm.cancelReminder(target)

        assertEquals("Reminder canceled", message)
        assertTrue(vm.uiState.value.activeReminders.isEmpty())
    }

    @Test
    fun filteredRecipients_applies_category_and_tag_filters() {
        val repo = FakeRecipientRepository()
        repo.recipients += SavedRecipient(
            value = "gym-owner@upi",
            nickname = "Gym Owner",
            favorite = false,
            lastUsedMs = 120L,
            category = "Fitness",
            tags = listOf("trainer", "monthly"),
        )
        val vm = RecipientViewModel(repo)

        vm.setCategoryFilter("fit")
        vm.setTagFilter("trainer")
        val filtered = vm.filteredRecipients()

        assertEquals(1, filtered.size)
        assertEquals("gym-owner@upi", filtered.first().value)
    }

    private class FakeRecipientRepository : RecipientRepository {
        val recipients = mutableListOf(
            SavedRecipient(
                value = "alice@upi",
                nickname = "Alice",
                favorite = true,
                lastUsedMs = 100L,
            )
        )

        private val reminders = mutableListOf<PaymentReminder>()
        private var nextReminderId = 1L

        override fun listRecipients(): List<SavedRecipient> = recipients.toList()

        override fun saveRecipient(value: String, nickname: String, category: String, tags: List<String>) {
            recipients += SavedRecipient(
                value = value,
                nickname = nickname,
                favorite = false,
                lastUsedMs = 200L,
                category = category,
                tags = tags,
            )
        }

        override fun toggleFavorite(value: String) {
            val index = recipients.indexOfFirst { it.value.equals(value, ignoreCase = true) }
            if (index >= 0) {
                recipients[index] = recipients[index].copy(favorite = !recipients[index].favorite)
            }
        }

        override fun deleteRecipient(value: String) {
            recipients.removeAll { it.value.equals(value, ignoreCase = true) }
            reminders.removeAll { it.recipientValue.equals(value, ignoreCase = true) }
        }

        override fun touch(value: String) {
        }

        override fun clearRecipients() {
            recipients.clear()
        }

        override fun listReminders(): List<PaymentReminder> = reminders.toList()

        override fun scheduleReminder(
            recipient: SavedRecipient,
            days: Int,
            note: String,
            repeatDays: Int,
        ): PaymentReminder {
            reminders.removeAll { it.recipientValue.equals(recipient.value, ignoreCase = true) }
            val reminder = PaymentReminder(
                id = nextReminderId++,
                recipientValue = recipient.value,
                recipientLabel = if (recipient.nickname.isNotBlank()) recipient.nickname else recipient.value,
                note = note,
                triggerAtMs = 10_000L,
                repeatIntervalDays = repeatDays,
                createdAtMs = 1_000L,
                active = true,
            )
            reminders += reminder
            return reminder
        }

        override fun cancelReminder(recipientValue: String) {
            reminders.removeAll { it.recipientValue.equals(recipientValue, ignoreCase = true) }
        }

        override fun clearReminders() {
            reminders.clear()
        }
    }
}

