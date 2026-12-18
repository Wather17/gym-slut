package com.gymslut.app.core.notification

import org.junit.Assert.assertTrue
import org.junit.Test

class RestTimerServiceControllerTest {
    @Test
    fun defaultTryStartDelegatesToStart() {
        var startCalls = 0
        val controller = object : RestTimerServiceController {
            override fun start() {
                startCalls++
            }

            override fun stop() = Unit
        }

        assertTrue(controller.tryStart())
        assertTrue(startCalls == 1)
    }

    @Test
    fun injectedRepostGuardHasWorkingWindowGuard() {
        assertTrue(WorkoutNotificationRepostGuard().guard.allowRepost())
    }
}
