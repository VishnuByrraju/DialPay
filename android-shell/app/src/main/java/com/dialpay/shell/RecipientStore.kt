package com.dialpay.shell

import android.content.Context
import kotlinx.coroutines.runBlocking

data class SavedRecipient(
    val value: String,
    val nickname: String,
    val favorite: Boolean,
    val lastUsedMs: Long,
    val category: String = "",
    val tags: List<String> = emptyList(),
)

class RecipientStore(
    context: Context,
    settingsStore: SettingsStore,
) {
    private val recipientDao = DialPayDatabase.get(context).recipientDao()

    init {
        LegacyDataMigration.migrateRecipientsIfNeeded(
            context = context,
            settingsStore = settingsStore,
            recipientDao = recipientDao,
        )
    }

    fun load(): List<SavedRecipient> {
        return runBlocking {
            recipientDao.list().map {
                SavedRecipient(
                    value = it.value,
                    nickname = it.nickname,
                    favorite = it.favorite,
                    lastUsedMs = it.lastUsedMs,
                    category = it.category,
                    tags = parseTagsCsv(it.tagsCsv),
                )
            }
        }
    }

    fun upsert(
        value: String,
        nickname: String = "",
        favorite: Boolean = false,
        category: String? = null,
        tags: List<String>? = null,
    ) {
        val cleanValue = value.trim()
        if (cleanValue.isEmpty()) return

        runBlocking {
            val now = System.currentTimeMillis()
            val existing = recipientDao.find(cleanValue)
            val updated = if (existing != null) {
                RecipientEntity(
                    value = existing.value,
                    nickname = if (nickname.isNotBlank()) nickname.trim() else existing.nickname,
                    favorite = favorite || existing.favorite,
                    lastUsedMs = now,
                    category = if (category != null) category.trim() else existing.category,
                    tagsCsv = if (tags != null) joinTagsCsv(tags) else existing.tagsCsv,
                )
            } else {
                RecipientEntity(
                    value = cleanValue,
                    nickname = nickname.trim(),
                    favorite = favorite,
                    lastUsedMs = now,
                    category = category?.trim().orEmpty(),
                    tagsCsv = joinTagsCsv(tags.orEmpty()),
                )
            }
            recipientDao.upsert(updated)
        }
    }

    fun touch(value: String) {
        upsert(value = value)
    }

    fun toggleFavorite(value: String) {
        val cleanValue = value.trim()
        if (cleanValue.isEmpty()) return
        runBlocking {
            val existing = recipientDao.find(cleanValue) ?: return@runBlocking
            recipientDao.upsert(
                existing.copy(
                    favorite = !existing.favorite,
                    lastUsedMs = System.currentTimeMillis(),
                )
            )
        }
    }

    fun delete(value: String) {
        runBlocking {
            recipientDao.delete(value.trim())
        }
    }

    fun clear() {
        runBlocking {
            recipientDao.clear()
        }
    }

    private fun parseTagsCsv(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return raw
            .split(',')
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }

    private fun joinTagsCsv(tags: List<String>): String {
        return tags
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(",")
    }
}

