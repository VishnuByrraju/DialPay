package com.dialpay.shell

import android.content.Context
import kotlinx.coroutines.runBlocking

data class HistoryEntry(
    val recipient: String,
    val amountPaise: Long,
    val completedAtMs: Long,
    val statusText: String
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
                    recipient = it.recipient,
                    amountPaise = it.amountPaise,
                    completedAtMs = it.completedAtMs,
                    statusText = it.statusText,
                )
            }
        }
    }

    fun prepend(entry: HistoryEntry, maxItems: Int = 50) {
        runBlocking {
            historyDao.insert(
                HistoryEntity(
                    recipient = entry.recipient,
                    amountPaise = entry.amountPaise,
                    completedAtMs = entry.completedAtMs,
                    statusText = entry.statusText,
                )
            )
            historyDao.trimTo(maxItems)
        }
    }

    fun clear() {
        runBlocking {
            historyDao.clear()
        }
    }

    fun toCsv(): String {
        val rows = mutableListOf("recipient,amount_paise,completed_at_ms,status")
        load().forEach { item ->
            rows += listOf(
                csvEscape(item.recipient),
                item.amountPaise.toString(),
                item.completedAtMs.toString(),
                csvEscape(item.statusText),
            ).joinToString(",")
        }
        return rows.joinToString("\n")
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}

