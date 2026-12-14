package com.dialpay.shell.bills

object BillPlanner {
    fun dueAfterDays(days: Int, nowMs: Long = System.currentTimeMillis()): Long {
        val safeDays = days.coerceAtLeast(0)
        return nowMs + safeDays * MILLIS_PER_DAY
    }

    fun nextDueFrom(baseMs: Long, repeatIntervalDays: Int): Long {
        val safeRepeat = repeatIntervalDays.coerceAtLeast(1)
        return baseMs + safeRepeat * MILLIS_PER_DAY
    }

    fun reminderTriggerAt(
        dueAtMs: Long,
        reminderLeadDays: Int,
        nowMs: Long = System.currentTimeMillis(),
    ): Long {
        val leadDays = reminderLeadDays.coerceAtLeast(0)
        val trigger = dueAtMs - leadDays * MILLIS_PER_DAY
        return if (trigger > nowMs) trigger else nowMs + 60_000L
    }

    fun dueBucketLabel(
        dueAtMs: Long,
        nowMs: Long = System.currentTimeMillis(),
    ): String {
        if (dueAtMs < nowMs) return "Overdue"
        val deltaDays = ((dueAtMs - nowMs) / MILLIS_PER_DAY).toInt()
        return when {
            deltaDays == 0 -> "Due today"
            deltaDays <= 7 -> "Due this week"
            else -> "Upcoming"
        }
    }

    fun recurrenceLabel(repeatIntervalDays: Int): String {
        return when {
            repeatIntervalDays <= 0 -> "One-time"
            repeatIntervalDays == 7 -> "Weekly"
            repeatIntervalDays == 30 -> "Monthly"
            else -> "Every $repeatIntervalDays days"
        }
    }

    private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L
}

