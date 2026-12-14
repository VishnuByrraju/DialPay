package com.dialpay.shell.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderScheduler.ACTION_REMINDER) return

        val reminderId = intent.getLongExtra(ReminderScheduler.EXTRA_REMINDER_ID, -1L)
        if (reminderId <= 0L) return

        val recipientValue = intent.getStringExtra(ReminderScheduler.EXTRA_RECIPIENT_VALUE).orEmpty()
        val recipientLabel = intent.getStringExtra(ReminderScheduler.EXTRA_RECIPIENT_LABEL).orEmpty()
        val note = intent.getStringExtra(ReminderScheduler.EXTRA_NOTE).orEmpty()
        val repeatDays = intent.getIntExtra(ReminderScheduler.EXTRA_REPEAT_DAYS, 0).coerceAtLeast(0)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(context)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(ReminderPlanner.buildReminderTitle(recipientLabel))
            .setContentText(ReminderPlanner.buildReminderBody(recipientLabel, note))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(reminderId.toInt(), notification)

        val store = ReminderStore(context)
        store.deactivateById(reminderId)

        if (repeatDays > 0 && recipientValue.isNotBlank()) {
            val nextReminder = store.schedule(
                recipientValue = recipientValue,
                recipientLabel = recipientLabel,
                note = note,
                triggerAtMs = ReminderPlanner.nextRepeatTrigger(repeatDays),
                repeatIntervalDays = repeatDays,
            )
            ReminderScheduler(context).schedule(nextReminder)
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Payment reminders",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Local reminders for pending or recurring payments"
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "dialpay_payment_reminders"
    }
}

