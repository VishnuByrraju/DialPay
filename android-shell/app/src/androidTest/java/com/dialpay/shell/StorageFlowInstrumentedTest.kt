package com.dialpay.shell

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StorageFlowInstrumentedTest {

    @Test
    fun history_and_recipients_round_trip() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val settings = SettingsStore(context)
        val historyStore = TransactionHistoryStore(context, settings)
        val recipientStore = RecipientStore(context, settings)

        historyStore.clear()
        recipientStore.clear()

        historyStore.prepend(
            HistoryEntry(
                recipient = "alice@upi",
                amountPaise = 1000,
                completedAtMs = System.currentTimeMillis(),
                statusText = "Pending verification",
            )
        )
        recipientStore.upsert("alice@upi", "Alice", favorite = true)

        assertTrue(historyStore.load().isNotEmpty())
        assertTrue(recipientStore.load().isNotEmpty())
    }
}

