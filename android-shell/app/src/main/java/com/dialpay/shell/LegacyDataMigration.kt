package com.dialpay.shell

import android.content.Context
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.runBlocking

internal object LegacyDataMigration {
    private val gson = Gson()

    fun parseLegacyHistory(raw: String?): List<HistoryEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JsonParser.parseString(raw).asJsonArray
            array.mapNotNull { item ->
                val obj = item.asJsonObject
                val recipient = obj.get("recipient")?.asString ?: return@mapNotNull null
                val amountPaise = obj.get("amountPaise")?.asLong ?: 0L
                val completedAtMs = obj.get("completedAtMs")?.asLong ?: 0L
                val statusText = obj.get("statusText")?.asString ?: ""
                HistoryEntry(
                    recipient = recipient,
                    amountPaise = amountPaise,
                    completedAtMs = completedAtMs,
                    state = TransactionState.Unknown,
                    statusText = statusText,
                )
            }
        }.getOrDefault(emptyList())
    }

    fun parseLegacyRecipients(raw: String?): List<SavedRecipient> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val type = object : TypeToken<List<SavedRecipient>>() {}.type
            gson.fromJson<List<SavedRecipient>>(raw, type) ?: emptyList()
        }.getOrDefault(emptyList())
    }

    fun migrateHistoryIfNeeded(
        context: Context,
        settingsStore: SettingsStore,
        historyDao: HistoryDao,
    ) {
        if (settingsStore.isHistoryMigrated()) return

        val raw = context
            .getSharedPreferences("dialpay_history", Context.MODE_PRIVATE)
            .getString("items", null)

        val entries = parseLegacyHistory(raw)
        if (entries.isNotEmpty()) {
            runBlocking {
                historyDao.insertAll(
                    entries.map {
                        HistoryEntity(
                            recipient = it.recipient,
                            amountPaise = it.amountPaise,
                            completedAtMs = it.completedAtMs,
                            state = it.state.name,
                            statusText = it.statusText,
                            simLabel = it.simLabel,
                            responseSummary = it.responseSummary,
                        )
                    }
                )
                historyDao.trimTo(50)
            }
        }

        settingsStore.markHistoryMigrated()
    }

    fun migrateRecipientsIfNeeded(
        context: Context,
        settingsStore: SettingsStore,
        recipientDao: RecipientDao,
    ) {
        if (settingsStore.isRecipientsMigrated()) return

        val raw = context
            .getSharedPreferences("dialpay_recipients", Context.MODE_PRIVATE)
            .getString("items", null)

        val entries = parseLegacyRecipients(raw)
        if (entries.isNotEmpty()) {
            runBlocking {
                recipientDao.insertAll(
                    entries.map {
                        RecipientEntity(
                            value = it.value,
                            nickname = it.nickname,
                            favorite = it.favorite,
                            lastUsedMs = it.lastUsedMs,
                            category = it.category,
                            tagsCsv = it.tags.joinToString(","),
                        )
                    }
                )
            }
        }

        settingsStore.markRecipientsMigrated()
    }
}

