package com.dialpay.shell

object InputValidation {
    fun validateDraft(recipient: String, amount: String, pin: String): String? {
        val recipientValue = recipient.trim()
        val pinValue = pin.trim()

        if (recipientValue.isEmpty()) return "Recipient is required"

        val recipientIsVpa = recipientValue.contains('@') && recipientValue.length >= 5
        val recipientIsPhone = recipientValue.length in 10..12 && recipientValue.all { it.isDigit() }
        if (!recipientIsVpa && !recipientIsPhone) {
            return "Recipient must be a VPA or 10-12 digit mobile number"
        }

        val amountPaise = amountToPaise(amount)
        if (amountPaise == null || amountPaise <= 0) {
            return "Enter a valid amount greater than zero"
        }

        val pinValid = (pinValue.length == 4 || pinValue.length == 6) && pinValue.all { it.isDigit() }
        if (!pinValid) {
            return "UPI PIN must be 4 or 6 digits"
        }

        return null
    }

    fun amountToPaise(value: String): Long? {
        val text = value.trim()
        if (text.isEmpty()) return null

        val parts = text.split('.')
        if (parts.size > 2 || parts[0].isEmpty() || !parts[0].all { it.isDigit() }) return null

        val rupees = parts[0].toLongOrNull() ?: return null
        val paise = when (parts.size) {
            1 -> 0L
            2 -> {
                val frac = parts[1]
                if (frac.length > 2 || !frac.all { it.isDigit() }) return null
                when (frac.length) {
                    0 -> 0L
                    1 -> frac.toLong() * 10
                    else -> frac.toLong()
                }
            }
            else -> return null
        }

        return rupees * 100 + paise
    }

    fun formatRupees(amountPaise: Long): String {
        val rupees = amountPaise / 100
        val paise = amountPaise % 100
        return if (paise == 0L) rupees.toString() else "$rupees.${paise.toString().padStart(2, '0')}"
    }
}

