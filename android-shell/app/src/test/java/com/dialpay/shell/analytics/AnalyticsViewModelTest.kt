package com.dialpay.shell.analytics

import com.dialpay.shell.HistoryEntry
import com.dialpay.shell.TransactionState
import com.dialpay.shell.bills.BillItem
import org.junit.Assert.assertEquals
import org.junit.Test

class AnalyticsViewModelTest {

    @Test
    fun refresh_computes_transaction_totals_and_states() {
        val repo = FakeAnalyticsRepository(
            history = listOf(
                HistoryEntry(
                    id = 1,
                    recipient = "alice@upi",
                    amountPaise = 10_000,
                    completedAtMs = 1_000L,
                    state = TransactionState.Confirmed,
                    statusText = "ok",
                ),
                HistoryEntry(
                    id = 2,
                    recipient = "bob@upi",
                    amountPaise = 20_000,
                    completedAtMs = 2_000L,
                    state = TransactionState.Failed,
                    statusText = "failed",
                ),
                HistoryEntry(
                    id = 3,
                    recipient = "cara@upi",
                    amountPaise = 30_000,
                    completedAtMs = 3_000L,
                    state = TransactionState.Confirmed,
                    statusText = "ok",
                ),
            ),
            bills = emptyList(),
        )

        val vm = AnalyticsViewModel(repo)
        vm.refresh(nowMs = 10_000L)

        assertEquals(3, vm.uiState.value.totalTransactions)
        assertEquals(40_000L, vm.uiState.value.confirmedVolumePaise)
        assertEquals(2, vm.uiState.value.stateCounts[TransactionState.Confirmed])
        assertEquals(1, vm.uiState.value.stateCounts[TransactionState.Failed])
    }

    @Test
    fun refresh_computes_bill_due_metrics() {
        val day = 24L * 60L * 60L * 1000L
        val now = 50L * day
        val repo = FakeAnalyticsRepository(
            history = emptyList(),
            bills = listOf(
                BillItem(
                    id = 1,
                    title = "Rent",
                    amountPaise = 100_000,
                    dueAtMs = now - day,
                    repeatIntervalDays = 30,
                    reminderLeadDays = 1,
                    note = "",
                    payeeHint = "",
                    active = true,
                    createdAtMs = 1L,
                    lastPaidAtMs = 0L,
                ),
                BillItem(
                    id = 2,
                    title = "Electricity",
                    amountPaise = 20_000,
                    dueAtMs = now + day,
                    repeatIntervalDays = 0,
                    reminderLeadDays = 1,
                    note = "",
                    payeeHint = "",
                    active = true,
                    createdAtMs = 1L,
                    lastPaidAtMs = 0L,
                ),
                BillItem(
                    id = 3,
                    title = "Insurance",
                    amountPaise = 30_000,
                    dueAtMs = now + 9 * day,
                    repeatIntervalDays = 0,
                    reminderLeadDays = 1,
                    note = "",
                    payeeHint = "",
                    active = true,
                    createdAtMs = 1L,
                    lastPaidAtMs = 0L,
                ),
            ),
        )

        val vm = AnalyticsViewModel(repo)
        vm.refresh(nowMs = now)

        assertEquals(3, vm.uiState.value.activeBills)
        assertEquals(1, vm.uiState.value.overdueBills)
        assertEquals(1, vm.uiState.value.dueThisWeekBills)
        assertEquals(20_000L, vm.uiState.value.dueThisWeekAmountPaise)
    }

    private class FakeAnalyticsRepository(
        private val history: List<HistoryEntry>,
        private val bills: List<BillItem>,
    ) : AnalyticsRepository {
        override fun history(): List<HistoryEntry> = history

        override fun activeBills(): List<BillItem> = bills
    }
}

