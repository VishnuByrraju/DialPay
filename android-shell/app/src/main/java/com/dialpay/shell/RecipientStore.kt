package com.dialpay.shell

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class SavedRecipient(
    val value: String,
    val nickname: String,
    val favorite: Boolean,
    val lastUsedMs: Long,
)

class RecipientStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): List<SavedRecipient> {
        val raw = prefs.getString(KEY_ITEMS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        SavedRecipient(
                            value = obj.optString("value"),
                            nickname = obj.optString("nickname"),
                            favorite = obj.optBoolean("favorite"),
                            lastUsedMs = obj.optLong("lastUsedMs"),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun upsert(value: String, nickname: String = "", favorite: Boolean = false) {
        val cleanValue = value.trim()
        if (cleanValue.isEmpty()) return

        val now = System.currentTimeMillis()
        val current = load().toMutableList()
        val index = current.indexOfFirst { it.value.equals(cleanValue, ignoreCase = true) }
        if (index >= 0) {
            val existing = current[index]
            current[index] = existing.copy(
                nickname = if (nickname.isNotBlank()) nickname.trim() else existing.nickname,
                favorite = favorite || existing.favorite,
                lastUsedMs = now,
            )
        } else {
            current.add(
                SavedRecipient(
                    value = cleanValue,
                    nickname = nickname.trim(),
                    favorite = favorite,
                    lastUsedMs = now,
                )
            )
        }
        save(current)
    }

    fun touch(value: String) {
        upsert(value = value)
    }

    fun toggleFavorite(value: String) {
        val current = load().toMutableList()
        val index = current.indexOfFirst { it.value.equals(value.trim(), ignoreCase = true) }
        if (index < 0) return
        val existing = current[index]
        current[index] = existing.copy(favorite = !existing.favorite)
        save(current)
    }

    fun delete(value: String) {
        val current = load().filterNot { it.value.equals(value.trim(), ignoreCase = true) }
        save(current)
    }

    fun clear() {
        prefs.edit().remove(KEY_ITEMS).apply()
    }

    private fun save(items: List<SavedRecipient>) {
        val sorted = items.sortedWith(
            compareByDescending<SavedRecipient> { it.favorite }
                .thenByDescending { it.lastUsedMs }
        )
        val array = JSONArray()
        sorted.forEach { item ->
            array.put(
                JSONObject()
                    .put("value", item.value)
                    .put("nickname", item.nickname)
                    .put("favorite", item.favorite)
                    .put("lastUsedMs", item.lastUsedMs)
            )
        }
        prefs.edit().putString(KEY_ITEMS, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "dialpay_recipients"
        private const val KEY_ITEMS = "items"
    }
}

