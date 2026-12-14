package com.dialpay.shell

import android.content.Context
import kotlinx.coroutines.runBlocking

data class HistoryEntry(
    val id: Long = 0,
    val recipient: String,
    val amountPaise: Long,
    val completedAtMs: Long,
    val state: TransactionState = TransactionState.Unknown,
    val statusText: String,
    val simLabel: String = "Auto",
    val responseSummary: String = "",
)

enum class HistoryAuditType {
    Created,
    Reconciled,
    RetryPrefill,
    Note,
}

data class HistoryAuditEvent(
    val id: Long = 0,
    val historyId: Long,
    val type: HistoryAuditType,
    val message: String,
    val createdAtMs: Long,
)

class TransactionHistoryStore(
    context: Context,
    settingsStore: SettingsStore,
) {
    private val historyDao = DialPayDatabase.get(context).historyDao()
    private val auditDao = DialPayDatabase.get(context).historyAuditDao()

    init {
        LegacyDataMigration.migrateHistoryIfNeeded(
            context = context,
            settingsStore = settingsStore,
            historyDao = historyDao,
        )
    }

    fun load(): List<HistoryEntry> {
        return runBlocking {
            historyDao.list().map {
                HistoryEntry(
                    id = it.id,
                    recipient = it.recipient,
                    amountPaise = it.amountPaise,
                    completedAtMs = it.completedAtMs,
                    state = runCatching { TransactionState.valueOf(it.state) }
                        .getOrElse { TransactionState.Unknown },
                    statusText = it.statusText,
                    simLabel = it.simLabel,
                    responseSummary = it.responseSummary,
                )
            }
        }
    }

    fun findById(id: Long): HistoryEntry? {
        return runBlocking {
            historyDao.findById(id)?.let {
                HistoryEntry(
                    id = it.id,
                    recipient = it.recipient,
                    amountPaise = it.amountPaise,
                    completedAtMs = it.completedAtMs,
                    state = runCatching { TransactionState.valueOf(it.state) }
                        .getOrElse { TransactionState.Unknown },
                    statusText = it.statusText,
                    simLabel = it.simLabel,
                    responseSummary = it.responseSummary,
                )
            }
        }
    }

    fun prepend(entry: HistoryEntry, maxItems: Int = 50): Long {
        return runBlocking {
            val insertedId = historyDao.insert(
                HistoryEntity(
                    id = entry.id,
                    recipient = entry.recipient,
                    amountPaise = entry.amountPaise,
                    completedAtMs = entry.completedAtMs,
                    state = entry.state.name,
                    statusText = entry.statusText,
                    simLabel = entry.simLabel,
                    responseSummary = entry.responseSummary,
                )
            )
            historyDao.trimTo(maxItems)
            auditDao.deleteOrphans()
            insertedId
        }
    }

    fun updateState(id: Long, state: TransactionState, statusText: String) {
        runBlocking {
            historyDao.updateState(id = id, state = state.name, statusText = statusText)
        }
    }

    fun clear() {
        runBlocking {
            historyDao.clear()
            auditDao.clearAll()
        }
    }

    fun loadAuditEvents(historyId: Long): List<HistoryAuditEvent> {
        return runBlocking {
            auditDao.listForHistory(historyId).map {
                HistoryAuditEvent(
                    id = it.id,
                    historyId = it.historyId,
                    type = runCatching { HistoryAuditType.valueOf(it.eventType) }
                        .getOrElse { HistoryAuditType.Note },
                    message = it.message,
                    createdAtMs = it.createdAtMs,
                )
            }
        }
    }

    fun appendAuditEvent(
        historyId: Long,
        type: HistoryAuditType,
        message: String,
        createdAtMs: Long = System.currentTimeMillis(),
    ) {
        val trimmed = message.trim()
        if (trimmed.isEmpty()) return
        runBlocking {
            auditDao.insert(
                HistoryAuditEventEntity(
                    historyId = historyId,
                    eventType = type.name,
                    message = trimmed,
                    createdAtMs = createdAtMs,
                )
            )
        }
    }

    fun toCsv(): String {
        val rows = mutableListOf("id,recipient,amount_paise,completed_at_ms,state,status,sim,response_summary")
        load().forEach { item ->
            rows += listOf(
                item.id.toString(),
                csvEscape(item.recipient),
                item.amountPaise.toString(),
                item.completedAtMs.toString(),
                item.state.name,
                csvEscape(item.statusText),
                csvEscape(item.simLabel),
                csvEscape(item.responseSummary),
            ).joinToString(",")
        }
        return rows.joinToString("\n")
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}

