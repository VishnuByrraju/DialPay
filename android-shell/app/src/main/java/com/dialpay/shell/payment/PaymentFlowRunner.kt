package com.dialpay.shell.payment

import com.dialpay.shell.RustBridge
import com.dialpay.shell.TransactionOutcomeClassifier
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
            trace += "Auto-flow failed: ${error.message ?: "unknown error"}"
            trace += "Opened dialer fallback for manual completion"
            ussdRepository.launchDialerFallback("*99#")
            val classification = TransactionOutcomeClassifier.classify(
                trace = trace,
                flowCompleted = false,
                usedManualFallback = true,
            )
            UssdRunResult(
                success = false,
                message = "Automatic USSD control failed. Continue manually in dialer.",
                historyState = classification.state,
                historyStatus = classification.label,
                responseSummary = summarizeTraceResponses(trace),
                trace = trace,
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
                    historyState = com.dialpay.shell.TransactionState.Unknown,
                    historyStatus = "$title response received",
                    responseSummary = summarizeTraceResponses(trace),
                    trace = trace,
                )
            },
            onFailure = {
                trace += "USSD failed: ${it.message ?: "unknown error"}"
                ussdRepository.launchDialerFallback(requestCode)
                UssdRunResult(
                    success = false,
                    message = "$title failed. Opened dialer fallback.",
                    historyState = com.dialpay.shell.TransactionState.Attempted,
                    historyStatus = "$title manual fallback",
                    responseSummary = summarizeTraceResponses(trace),
                    trace = trace,
                )
            }
        )
    }
}

