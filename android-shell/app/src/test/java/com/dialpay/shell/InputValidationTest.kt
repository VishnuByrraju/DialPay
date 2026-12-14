package com.dialpay.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class InputValidationTest {

    @Test
    fun amount_to_paise_parses_common_inputs() {
        assertEquals(1000L, InputValidation.amountToPaise("10"))
        assertEquals(1050L, InputValidation.amountToPaise("10.5"))
        assertEquals(1050L, InputValidation.amountToPaise("10.50"))
        assertEquals(1L, InputValidation.amountToPaise("0.01"))
    }

    @Test
    fun amount_to_paise_rejects_invalid_values() {
        assertNull(InputValidation.amountToPaise(""))
        assertNull(InputValidation.amountToPaise("abc"))
        assertNull(InputValidation.amountToPaise("1.234"))
        assertNull(InputValidation.amountToPaise("-1"))
    }

    @Test
    fun validate_draft_accepts_valid_values() {
        val error = InputValidation.validateDraft(
            recipient = "alice@upi",
            amount = "250.00",
            pin = "1234",
        )
        assertNull(error)
    }

    @Test
    fun validate_draft_rejects_invalid_values() {
        assertNotNull(InputValidation.validateDraft("bad", "10", "1234"))
        assertNotNull(InputValidation.validateDraft("alice@upi", "0", "1234"))
        assertNotNull(InputValidation.validateDraft("alice@upi", "10", "12"))
    }

    @Test
    fun validate_draft_enforces_selected_recipient_method() {
        assertNull(
            InputValidation.validateDraft(
                recipient = "alice@upi",
                amount = "10",
                pin = "1234",
                method = InputValidation.RecipientMethod.UpiId,
            )
        )
        assertNotNull(
            InputValidation.validateDraft(
                recipient = "alice@upi",
                amount = "10",
                pin = "1234",
                method = InputValidation.RecipientMethod.MobileNumber,
            )
        )
    }

    @Test
    fun validate_draft_rejects_long_note() {
        assertNotNull(
            InputValidation.validateDraft(
                recipient = "alice@upi",
                amount = "10",
                pin = "1234",
                note = "123456789012345678901",
            )
        )
    }

    @Test
    fun format_rupees_displays_two_decimals_only_when_needed() {
        assertEquals("10", InputValidation.formatRupees(1000))
        assertEquals("10.50", InputValidation.formatRupees(1050))
        assertEquals("0.01", InputValidation.formatRupees(1))
    }
}

