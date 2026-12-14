package com.dialpay.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LegacyDataMigrationTest {

    @Test
    fun parseLegacyHistory_returns_entries() {
        val raw = """
            [
              {"recipient":"alice@upi","amountPaise":1500,"completedAtMs":1000,"statusText":"Success"},
              {"recipient":"9999999999","amountPaise":2500,"completedAtMs":2000,"statusText":"Pending"}
            ]
        """.trimIndent()

        val parsed = LegacyDataMigration.parseLegacyHistory(raw)
        assertEquals(2, parsed.size)
        assertEquals("alice@upi", parsed[0].recipient)
        assertEquals(2500, parsed[1].amountPaise)
    }

    @Test
    fun parseLegacyRecipients_returns_entries() {
        val raw = """
            [
              {"value":"alice@upi","nickname":"Alice","favorite":true,"lastUsedMs":111},
              {"value":"9999999999","nickname":"Bob","favorite":false,"lastUsedMs":222}
            ]
        """.trimIndent()

        val parsed = LegacyDataMigration.parseLegacyRecipients(raw)
        assertEquals(2, parsed.size)
        assertTrue(parsed[0].favorite)
        assertEquals("Bob", parsed[1].nickname)
    }
}

