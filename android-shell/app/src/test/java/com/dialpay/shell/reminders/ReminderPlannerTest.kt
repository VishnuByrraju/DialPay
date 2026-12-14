package com.dialpay.shell.reminders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderPlannerTest {

    @Test
    fun triggerAfterDays_adds_at_least_one_day() {
        val now = 1_000L
        val trigger = ReminderPlanner.triggerAfterDays(days = 0, nowMs = now)
        assertEquals(now + 24L * 60L * 60L * 1000L, trigger)
    }

    @Test
    fun buildReminderBody_includes_note_when_present() {
        val body = ReminderPlanner.buildReminderBody("Alice", "Monthly rent")
        assertTrue(body.contains("Alice"))
        assertTrue(body.contains("Monthly rent"))
    }

    @Test
    fun formatDaysLabel_handles_singular_and_plural() {
        assertEquals("1 day", ReminderPlanner.formatDaysLabel(1))
        assertEquals("3 days", ReminderPlanner.formatDaysLabel(3))
    }

    @Test
    fun formatRepeatLabel_handles_one_time_and_recurring() {
        assertEquals("One-time", ReminderPlanner.formatRepeatLabel(0))
        assertEquals("Repeats every 7 days", ReminderPlanner.formatRepeatLabel(7))
    }
}

