package com.dialpay.shell.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionViewModelTest {

    @Test
    fun consumePendingCallAction_returns_and_clears_action() {
        val vm = PermissionViewModel()

        vm.setPendingQuickUssd("Balance", "*99*3#")
        val consumed = vm.consumePendingCallAction()

        assertTrue(consumed is PendingCallAction.QuickUssd)
        assertEquals(null, vm.consumePendingCallAction())
    }

    @Test
    fun consumePendingReminderAction_returns_and_clears_action() {
        val vm = PermissionViewModel()

        vm.setPendingReminder("alice@upi", days = 1, repeatDays = 7)
        val consumed = vm.consumePendingReminderAction()

        assertNotNull(consumed)
        assertEquals("alice@upi", consumed?.recipientValue)
        assertEquals(1, consumed?.days)
        assertEquals(7, consumed?.repeatDays)
        assertEquals(null, vm.consumePendingReminderAction())
    }
}

