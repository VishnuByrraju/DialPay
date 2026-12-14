package com.dialpay.shell.payment

import com.dialpay.shell.UssdBridge

interface UssdSessionRepository {
    fun canAttemptUssd(): Boolean
    suspend fun sendUssd(request: String, subscriptionId: Int?): Result<String>
    fun launchDialerFallback(request: String)
}

class BridgeUssdSessionRepository(
    private val ussdBridge: UssdBridge,
) : UssdSessionRepository {
    override fun canAttemptUssd(): Boolean = ussdBridge.canAttemptUssd()

    override suspend fun sendUssd(request: String, subscriptionId: Int?): Result<String> {
        return ussdBridge.sendUssdSuspend(request, subscriptionId)
    }

    override fun launchDialerFallback(request: String) {
        ussdBridge.launchDialerFallback(request)
    }
}

