package com.dialpay.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpiQrParserTest {

    @Test
    fun parse_accepts_valid_upi_uri() {
        val result = UpiQrParser.parse("upi://pay?pa=alice@upi&pn=Alice&am=25.50&tn=Dinner")
        assertTrue(result.isSuccess)
        val parsed = result.getOrThrow()
        assertEquals("alice@upi", parsed.payeeAddress)
        assertEquals("Alice", parsed.payeeName)
        assertEquals("25.50", parsed.amount)
        assertEquals("Dinner", parsed.note)
    }

    @Test
    fun parse_rejects_non_upi_uri() {
        val result = UpiQrParser.parse("https://example.com/pay")
        assertTrue(result.isFailure)
    }

    @Test
    fun parse_rejects_invalid_amount() {
        val result = UpiQrParser.parse("upi://pay?pa=alice@upi&am=25.999")
        assertTrue(result.isFailure)
    }

    @Test
    fun parse_decodes_encoded_note() {
        val result = UpiQrParser.parse("upi://pay?pa=alice@upi&tn=Dinner%20Bill")
        assertTrue(result.isSuccess)
        assertEquals("Dinner Bill", result.getOrThrow().note)
    }
}

