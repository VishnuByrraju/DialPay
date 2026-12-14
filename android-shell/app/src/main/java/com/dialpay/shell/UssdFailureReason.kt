package com.dialpay.shell

/**
 * Turns the failure codes reported by [android.telephony.TelephonyManager.sendUssdRequest]
 * into text we can show inside the app, so a failed request never leaves the user guessing.
 */
object UssdFailureReason {
    const val RETURN_FAILURE: Int = -1
    const val SERVICE_UNAVAIL: Int = -2

    fun describe(code: Int): String {
        return when (code) {
            RETURN_FAILURE ->
                "The network rejected the USSD request (failure code -1)."
            SERVICE_UNAVAIL ->
                "USSD service is unavailable (failure code -2). The session may have expired, or the carrier blocks app initiated USSD for this code."
            else ->
                "The USSD request failed (failure code $code)."
        }
    }

    fun inAppHints(): List<String> {
        return listOf(
            "USSD runs inside DialPay through the active SIM, no dialer needed.",
            "Keep the SIM active, turn off airplane mode, and allow the call permission.",
            "A carrier can refuse app initiated USSD. If it does, the same code still works from the dialer.",
        )
    }
}
