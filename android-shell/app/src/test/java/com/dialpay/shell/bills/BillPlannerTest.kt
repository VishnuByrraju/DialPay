package com.dialpay.shell.bills

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BillPlannerTest {

    @Test
    fun reminderTriggerAt_respects_lead_days() {
        val now = 1_000L
        val due = now + 5L * 24L * 60L * 60L * 1000L
        val trigger = BillPlanner.reminderTriggerAt(
            dueAtMs = due,
            reminderLeadDays = 2,
            nowMs = now,
        )
        assertEquals(due - 2L * 24L * 60L * 60L * 1000L, trigger)
    }

    @Test
    fun dueBucketLabel_categorizes_overdue_and_upcoming() {
        val now = 10L * 24L * 60L * 60L * 1000L
        assertEquals("Overdue", BillPlanner.dueBucketLabel(now - 1_000L, now))
        assertEquals("Due today", BillPlanner.dueBucketLabel(now + 1_000L, now))
        assertTrue(BillPlanner.dueBucketLabel(now + 9L * 24L * 60L * 60L * 1000L, now) == "Upcoming")
    }
}

