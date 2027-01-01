package com.gymslut.app.core.navigation

import com.gymslut.app.core.telemetry.UsageEventType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActiveWorkoutDeepLinkTest {

    @Test
    fun usageEventsMapOnlyStableVisibleRoutes() {
        assertEquals(UsageEventType.SCREEN_TODAY_OPENED, usageEventForRoute(AppDestination.Today.route))
        assertEquals(UsageEventType.SCREEN_PLANS_OPENED, usageEventForRoute(AppDestination.Training.route))
        assertEquals(UsageEventType.SCREEN_PLANS_OPENED, usageEventForRoute(AppDestination.Plans.route))
        assertEquals(UsageEventType.SCREEN_CATALOG_OPENED, usageEventForRoute(AppDestination.Catalog.route))
        assertEquals(UsageEventType.SCREEN_MEAL_OVERVIEW_OPENED, usageEventForRoute(AppDestination.Meals.route))
        assertEquals(UsageEventType.SCREEN_HISTORY_OPENED, usageEventForRoute(AppDestination.Progress.route))
        assertEquals(UsageEventType.SCREEN_HISTORY_OPENED, usageEventForRoute(AppDestination.History.route))
        assertEquals(UsageEventType.SCREEN_HEALTH_OPENED, usageEventForRoute(AppDestination.Health.route))
        assertEquals(UsageEventType.SCREEN_GAMIFICATION_OPENED, usageEventForRoute(AppDestination.Gamification.route))
        assertEquals(
            UsageEventType.SCREEN_PLAN_DETAIL_OPENED,
            usageEventForRoute(AppDestination.PlanDetail.route)
        )
        assertEquals(
            UsageEventType.SCREEN_ACTIVE_WORKOUT_OPENED,
            usageEventForRoute(AppDestination.ActiveWorkout.route)
        )
        assertEquals(
            UsageEventType.SCREEN_BODY_MEASUREMENTS_OPENED,
            usageEventForRoute(AppDestination.BodyWeight.ROUTE_WITH_TAB)
        )
        assertNull(usageEventForRoute(AppDestination.DebugTools.route))
        assertNull(usageEventForRoute(AppDestination.TelemetrySummary.route))
        assertNull(usageEventForRoute(null))
    }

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
