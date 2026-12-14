package com.dialpay.shell.bills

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
import com.dialpay.shell.InputValidation

class BillReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != BillReminderScheduler.ACTION_BILL_REMINDER) return

        val billId = intent.getLongExtra(BillReminderScheduler.EXTRA_BILL_ID, -1L)
        if (billId <= 0L) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val title = intent.getStringExtra(BillReminderScheduler.EXTRA_TITLE).orEmpty().ifBlank { "Bill" }
        val amountPaise = intent.getLongExtra(BillReminderScheduler.EXTRA_AMOUNT_PAISE, 0L)
        val note = intent.getStringExtra(BillReminderScheduler.EXTRA_NOTE).orEmpty()

        ensureChannel(context)

        val body = buildString {
            append("Amount ₹${InputValidation.formatRupees(amountPaise)}")
            if (note.isNotBlank()) {
                append(" · ")
                append(note)
            }
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Bill due: $title")
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify((1_000_000L + billId).toInt(), notification)
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Bill reminders",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Local due reminders for bill tracking"
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "dialpay_bill_reminders"
    }
}

