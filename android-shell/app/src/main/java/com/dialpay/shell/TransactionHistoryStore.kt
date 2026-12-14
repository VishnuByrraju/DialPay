package com.dialpay.shell

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class HistoryEntry(
    val recipient: String,
    val amountPaise: Long,
    val completedAtMs: Long,
    val statusText: String
)

class TransactionHistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): List<HistoryEntry> {
        val raw = prefs.getString(KEY_ITEMS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        HistoryEntry(
                            recipient = obj.optString("recipient"),
                            amountPaise = obj.optLong("amountPaise"),
                            completedAtMs = obj.optLong("completedAtMs"),
                            statusText = obj.optString("statusText")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun prepend(entry: HistoryEntry, maxItems: Int = 50) {
        val current = load().toMutableList()
        current.add(0, entry)
        val trimmed = current.take(maxItems)
        val array = JSONArray()
        trimmed.forEach { item ->
            array.put(
                JSONObject()
                    .put("recipient", item.recipient)
                    .put("amountPaise", item.amountPaise)
                    .put("completedAtMs", item.completedAtMs)
                    .put("statusText", item.statusText)
            )
        }
        prefs.edit().putString(KEY_ITEMS, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "dialpay_history"
        private const val KEY_ITEMS = "items"
    }
}

