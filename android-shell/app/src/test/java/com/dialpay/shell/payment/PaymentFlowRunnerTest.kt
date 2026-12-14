package com.dialpay.shell.payment

import com.dialpay.shell.RustBridge
import com.dialpay.shell.TransactionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentFlowRunnerTest {

    @Test
    fun runSendMoneyFlow_marks_confirmed_when_success_response_seen() {
        val rust = FakeRustBridge(
            startValue = "*99#",
            submitValues = listOf("1", "3", "alice@upi", "10", "1", "1234")
        )
        val ussd = FakeUssdRepo(
            responses = ArrayDeque(
                listOf(
                    Result.success("Welcome"),
                    Result.success("Main menu"),
                    Result.success("Send money"),
                    Result.success("Enter recipient"),
                    Result.success("Enter amount"),
                    Result.success("Enter pin"),
                    Result.success("Transaction successful UTR 123"),
                )
            )
        )

        val runner = PaymentFlowRunner(rust, ussd)
        val result = kotlinx.coroutines.runBlocking {
            runner.runSendMoneyFlow(
                PaymentDraft(
                    method = RecipientMethod.UpiId,
                    recipient = "alice@upi",
                    amount = "10",
                    note = "",
                    pin = "1234",
                    subscriptionId = null,
                )
            )
        }

        assertTrue(result.success)
        assertEquals(TransactionState.Confirmed, result.historyState)
        assertEquals(0, ussd.fallbackLaunches)
    }

    @Test
    fun runSendMoneyFlow_failure_keeps_result_in_app_and_never_opens_dialer() {
        val rust = FakeRustBridge(
            startValue = "*99#",
            submitValues = listOf("1", "3", "alice@upi", "10", "1", "1234"),
        )
        val ussd = FakeUssdRepo(
            responses = ArrayDeque(
                listOf(
                    Result.success("Welcome"),
                    Result.failure(IllegalStateException("USSD service is unavailable (failure code -2).")),
                )
            )
        )

        val runner = PaymentFlowRunner(rust, ussd)
        val result = kotlinx.coroutines.runBlocking {
            runner.runSendMoneyFlow(
                PaymentDraft(
                    method = RecipientMethod.UpiId,
                    recipient = "alice@upi",
                    amount = "10",
                    note = "",
                    pin = "1234",
                    subscriptionId = null,
                )
            )
        }

        assertTrue(!result.success)
        assertEquals(0, ussd.fallbackLaunches)
        assertEquals(PaymentFlowRunner.MANUAL_SEND_MONEY_CODE, result.manualCode)
        assertTrue(result.message.contains("inside the app"))
        assertEquals(TransactionState.Attempted, result.historyState)
        assertTrue(result.trace.any { it.contains("No dialer was opened") })
        assertTrue(result.trace.any { it.contains("failure code -2") })
    }

    @Test
    fun runQuickAction_failure_reports_error_in_app() {
        val rust = FakeRustBridge(startValue = "", submitValues = emptyList())
        val ussd = FakeUssdRepo(
            responses = ArrayDeque(
                listOf(Result.failure(IllegalStateException("No USSD response after 45s.")))
            )
        )

        val runner = PaymentFlowRunner(rust, ussd)
        val result = kotlinx.coroutines.runBlocking {
            runner.runQuickAction(
                title = "Balance check",
                requestCode = "*99*3#",
                subscriptionId = null,
            )
        }

        assertTrue(!result.success)
        assertEquals(0, ussd.fallbackLaunches)
        assertEquals("*99*3#", result.manualCode)
        assertTrue(result.message.contains("inside the app"))
        assertEquals(TransactionState.Attempted, result.historyState)
    }

    private class FakeRustBridge(
        private val startValue: String,
        submitValues: List<String>,
    ) : RustBridge {
        private val queue = ArrayDeque(submitValues)

        override fun start(): String = startValue

        override fun submit(input: String): String {
            return queue.removeFirstOrNull() ?: "ERR:no payload"
        }

        override fun close() {
        }
    }

    private class FakeUssdRepo(
        val responses: ArrayDeque<Result<String>>,
    ) : UssdSessionRepository {
        var fallbackLaunches: Int = 0
            private set

        override fun canAttemptUssd(): Boolean = true

        override suspend fun sendUssd(request: String, subscriptionId: Int?): Result<String> {
            return responses.removeFirstOrNull() ?: Result.failure(IllegalStateException("No mock response"))
        }

        override fun launchDialerFallback(request: String) {
            fallbackLaunches += 1
        }
    }
}

