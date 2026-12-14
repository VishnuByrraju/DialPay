package com.dialpay.shell.history

import com.dialpay.shell.HistoryEntry
import com.dialpay.shell.HistoryAuditEvent
import com.dialpay.shell.HistoryAuditType
import com.dialpay.shell.TransactionHistoryStore
import com.dialpay.shell.TransactionState

interface HistoryRepository {
    fun list(): List<HistoryEntry>
    fun findById(id: Long): HistoryEntry?
    fun add(entry: HistoryEntry): Long
    fun updateState(id: Long, state: TransactionState, statusText: String)
    fun addAuditEvent(historyId: Long, type: HistoryAuditType, message: String)
    fun listAuditEvents(historyId: Long): List<HistoryAuditEvent>
    fun clear()
    fun exportCsv(): String
}

class LocalHistoryRepository(
    private val store: TransactionHistoryStore,
) : HistoryRepository {
    override fun list(): List<HistoryEntry> = store.load()

    override fun findById(id: Long): HistoryEntry? = store.findById(id)

    override fun add(entry: HistoryEntry): Long = store.prepend(entry)

    override fun updateState(id: Long, state: TransactionState, statusText: String) {
        store.updateState(id, state, statusText)
    }

    override fun addAuditEvent(historyId: Long, type: HistoryAuditType, message: String) {
        store.appendAuditEvent(historyId, type, message)
    }

    override fun listAuditEvents(historyId: Long): List<HistoryAuditEvent> {
        return store.loadAuditEvents(historyId)
    }

    override fun clear() {
        store.clear()
    }

    override fun exportCsv(): String = store.toCsv()
}

