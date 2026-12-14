package com.dialpay.shell.console

import com.dialpay.shell.UssdFailureReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UssdConsoleViewModelTest {

    @Test
    fun send_records_response_and_keeps_it_in_app() {
        val vm = UssdConsoleViewModel { request, _ ->
            Result.success("Balance: ₹240.00 for $request")
        }
        vm.setRequestInput("*99*3#")

        val message = kotlinx.coroutines.runBlocking {
            vm.send(subscriptionId = 2, nowMs = 5_000L)
        }

        assertTrue(message.contains("Response received"))
        val state = vm.uiState.value
        assertFalse(state.isSending)
        assertEquals(1, state.entries.size)
        assertEquals("*99*3#", state.entries.first().request)
        assertTrue(state.entries.first().response.contains("Balance"))
        assertTrue(state.entries.first().success)
    }

    @Test
    fun send_records_failure_reason_without_sending_dialer_intent() {
        val vm = UssdConsoleViewModel { _, _ ->
            Result.failure(IllegalStateException(UssdFailureReason.describe(UssdFailureReason.SERVICE_UNAVAIL)))
        }
        vm.setRequestInput("*99#")

        val message = kotlinx.coroutines.runBlocking { vm.send(subscriptionId = null, nowMs = 1L) }

        assertTrue(message.contains("Request failed"))
        val entry = vm.uiState.value.entries.single()
        assertFalse(entry.success)
        assertTrue(entry.response.contains("failure code -2"))
    }

    @Test
    fun send_rejects_invalid_code_before_calling_the_network() {
        var calls = 0
        val vm = UssdConsoleViewModel { _, _ ->
            calls += 1
            Result.success("unused")
        }
        vm.setRequestInput("99")

        val message = kotlinx.coroutines.runBlocking { vm.send(subscriptionId = null) }

        assertEquals("USSD codes start with * or #", message)
        assertEquals(0, calls)
        assertTrue(vm.uiState.value.entries.isEmpty())
    }

    @Test
    fun validator_accepts_real_ussd_codes() {
        assertEquals(null, UssdCodeValidator.validate("*99#"))
        assertEquals(null, UssdCodeValidator.validate("*99*3#"))
        assertEquals(null, UssdCodeValidator.validate("#123#"))
        assertEquals("Enter a USSD code", UssdCodeValidator.validate("  "))
        assertEquals("USSD codes end with #", UssdCodeValidator.validate("*99"))
        assertEquals(
            "USSD codes can contain only digits, * and #",
            UssdCodeValidator.validate("*99a#"),
        )
    }

    @Test
    fun entries_are_capped_and_clear_resets_history() {
        val vm = UssdConsoleViewModel { _, _ -> Result.success("ok") }
        vm.setRequestInput("*99#")
        repeat(UssdConsoleViewModel.MAX_ENTRIES + 5) {
            kotlinx.coroutines.runBlocking { vm.send(subscriptionId = null, nowMs = it.toLong()) }
        }

        assertEquals(UssdConsoleViewModel.MAX_ENTRIES, vm.uiState.value.entries.size)

        vm.clearHistory()
        assertTrue(vm.uiState.value.entries.isEmpty())
        assertEquals("Console cleared", vm.uiState.value.statusMessage)
    }
}
