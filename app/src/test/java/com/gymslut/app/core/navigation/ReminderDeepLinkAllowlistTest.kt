package com.gymslut.app.core.navigation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderDeepLinkAllowlistTest {

    @Test
    fun isAllowedReminderDeepLinkRoute_acceptsOnlyConfiguredReminderDestinations() {
        assertTrue(isAllowedReminderDeepLinkRoute("body_weight"))
        assertTrue(isAllowedReminderDeepLinkRoute("body_weight/WEIGHT"))
        assertTrue(isAllowedReminderDeepLinkRoute("body_weight/WAIST"))
        assertTrue(isAllowedReminderDeepLinkRoute("academy"))

        assertFalse(isAllowedReminderDeepLinkRoute(null))
        assertFalse(isAllowedReminderDeepLinkRoute(""))
        assertFalse(isAllowedReminderDeepLinkRoute("debug_tools"))
        assertFalse(isAllowedReminderDeepLinkRoute("debug_ui_showcase"))
        assertFalse(isAllowedReminderDeepLinkRoute("active_workout/1"))
        assertFalse(isAllowedReminderDeepLinkRoute("session_detail/1"))
        assertFalse(isAllowedReminderDeepLinkRoute("body_weight/UNKNOWN"))
        assertFalse(isAllowedReminderDeepLinkRoute("settings"))
    }

    @Test
    fun shouldNavigateToReminderRoute_dedupesParameterizedBodyWeightRoute() {
        assertFalse(
            shouldNavigateToReminderRoute(
                currentRoute = AppDestination.BodyWeight.ROUTE_WITH_TAB,
                currentTabArg = "WAIST",
                targetRoute = "body_weight/WAIST"
            )
        )
        assertTrue(
            shouldNavigateToReminderRoute(
                currentRoute = AppDestination.BodyWeight.ROUTE_WITH_TAB,
                currentTabArg = "WAIST",
                targetRoute = "body_weight/WEIGHT"
            )
        )
        assertFalse(
            shouldNavigateToReminderRoute(
                currentRoute = "academy",
                currentTabArg = null,
                targetRoute = "academy"
            )
        )
        assertFalse(
            shouldNavigateToReminderRoute(
                currentRoute = "today",
                currentTabArg = null,
                targetRoute = "debug_tools"
            )
        )
    }
}
