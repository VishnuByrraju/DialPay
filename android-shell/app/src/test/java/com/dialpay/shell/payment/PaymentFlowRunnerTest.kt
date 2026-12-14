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
        override fun canAttemptUssd(): Boolean = true

        override suspend fun sendUssd(request: String, subscriptionId: Int?): Result<String> {
            return responses.removeFirstOrNull() ?: Result.failure(IllegalStateException("No mock response"))
        }

        override fun launchDialerFallback(request: String) {
        }
    }
}

