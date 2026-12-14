package com.dialpay.shell

fun resolveSubscriptionForRequest(
    preferredSubscriptionId: Int?,
    activeSubscriptions: List<SimSubscription>,
): Int? {
    if (preferredSubscriptionId == null) return null
    val exists = activeSubscriptions.any { it.subscriptionId == preferredSubscriptionId }
    return if (exists) preferredSubscriptionId else null
}

fun formatSelectedSimLabel(
    preferredSubscriptionId: Int?,
    activeSubscriptions: List<SimSubscription>,
): String {
    if (preferredSubscriptionId == null) return "Auto"
    val chosen = activeSubscriptions.firstOrNull { it.subscriptionId == preferredSubscriptionId }
    return if (chosen != null) {
        "${chosen.label} (SIM ${chosen.slotIndex + 1})"
    } else {
        "SIM #$preferredSubscriptionId"
    }
}

