package com.gymslut.app.core.notification

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationRepostGuardTest {
    @Test
    fun limitsBurstAndAllowsAgainAfterWindowOrReset() {
        var now = 0L
        val guard = NotificationRepostGuard(nowMillis = { now })

        assertTrue(guard.allowRepost())
        assertTrue(guard.allowRepost())
        assertTrue(guard.allowRepost())
        assertFalse(guard.allowRepost())

        now = 5_000L
        assertTrue(guard.allowRepost())
        guard.reset()
        assertTrue(guard.allowRepost())
    }
}
