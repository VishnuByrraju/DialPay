package com.dialpay.shell.history

import com.dialpay.shell.HistoryAuditEvent
import com.dialpay.shell.HistoryAuditType
import com.dialpay.shell.HistoryEntry
import com.dialpay.shell.TransactionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryDetailViewModelTest {

    @Test
    fun addNote_saves_audit_note_and_clears_input() {
        val repo = FakeHistoryRepository()
        val vm = HistoryDetailViewModel(repo)

        vm.open(1)
        vm.setNoteInput("verified using SMS alert")
        val message = vm.addNote()

        assertEquals("Audit note saved", message)
        assertEquals("", vm.uiState.value.noteInput)
        assertTrue(repo.events.any {
            it.historyId == 1L &&
                it.type == HistoryAuditType.Note &&
                it.message.contains("SMS alert")
        })
    }

    @Test
    fun reconcile_updates_state_and_adds_reconciled_event() {
        val repo = FakeHistoryRepository()
        val vm = HistoryDetailViewModel(repo)

        vm.open(1)
        val message = vm.reconcile(TransactionState.Confirmed)

        assertEquals("Manually marked confirmed", message)
        assertEquals(TransactionState.Confirmed, repo.entries.first().state)
        assertTrue(repo.events.any {
            it.historyId == 1L &&
                it.type == HistoryAuditType.Reconciled &&
                it.message == "Manually marked confirmed"
        })
    }

    @Test
    fun addNote_rejects_blank_input() {
        val repo = FakeHistoryRepository()
        val vm = HistoryDetailViewModel(repo)

        vm.open(1)
        vm.setNoteInput("   ")
        val message = vm.addNote()

        assertEquals("Add a note before saving", message)
        assertFalse(repo.events.any { it.type == HistoryAuditType.Note })
    }

    @Test
    fun receiptPreviewLines_returns_receipt_content() {
        val repo = FakeHistoryRepository()
        val vm = HistoryDetailViewModel(repo)

        vm.open(1)
        val lines = vm.receiptPreviewLines()

        assertTrue(lines.first().contains("Receipt"))
        assertTrue(lines.any { it.contains("alice@upi") })
        assertTrue(lines.any { it.contains("State") })
    }

    private class FakeHistoryRepository : HistoryRepository {
        val entries = mutableListOf(
            HistoryEntry(
                id = 1,
                recipient = "alice@upi",
                amountPaise = 1000,
                completedAtMs = 100,
                state = TransactionState.Pending,
                statusText = "Pending verification",
            )
        )

        val events = mutableListOf<HistoryAuditEvent>()

        override fun list(): List<HistoryEntry> = entries.toList()

        override fun findById(id: Long): HistoryEntry? = entries.firstOrNull { it.id == id }

        override fun add(entry: HistoryEntry): Long {
            val nextId = (entries.maxOfOrNull { it.id } ?: 0) + 1
            entries += entry.copy(id = nextId)
            return nextId
        }

        override fun updateState(id: Long, state: TransactionState, statusText: String) {
            val index = entries.indexOfFirst { it.id == id }
            if (index >= 0) {
                entries[index] = entries[index].copy(state = state, statusText = statusText)
            }
        }

        override fun addAuditEvent(historyId: Long, type: HistoryAuditType, message: String) {
            val nextId = (events.maxOfOrNull { it.id } ?: 0) + 1
            events += HistoryAuditEvent(
                id = nextId,
                historyId = historyId,
                type = type,
                message = message,
                createdAtMs = 1000 + nextId,
            )
        }

        override fun listAuditEvents(historyId: Long): List<HistoryAuditEvent> {
            return events.filter { it.historyId == historyId }.sortedByDescending { it.createdAtMs }
        }

        override fun clear() {
            entries.clear()
            events.clear()
        }

        override fun exportCsv(): String = ""
    }
}

