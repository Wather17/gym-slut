package com.gymslut.app.core.navigation

import com.gymslut.app.R
import com.gymslut.app.feature.bodyweight.BodyMeasurementTab
import com.gymslut.app.feature.progress.ProgressHubTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppDestinationTest {

    @Test
    fun bottomNavTabs_containsExactlyFourLogicalTabsInExpectedOrder() {
        assertEquals(4, BottomNavTabs.size)
        assertEquals(
            listOf(
                AppDestination.Today,
                AppDestination.Training,
                AppDestination.Meals,
                AppDestination.Progress
            ),
            BottomNavTabs.map { it.destination }
        )
        assertEquals(
            listOf(
                R.string.nav_today,
                R.string.nav_training,
                R.string.nav_meals,
                R.string.nav_progress
            ),
            BottomNavTabs.map { it.labelRes }
        )
    }

    @Test
    fun secondaryAndLegacyDestinations_preserveExpectedRoutes() {
        assertEquals("training", AppDestination.Training.route)
        assertEquals("progress", AppDestination.Progress.route)
        assertEquals("plans", AppDestination.Plans.route)
        assertEquals("catalog", AppDestination.Catalog.route)
        assertEquals("meals", AppDestination.Meals.route)
        assertEquals("history", AppDestination.History.route)
        assertEquals("health", AppDestination.Health.route)
        assertEquals("gamification", AppDestination.Gamification.route)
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

    @Test
    fun progressHubTab_containsHistoryBodyWeightAndHealthWithoutGamification() {
        assertEquals(
            listOf(
                ProgressHubTab.HISTORY,
                ProgressHubTab.BODY_WEIGHT,
                ProgressHubTab.HEALTH
            ),
            ProgressHubTab.entries
        )
    }

    @Test
    fun shouldShowSettingsAction_allowsTopLevelTabsAndGamificationOnly() {
        assertTrue(shouldShowSettingsAction(AppDestination.Today.route, isTopLevelTab = true))
        assertTrue(shouldShowSettingsAction(AppDestination.Gamification.route, isTopLevelTab = false))
        assertFalse(shouldShowSettingsAction(AppDestination.Settings.route, isTopLevelTab = false))
        assertFalse(shouldShowSettingsAction(AppDestination.PlanDetail.route, isTopLevelTab = false))
    }

    @Test
    fun resolveTopBarGamificationLevel_hidesWhileLoadingOrDisabled() {
        assertNull(resolveTopBarGamificationLevel(isLoading = true, isEnabled = true, level = 12))
        assertNull(resolveTopBarGamificationLevel(isLoading = false, isEnabled = false, level = 12))
        assertNull(resolveTopBarGamificationLevel(isLoading = false, isEnabled = true, level = null))
        assertEquals(12, resolveTopBarGamificationLevel(isLoading = false, isEnabled = true, level = 12))
    }
}
