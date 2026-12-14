package com.dialpay.shell

class AppLockCoordinator(
    appLockEnabled: Boolean,
) {
    private var enabled: Boolean = appLockEnabled

    var isLocked: Boolean = appLockEnabled
        private set

    fun setEnabled(value: Boolean) {
        enabled = value
        if (!enabled) {
            isLocked = false
        }
    }

    fun onAppBackgrounded() {
        if (enabled) {
            isLocked = true
        }
    }

    fun onUnlockSuccess() {
        isLocked = false
    }
}

