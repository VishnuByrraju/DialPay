package com.dialpay.shell

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockCoordinatorTest {

    @Test
    fun starts_locked_when_enabled() {
        val coordinator = AppLockCoordinator(appLockEnabled = true)
        assertTrue(coordinator.isLocked)
    }

    @Test
    fun unlock_and_relock_on_background() {
        val coordinator = AppLockCoordinator(appLockEnabled = true)
        coordinator.onUnlockSuccess()
        assertFalse(coordinator.isLocked)

        coordinator.onAppBackgrounded()
        assertTrue(coordinator.isLocked)
    }

    @Test
    fun disabling_lock_unlocks_immediately() {
        val coordinator = AppLockCoordinator(appLockEnabled = true)
        coordinator.setEnabled(false)
        assertFalse(coordinator.isLocked)
    }
}

