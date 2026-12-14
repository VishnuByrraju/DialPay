package com.dialpay.shell.payment

import com.dialpay.shell.RustBridge
import com.dialpay.shell.TransactionOutcomeClassifier
import com.dialpay.shell.TransactionState
import com.dialpay.shell.summarizeTraceResponses

class PaymentFlowRunner(
    private val rustBridge: RustBridge,
    private val ussdRepository: UssdSessionRepository,
) {
    suspend fun runSendMoneyFlow(draft: PaymentDraft): UssdRunResult {
        val trace = mutableListOf<String>()

        return try {
            trace += if (draft.subscriptionId == null) {
                "USSD SIM routing: Auto"
            } else {
                "USSD SIM routing: ID ${draft.subscriptionId}"
            }

            val methodCode = when (draft.method) {
                RecipientMethod.MobileNumber -> "1"
                RecipientMethod.UpiId -> "3"
            }
            val remarkPayload = draft.note.trim().ifEmpty { "1" }

            val outboundPayloads = mutableListOf<String>()
            outboundPayloads += rustBridge.start()

            val inputs = listOf(
                "1",
                methodCode,
                draft.recipient.trim(),
                draft.amount.trim(),
                remarkPayload,
                draft.pin.trim(),
            )

            inputs.forEach { input ->
                val payload = rustBridge.submit(input)
                if (payload.startsWith("ERR:")) {
                    throw IllegalStateException(payload.removePrefix("ERR:"))
                }
                outboundPayloads += payload
            }

            outboundPayloads.forEachIndexed { index, payload ->
                val isPinPayload = index == outboundPayloads.lastIndex
                trace += "TX${index + 1}: ${if (isPinPayload) "****" else payload}"

                val response = ussdRepository.sendUssd(payload, draft.subscriptionId)
                response.onSuccess {
                    trace += "RX${index + 1}: ${it.take(180)}"
                }.onFailure {
                    throw it
                }
            }

            val classification = TransactionOutcomeClassifier.classify(
                trace = trace,
                flowCompleted = true,
                usedManualFallback = false,
            )

            UssdRunResult(
                success = true,
                message = classification.label,
                historyState = classification.state,
                historyStatus = classification.label,
                responseSummary = summarizeTraceResponses(trace),
                trace = trace,
            )
        } catch (error: Throwable) {
            val reason = error.message ?: "unknown error"
            trace += "In-app USSD flow failed: $reason"
            trace += "No dialer was opened. The result stays inside DialPay."
            val classification = TransactionOutcomeClassifier.classify(
                trace = trace,
                flowCompleted = false,
                usedManualFallback = false,
            )
            val historyState = if (classification.state == TransactionState.Unknown) {
                TransactionState.Attempted
            } else {
                classification.state
            }
            UssdRunResult(
                success = false,
                message = "USSD failed inside the app: $reason",
                historyState = historyState,
                historyStatus = "USSD failed in-app: $reason",
                responseSummary = summarizeTraceResponses(trace),
                trace = trace,
                manualCode = MANUAL_SEND_MONEY_CODE,
            )
        }
    }

    suspend fun runQuickAction(
        title: String,
        requestCode: String,
        subscriptionId: Int?,
    ): UssdRunResult {
        val trace = mutableListOf<String>()
        trace += if (subscriptionId == null) {
            "Dialing $requestCode (SIM: Auto)"
        } else {
            "Dialing $requestCode (SIM ID: $subscriptionId)"
        }

        val result = ussdRepository.sendUssd(requestCode, subscriptionId)
        return result.fold(
            onSuccess = {
                trace += "Response: ${it.take(240)}"
                UssdRunResult(
                    success = true,
                    message = "$title response received",
                    historyState = TransactionState.Unknown,
                    historyStatus = "$title response received",
                    responseSummary = summarizeTraceResponses(trace),
                    trace = trace,
                )
            },
            onFailure = {
                val reason = it.message ?: "unknown error"
                trace += "USSD failed: $reason"
                trace += "No dialer was opened. The result stays inside DialPay."
                UssdRunResult(
                    success = false,
                    message = "$title failed inside the app: $reason",
                    historyState = TransactionState.Attempted,
                    historyStatus = "$title failed in-app",
                    responseSummary = summarizeTraceResponses(trace),
                    trace = trace,
                    manualCode = requestCode,
                )
            }
        )
    }

    companion object {
        const val MANUAL_SEND_MONEY_CODE: String = "*99#"
    }
}

