package com.dialpay.shell.history

import com.dialpay.shell.HistoryAuditEvent
import com.dialpay.shell.HistoryAuditType
import com.dialpay.shell.HistoryEntry
import com.dialpay.shell.TransactionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryViewModelTest {

    @Test
    fun filteredEntries_applies_query_and_state_filters() {
        val vm = HistoryViewModel(FakeHistoryRepository())
        val entries = sampleEntries()

        vm.setQuery("alice")
        vm.setFilterState(TransactionState.Confirmed)

        val filtered = vm.filteredEntries(entries, nowMs = 10_000L)

        assertEquals(1, filtered.size)
        assertEquals("alice@upi", filtered.first().recipient)
    }

    @Test
    fun filteredEntries_applies_amount_and_lookback_filters() {
        val vm = HistoryViewModel(FakeHistoryRepository())
        val day = 24L * 60L * 60L * 1000L
        val now = 40L * day
        val entries = listOf(
            HistoryEntry(
                id = 1,
                recipient = "a@upi",
                amountPaise = 5_000,
                completedAtMs = now - day,
                state = TransactionState.Confirmed,
                statusText = "ok",
            ),
            HistoryEntry(
                id = 2,
                recipient = "b@upi",
                amountPaise = 25_000,
                completedAtMs = now - 20L * day,
                state = TransactionState.Pending,
                statusText = "pending",
            ),
            HistoryEntry(
                id = 3,
                recipient = "c@upi",
                amountPaise = 50_000,
                completedAtMs = now - 3L * day,
                state = TransactionState.Failed,
                statusText = "failed",
            ),
        )

        vm.setLookbackDays(7)
        vm.setMinAmountInput("100")
        vm.setMaxAmountInput("600")

        val filtered = vm.filteredEntries(entries, nowMs = now)

        assertEquals(1, filtered.size)
        assertEquals(3L, filtered.first().id)
    }

    @Test
    fun clearFilters_resets_filter_state() {
        val vm = HistoryViewModel(FakeHistoryRepository())
        vm.setFilterState(TransactionState.Failed)
        vm.setMinAmountInput("10")
        vm.setMaxAmountInput("20")
        vm.setLookbackDays(30)

        vm.clearFilters()

        val state = vm.uiState.value
        assertEquals(null, state.filterState)
        assertEquals("", state.minAmountInput)
        assertEquals("", state.maxAmountInput)
        assertEquals(null, state.lookbackDays)
    }

    private fun sampleEntries(): List<HistoryEntry> {
        return listOf(
            HistoryEntry(
                id = 1,
                recipient = "alice@upi",
                amountPaise = 10_000,
                completedAtMs = 9_000L,
                state = TransactionState.Confirmed,
                statusText = "Transaction successful",
            ),
            HistoryEntry(
                id = 2,
                recipient = "bob@upi",
                amountPaise = 20_000,
                completedAtMs = 8_000L,
                state = TransactionState.Pending,
                statusText = "Pending verification",
            ),
            HistoryEntry(
                id = 3,
                recipient = "alice-business@upi",
                amountPaise = 30_000,
                completedAtMs = 7_000L,
                state = TransactionState.Failed,
                statusText = "Failed",
            ),
        )
    }

    private class FakeHistoryRepository : HistoryRepository {
        override fun list(): List<HistoryEntry> = emptyList()
        override fun findById(id: Long): HistoryEntry? = null
        override fun add(entry: HistoryEntry): Long = 1L
        override fun updateState(id: Long, state: TransactionState, statusText: String) {}
        override fun addAuditEvent(historyId: Long, type: HistoryAuditType, message: String) {}
        override fun listAuditEvents(historyId: Long): List<HistoryAuditEvent> = emptyList()
        override fun clear() {}
        override fun exportCsv(): String = ""
    }
}

