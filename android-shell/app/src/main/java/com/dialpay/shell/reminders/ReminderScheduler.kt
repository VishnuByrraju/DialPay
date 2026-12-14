package com.dialpay.shell.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

class ReminderScheduler(
    private val context: Context,
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun schedule(reminder: PaymentReminder) {
        alarmManager.setExactAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            reminder.triggerAtMs,
            buildIntent(reminder),
        )
    }

    fun cancel(reminderId: Long) {
        alarmManager.cancel(buildIntent(reminderId))
    }

    private fun buildIntent(reminder: PaymentReminder): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_REMINDER
            putExtra(EXTRA_REMINDER_ID, reminder.id)
            putExtra(EXTRA_RECIPIENT_VALUE, reminder.recipientValue)
            putExtra(EXTRA_RECIPIENT_LABEL, reminder.recipientLabel)
            putExtra(EXTRA_NOTE, reminder.note)
            putExtra(EXTRA_REPEAT_DAYS, reminder.repeatIntervalDays)
        }
        return PendingIntent.getBroadcast(
            context,
            reminder.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildIntent(reminderId: Long): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_REMINDER
            putExtra(EXTRA_REMINDER_ID, reminderId)
        }
        return PendingIntent.getBroadcast(
            context,
            reminderId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_REMINDER = "com.dialpay.shell.ACTION_PAYMENT_REMINDER"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_RECIPIENT_VALUE = "extra_recipient_value"
        const val EXTRA_RECIPIENT_LABEL = "extra_recipient_label"
        const val EXTRA_NOTE = "extra_note"
        const val EXTRA_REPEAT_DAYS = "extra_repeat_days"
    }
}

