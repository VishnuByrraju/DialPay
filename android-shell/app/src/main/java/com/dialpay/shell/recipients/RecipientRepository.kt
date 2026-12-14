package com.dialpay.shell.recipients

import com.dialpay.shell.RecipientStore
import com.dialpay.shell.SavedRecipient
import com.dialpay.shell.reminders.PaymentReminder
import com.dialpay.shell.reminders.ReminderPlanner
import com.dialpay.shell.reminders.ReminderScheduler
import com.dialpay.shell.reminders.ReminderStore

interface RecipientRepository {
    fun listRecipients(): List<SavedRecipient>
    fun saveRecipient(value: String, nickname: String, category: String, tags: List<String>)
    fun toggleFavorite(value: String)
    fun deleteRecipient(value: String)
    fun touch(value: String)
    fun clearRecipients()

    fun listReminders(): List<PaymentReminder>
    fun scheduleReminder(
        recipient: SavedRecipient,
        days: Int,
        note: String,
        repeatDays: Int,
    ): PaymentReminder
    fun cancelReminder(recipientValue: String)
    fun clearReminders()
}

class LocalRecipientRepository(
    private val recipientStore: RecipientStore,
    private val reminderStore: ReminderStore,
    private val reminderScheduler: ReminderScheduler,
) : RecipientRepository {
    override fun listRecipients(): List<SavedRecipient> = recipientStore.load()

    override fun saveRecipient(value: String, nickname: String, category: String, tags: List<String>) {
        recipientStore.upsert(
            value = value,
            nickname = nickname,
            category = category,
            tags = tags,
        )
    }

    override fun toggleFavorite(value: String) {
        recipientStore.toggleFavorite(value)
    }

    override fun deleteRecipient(value: String) {
        cancelReminder(value)
        recipientStore.delete(value)
    }

    override fun touch(value: String) {
        recipientStore.touch(value)
    }

    override fun clearRecipients() {
        recipientStore.clear()
    }

    override fun listReminders(): List<PaymentReminder> = reminderStore.listActive()

    override fun scheduleReminder(
        recipient: SavedRecipient,
        days: Int,
        note: String,
        repeatDays: Int,
    ): PaymentReminder {
        val existing = reminderStore.findActiveByRecipient(recipient.value)
        if (existing != null) {
            reminderScheduler.cancel(existing.id)
            reminderStore.deactivateById(existing.id)
        }

        val reminder = reminderStore.schedule(
            recipientValue = recipient.value,
            recipientLabel = if (recipient.nickname.isNotBlank()) recipient.nickname else recipient.value,
            note = note,
            triggerAtMs = ReminderPlanner.triggerAfterDays(days),
            repeatIntervalDays = repeatDays,
        )
        reminderScheduler.schedule(reminder)
        return reminder
    }

    override fun cancelReminder(recipientValue: String) {
        val existing = reminderStore.findActiveByRecipient(recipientValue)
        if (existing != null) {
            reminderScheduler.cancel(existing.id)
            reminderStore.deactivateById(existing.id)
        }
    }

    override fun clearReminders() {
        reminderStore.listActive().forEach { reminderScheduler.cancel(it.id) }
        reminderStore.clear()
    }
}

