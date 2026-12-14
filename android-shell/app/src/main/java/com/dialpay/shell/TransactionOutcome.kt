package com.dialpay.shell

enum class TransactionState {
    Attempted,
    Pending,
    Confirmed,
    Failed,
    Unknown,
}

data class TransactionClassification(
    val state: TransactionState,
    val label: String,
)

object TransactionOutcomeClassifier {
    private val confirmedTokens = listOf(
        "success",
        "successful",
        "transaction successful",
        "txn successful",
        "debited",
        "completed",
        "approved",
        "utr",
        "ref no",
        "reference",
    )

    private val failedTokens = listOf(
        "failed",
        "failure",
        "declined",
        "insufficient",
        "incorrect pin",
        "wrong pin",
        "timed out",
        "timeout",
        "not processed",
        "cancelled",
        "canceled",
    )

    fun classify(
        trace: List<String>,
        flowCompleted: Boolean,
        usedManualFallback: Boolean,
    ): TransactionClassification {
        val rxJoined = trace
            .filter { it.startsWith("RX") }
            .joinToString("\n")
            .lowercase()

        if (confirmedTokens.any { rxJoined.contains(it) }) {
            return TransactionClassification(
                state = TransactionState.Confirmed,
                label = "Confirmed by bank response",
            )
        }

        if (failedTokens.any { rxJoined.contains(it) }) {
            return TransactionClassification(
                state = TransactionState.Failed,
                label = "Failed by bank response",
            )
        }

        if (usedManualFallback) {
            return TransactionClassification(
                state = TransactionState.Attempted,
                label = "Attempted, completed via manual fallback",
            )
        }

        if (flowCompleted) {
            return TransactionClassification(
                state = TransactionState.Pending,
                label = "Pending verification",
            )
        }

        return TransactionClassification(
            state = TransactionState.Unknown,
            label = "Unknown outcome",
        )
    }
}

fun summarizeTraceResponses(trace: List<String>, maxChars: Int = 220): String {
    val joined = trace
        .filter { it.startsWith("RX") }
        .joinToString(" | ")
        .replace("\n", " ")
        .trim()

    if (joined.isEmpty()) return ""
    return if (joined.length <= maxChars) joined else joined.take(maxChars)
}

