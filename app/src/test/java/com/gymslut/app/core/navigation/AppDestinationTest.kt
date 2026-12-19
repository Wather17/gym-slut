package com.gymslut.app.core.navigation

import com.gymslut.app.R
import com.gymslut.app.feature.bodyweight.BodyMeasurementTab
import org.junit.Assert.assertEquals
import org.junit.Test

class AppDestinationTest {

    @Test
    fun bottomNavTabs_containsExactlyFiveTabsInExpectedOrder() {
        assertEquals(5, BottomNavTabs.size)
        assertEquals(
            listOf(
                AppDestination.Today,
                AppDestination.Plans,
                AppDestination.Catalog,
                AppDestination.Meals,
                AppDestination.History
            ),
            BottomNavTabs.map { it.destination }
        )
        assertEquals(
            listOf(
                R.string.nav_today,
                R.string.nav_plans,
                R.string.nav_catalog,
                R.string.nav_meals,
                R.string.nav_history
            ),
            BottomNavTabs.map { it.labelRes }
        )
    }

    @Test
    fun secondaryDestinations_createExpectedRoutes() {
        assertEquals("settings", AppDestination.Settings.route)
        assertEquals("plan_detail/42", AppDestination.PlanDetail.createRoute(42L))
        assertEquals("workout_editor/7", AppDestination.WorkoutEditor.createRoute(7L))
        assertEquals("active_workout/99", AppDestination.ActiveWorkout.createRoute(99L))
        assertEquals("session_detail/15", AppDestination.SessionDetail.createRoute(15L))
        assertEquals("exercise_history/8", AppDestination.ExerciseHistory.createRoute(8L))
        assertEquals("body_weight", AppDestination.BodyWeight.route)
        assertEquals("body_weight/{tab}", AppDestination.BodyWeight.ROUTE_WITH_TAB)
        assertEquals("body_weight/WAIST", AppDestination.BodyWeight.createRoute(BodyMeasurementTab.WAIST))
        assertEquals("body_weight/WEIGHT", AppDestination.BodyWeight.createRoute(BodyMeasurementTab.WEIGHT))
        assertEquals("academy", AppDestination.Academy.route)
        assertEquals("academy_study", AppDestination.AcademyStudy.route)
        assertEquals("academy_settings", AppDestination.AcademySettings.route)
        assertEquals("debug_tools", AppDestination.DebugTools.route)
        assertEquals("debug_ui_showcase", AppDestination.DebugUiShowcase.route)
    }
}
