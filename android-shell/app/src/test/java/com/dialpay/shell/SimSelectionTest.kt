package com.dialpay.shell

import org.junit.Assert.assertEquals
import org.junit.Test

class SimSelectionTest {

    private val sims = listOf(
        SimSubscription(subscriptionId = 101, slotIndex = 0, label = "Airtel"),
        SimSubscription(subscriptionId = 202, slotIndex = 1, label = "Jio"),
    )

    @Test
    fun resolveSubscriptionForRequest_returns_matching_sim() {
        assertEquals(202, resolveSubscriptionForRequest(202, sims))
    }

    @Test
    fun resolveSubscriptionForRequest_returns_null_when_missing() {
        assertEquals(null, resolveSubscriptionForRequest(999, sims))
    }

    @Test
    fun formatSelectedSimLabel_formats_auto_and_selected() {
        assertEquals("Auto", formatSelectedSimLabel(null, sims))
        assertEquals("Jio (SIM 2)", formatSelectedSimLabel(202, sims))
    }
}

