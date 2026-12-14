package com.dialpay.shell.bills

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

class BillReminderScheduler(
    private val context: Context,
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun schedule(bill: BillItem) {
        val triggerAt = BillPlanner.reminderTriggerAt(
            dueAtMs = bill.dueAtMs,
            reminderLeadDays = bill.reminderLeadDays,
        )
        val pending = buildIntent(bill)
        try {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                pending,
            )
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                pending,
            )
        }
    }

    fun cancel(billId: Long) {
        alarmManager.cancel(buildIntent(billId))
    }

    private fun buildIntent(bill: BillItem): PendingIntent {
        val intent = Intent(context, BillReminderReceiver::class.java).apply {
            action = ACTION_BILL_REMINDER
            putExtra(EXTRA_BILL_ID, bill.id)
            putExtra(EXTRA_TITLE, bill.title)
            putExtra(EXTRA_AMOUNT_PAISE, bill.amountPaise)
            putExtra(EXTRA_DUE_AT_MS, bill.dueAtMs)
            putExtra(EXTRA_NOTE, bill.note)
        }
        return PendingIntent.getBroadcast(
            context,
            bill.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildIntent(billId: Long): PendingIntent {
        val intent = Intent(context, BillReminderReceiver::class.java).apply {
            action = ACTION_BILL_REMINDER
            putExtra(EXTRA_BILL_ID, billId)
        }
        return PendingIntent.getBroadcast(
            context,
            billId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_BILL_REMINDER = "com.dialpay.shell.ACTION_BILL_REMINDER"
        const val EXTRA_BILL_ID = "extra_bill_id"
        const val EXTRA_TITLE = "extra_bill_title"
        const val EXTRA_AMOUNT_PAISE = "extra_bill_amount_paise"
        const val EXTRA_DUE_AT_MS = "extra_bill_due_at_ms"
        const val EXTRA_NOTE = "extra_bill_note"
    }
}

