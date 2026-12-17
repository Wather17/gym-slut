package com.gymslut.app.core.navigation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActiveWorkoutDeepLinkTest {

    @Test
    fun sameActiveSessionDoesNotAddAnotherRoute() {
        assertFalse(
            shouldNavigateToActiveWorkout(
                currentRoute = AppDestination.ActiveWorkout.route,
                currentSessionId = 42L,
                requestedSessionId = 42L
            )
        )
    }

    @Test
    fun differentSessionOrDestinationNavigatesToRequestedSession() {
        assertTrue(
            shouldNavigateToActiveWorkout(
                currentRoute = AppDestination.ActiveWorkout.route,
                currentSessionId = 41L,
                requestedSessionId = 42L
            )
        )
        assertTrue(
            shouldNavigateToActiveWorkout(
                currentRoute = AppDestination.Today.route,
                currentSessionId = null,
                requestedSessionId = 42L
            )
        )
    }
}
