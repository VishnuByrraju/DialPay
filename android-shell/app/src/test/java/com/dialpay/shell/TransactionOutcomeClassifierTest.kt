package com.dialpay.shell

import org.junit.Assert.assertEquals
import org.junit.Test

class TransactionOutcomeClassifierTest {

    @Test
    fun classify_returns_confirmed_when_success_token_present() {
        val result = TransactionOutcomeClassifier.classify(
            trace = listOf("RX1: Transaction successful. UTR 123"),
            flowCompleted = true,
            usedManualFallback = false,
        )
        assertEquals(TransactionState.Confirmed, result.state)
    }

    @Test
    fun classify_returns_failed_when_failure_token_present() {
        val result = TransactionOutcomeClassifier.classify(
            trace = listOf("RX1: Failed due to incorrect PIN"),
            flowCompleted = true,
            usedManualFallback = false,
        )
        assertEquals(TransactionState.Failed, result.state)
    }

    @Test
    fun classify_returns_attempted_on_manual_fallback() {
        val result = TransactionOutcomeClassifier.classify(
            trace = listOf("Auto-flow failed"),
            flowCompleted = false,
            usedManualFallback = true,
        )
        assertEquals(TransactionState.Attempted, result.state)
    }
}

