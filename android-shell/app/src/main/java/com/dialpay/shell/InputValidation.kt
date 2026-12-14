package com.dialpay.shell

object InputValidation {
    enum class RecipientMethod {
        MobileNumber,
        UpiId,
    }

    fun validateDraft(
        recipient: String,
        amount: String,
        pin: String,
        method: RecipientMethod? = null,
        note: String = "",
    ): String? {
        val recipientValue = recipient.trim()
        val pinValue = pin.trim()
        val noteValue = note.trim()

        if (recipientValue.isEmpty()) return "Recipient is required"

        val recipientIsVpa = isVpa(recipientValue)
        val recipientIsPhone = isPhone(recipientValue)

        when (method) {
            RecipientMethod.MobileNumber -> {
                if (!recipientIsPhone) return "Recipient must be a 10-12 digit mobile number"
            }
            RecipientMethod.UpiId -> {
                if (!recipientIsVpa) return "Recipient must be a valid UPI ID"
            }
            null -> {
                if (!recipientIsVpa && !recipientIsPhone) {
                    return "Recipient must be a VPA or 10-12 digit mobile number"
                }
            }
        }

        if (noteValue.length > 20) {
            return "Note must be 20 characters or fewer"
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

    fun isPhone(value: String): Boolean {
        val text = value.trim()
        return text.length in 10..12 && text.all { it.isDigit() }
    }

    fun isVpa(value: String): Boolean {
        val text = value.trim()
        return text.contains('@') && text.length >= 5
    }
}

