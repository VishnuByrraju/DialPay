package com.dialpay.shell.reminders

import android.content.Context
import com.dialpay.shell.DialPayDatabase
import com.dialpay.shell.ScheduledReminderEntity
import kotlinx.coroutines.runBlocking

data class PaymentReminder(
    val id: Long = 0,
    val recipientValue: String,
    val recipientLabel: String,
    val note: String,
    val triggerAtMs: Long,
    val repeatIntervalDays: Int,
    val createdAtMs: Long,
    val active: Boolean,
)

class ReminderStore(context: Context) {
    private val dao = DialPayDatabase.get(context).reminderDao()

    fun listActive(): List<PaymentReminder> {
        return runBlocking {
            dao.listActive().map { it.toModel() }
        }
    }

    fun findActiveByRecipient(recipientValue: String): PaymentReminder? {
        return runBlocking {
            dao.findActiveByRecipient(recipientValue.trim())?.toModel()
        }
    }

    fun schedule(
        recipientValue: String,
        recipientLabel: String,
        note: String,
        triggerAtMs: Long,
        repeatIntervalDays: Int = 0,
    ): PaymentReminder {
        val now = System.currentTimeMillis()
        val cleanValue = recipientValue.trim()
        val cleanLabel = recipientLabel.trim().ifEmpty { cleanValue }
        val cleanNote = note.trim()
        val safeTrigger = if (triggerAtMs > now) triggerAtMs else now + 60_000L

        return runBlocking {
            dao.deactivateByRecipient(cleanValue)
            val id = dao.insert(
                ScheduledReminderEntity(
                    recipientValue = cleanValue,
                    recipientLabel = cleanLabel,
                    note = cleanNote,
                    triggerAtMs = safeTrigger,
                    repeatIntervalDays = repeatIntervalDays.coerceAtLeast(0),
                    createdAtMs = now,
                    active = true,
                )
            )
            PaymentReminder(
                id = id,
                recipientValue = cleanValue,
                recipientLabel = cleanLabel,
                note = cleanNote,
                triggerAtMs = safeTrigger,
                repeatIntervalDays = repeatIntervalDays.coerceAtLeast(0),
                createdAtMs = now,
                active = true,
            )
        }
    }

    fun deactivateByRecipient(recipientValue: String) {
        runBlocking {
            dao.deactivateByRecipient(recipientValue.trim())
        }
    }

    fun deactivateById(id: Long) {
        runBlocking {
            dao.deactivateById(id)
        }
    }

    fun clear() {
        runBlocking {
            dao.clear()
        }
    }

    private fun ScheduledReminderEntity.toModel(): PaymentReminder {
        return PaymentReminder(
            id = id,
            recipientValue = recipientValue,
            recipientLabel = recipientLabel,
            note = note,
            triggerAtMs = triggerAtMs,
            repeatIntervalDays = repeatIntervalDays,
            createdAtMs = createdAtMs,
            active = active,
        )
    }
}

