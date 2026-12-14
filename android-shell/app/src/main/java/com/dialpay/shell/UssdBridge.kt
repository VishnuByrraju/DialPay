package com.dialpay.shell

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.telephony.TelephonyManager
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class UssdBridge(private val context: Context) {

    fun hasTelephonyFeature(): Boolean {
        return context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
    }

    fun canAttemptUssd(): Boolean {
        return hasTelephonyFeature() && context.getSystemService(TelephonyManager::class.java) != null
    }

    @SuppressLint("MissingPermission")
    fun sendUssd(request: String, callback: (Result<String>) -> Unit) {
        val telephonyManager = context.getSystemService(TelephonyManager::class.java)
        if (telephonyManager == null) {
            callback(Result.failure(IllegalStateException("TelephonyManager unavailable")))
            return
        }

        val mainHandler = Handler(Looper.getMainLooper())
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
    }

    suspend fun sendUssdSuspend(request: String): Result<String> {
        return suspendCancellableCoroutine { continuation ->
            sendUssd(request) { result ->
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

