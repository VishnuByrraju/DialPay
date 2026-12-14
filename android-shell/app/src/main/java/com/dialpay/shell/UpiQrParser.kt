package com.dialpay.shell

import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class ParsedUpiQr(
    val payeeAddress: String,
    val payeeName: String,
    val amount: String,
    val note: String,
)

object UpiQrParser {
    fun parse(payload: String): Result<ParsedUpiQr> {
        val value = payload.trim()
        if (value.isEmpty()) {
            return Result.failure(IllegalArgumentException("QR payload is empty"))
        }

        if (!value.startsWith("upi://pay", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Only upi://pay payloads are supported"))
        }

        val queryIndex = value.indexOf('?')
        if (queryIndex < 0 || queryIndex == value.lastIndex) {
            return Result.failure(IllegalArgumentException("UPI ID is missing or invalid in QR"))
        }

        val query = value.substring(queryIndex + 1)
        val params = mutableMapOf<String, String>()
        query.split('&').forEach { pair ->
            if (pair.isBlank()) return@forEach
            val eqIndex = pair.indexOf('=')
            val key = if (eqIndex >= 0) pair.substring(0, eqIndex) else pair
            val rawVal = if (eqIndex >= 0) pair.substring(eqIndex + 1) else ""
            if (key.isBlank()) return@forEach
            val decoded = URLDecoder.decode(rawVal, StandardCharsets.UTF_8.name())
            params[key.lowercase()] = decoded
        }

        val pa = params["pa"]?.trim().orEmpty()
        if (!InputValidation.isVpa(pa)) {
            return Result.failure(IllegalArgumentException("UPI ID is missing or invalid in QR"))
        }

        val amount = params["am"]?.trim().orEmpty()
        if (amount.isNotEmpty() && InputValidation.amountToPaise(amount) == null) {
            return Result.failure(IllegalArgumentException("Amount in QR is invalid"))
        }

        val pn = params["pn"]?.trim().orEmpty()
        val tn = params["tn"]?.trim().orEmpty()

        return Result.success(
            ParsedUpiQr(
                payeeAddress = pa.lowercase(),
                payeeName = pn,
                amount = amount,
                note = tn,
            )
        )
    }
}

