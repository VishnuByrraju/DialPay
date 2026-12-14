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

class TransactionHistoryStore(
    context: Context,
    settingsStore: SettingsStore,
) {
    private val historyDao = DialPayDatabase.get(context).historyDao()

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

    fun prepend(entry: HistoryEntry, maxItems: Int = 50) {
        runBlocking {
            historyDao.insert(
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

