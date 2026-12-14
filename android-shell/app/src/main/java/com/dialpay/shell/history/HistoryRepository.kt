package com.dialpay.shell.history

import com.dialpay.shell.HistoryEntry
import com.dialpay.shell.TransactionHistoryStore
import com.dialpay.shell.TransactionState

interface HistoryRepository {
    fun list(): List<HistoryEntry>
    fun add(entry: HistoryEntry)
    fun updateState(id: Long, state: TransactionState, statusText: String)
    fun clear()
    fun exportCsv(): String
}

class LocalHistoryRepository(
    private val store: TransactionHistoryStore,
) : HistoryRepository {
    override fun list(): List<HistoryEntry> = store.load()

    override fun add(entry: HistoryEntry) {
        store.prepend(entry)
    }

    override fun updateState(id: Long, state: TransactionState, statusText: String) {
        store.updateState(id, state, statusText)
    }

    override fun clear() {
        store.clear()
    }

    override fun exportCsv(): String = store.toCsv()
}

