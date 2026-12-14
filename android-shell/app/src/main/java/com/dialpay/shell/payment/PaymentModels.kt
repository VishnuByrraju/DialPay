package com.dialpay.shell.payment

import com.dialpay.shell.TransactionState

enum class RecipientMethod {
    UpiId,
    MobileNumber,
}

data class PaymentDraft(
    val method: RecipientMethod,
    val recipient: String,
    val amount: String,
    val note: String,
    val pin: String,
    val subscriptionId: Int?,
)

data class UssdRunResult(
    val success: Boolean,
    val message: String,
    val historyState: TransactionState,
    val historyStatus: String,
    val responseSummary: String,
    val trace: List<String>,
    /** Code the user may choose to dial by hand. Never dialed automatically. */
    val manualCode: String? = null,
)

