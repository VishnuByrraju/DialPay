package com.dialpay.shell

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class SimSubscription(
    val subscriptionId: Int,
    val slotIndex: Int,
    val label: String,
)

class UssdBridge(private val context: Context) {

    fun hasTelephonyFeature(): Boolean {
        return context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
    }

    fun canAttemptUssd(): Boolean {
        return hasTelephonyFeature() && context.getSystemService(TelephonyManager::class.java) != null
    }

    @SuppressLint("MissingPermission")
    fun listActiveSubscriptions(): List<SimSubscription> {
        val subscriptionManager = context.getSystemService(SubscriptionManager::class.java)
            ?: return emptyList()

        val active = try {
            subscriptionManager.activeSubscriptionInfoList ?: emptyList()
        } catch (_: SecurityException) {
            return emptyList()
        }

        return active.map { info ->
            val display = info.displayName?.toString()?.trim().orEmpty()
            val carrier = info.carrierName?.toString()?.trim().orEmpty()
            val label = when {
                display.isNotBlank() -> display
                carrier.isNotBlank() -> carrier
                else -> "SIM ${info.simSlotIndex + 1}"
            }
            SimSubscription(
                subscriptionId = info.subscriptionId,
                slotIndex = info.simSlotIndex,
                label = label,
            )
        }.sortedBy { it.slotIndex }
    }

    @SuppressLint("MissingPermission")
    fun sendUssd(
        request: String,
        subscriptionId: Int? = null,
        callback: (Result<String>) -> Unit,
    ) {
        val baseTelephonyManager = context.getSystemService(TelephonyManager::class.java)
        if (baseTelephonyManager == null) {
            callback(Result.failure(IllegalStateException("TelephonyManager unavailable")))
            return
        }

        val telephonyManager = if (subscriptionId != null) {
            baseTelephonyManager.createForSubscriptionId(subscriptionId)
        } else {
            baseTelephonyManager
        }

        val mainHandler = Handler(Looper.getMainLooper())
        try {
            telephonyManager.sendUssdRequest(
                request,
                object : TelephonyManager.UssdResponseCallback() {
                    override fun onReceiveUssdResponse(
                        telephonyManager: TelephonyManager,
                        request: String,
                        response: CharSequence
                    ) {
                        callback(Result.success(response.toString()))
                    }

                    override fun onReceiveUssdResponseFailed(
                        telephonyManager: TelephonyManager,
                        request: String,
                        failureCode: Int
                    ) {
                        callback(
                            Result.failure(
                                IllegalStateException("USSD failed with code $failureCode")
                            )
                        )
                    }
                },
                mainHandler
            )
        } catch (error: Throwable) {
            callback(Result.failure(error))
        }
    }

    suspend fun sendUssdSuspend(request: String, subscriptionId: Int? = null): Result<String> {
        return suspendCancellableCoroutine { continuation ->
            sendUssd(request, subscriptionId) { result ->
                continuation.resume(result)
            }
        }
    }

    fun launchDialerFallback(request: String) {
        val encoded = Uri.encode(request)
        val intent = Intent(Intent.ACTION_DIAL).apply {
            data = Uri.parse("tel:$encoded")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

