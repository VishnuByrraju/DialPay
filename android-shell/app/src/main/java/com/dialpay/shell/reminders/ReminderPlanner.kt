package com.dialpay.shell.reminders

object ReminderPlanner {
    fun triggerAfterDays(days: Int, nowMs: Long = System.currentTimeMillis()): Long {
        val safeDays = days.coerceAtLeast(1)
        return nowMs + safeDays * MILLIS_PER_DAY
    }

    fun nextRepeatTrigger(repeatDays: Int, nowMs: Long = System.currentTimeMillis()): Long {
        return triggerAfterDays(repeatDays.coerceAtLeast(1), nowMs)
    }

    fun formatDaysLabel(days: Int): String {
        return if (days == 1) "1 day" else "$days days"
    }

    fun formatRepeatLabel(repeatDays: Int): String {
        return if (repeatDays <= 0) {
            "One-time"
        } else {
            "Repeats every ${formatDaysLabel(repeatDays)}"
        }
    }

    fun buildReminderTitle(recipientLabel: String): String {
        val cleanLabel = recipientLabel.trim().ifEmpty { "recipient" }
        return "Payment reminder for $cleanLabel"
    }

    fun buildReminderBody(recipientLabel: String, note: String): String {
        val cleanLabel = recipientLabel.trim().ifEmpty { "recipient" }
        val cleanNote = note.trim()
        return if (cleanNote.isBlank()) {
            "Time to review payment for $cleanLabel"
        } else {
            "Time to pay $cleanLabel. Note: $cleanNote"
        }
    }

    private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L
}

