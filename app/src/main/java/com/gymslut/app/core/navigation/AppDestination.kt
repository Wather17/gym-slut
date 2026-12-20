package com.gymslut.app.core.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.ui.graphics.vector.ImageVector
import com.gymslut.app.R
import com.gymslut.app.feature.bodyweight.BodyMeasurementTab

/**
 * Destinos de navegação principais e secundários do Gym Slut.
 */
sealed class AppDestination(val route: String) {
    data object Today : AppDestination("today")
    data object Plans : AppDestination("plans")
    data object Catalog : AppDestination("catalog")
    data object Meals : AppDestination("meals")
    data object History : AppDestination("history")
    data object Settings : AppDestination("settings")
    data object PlanDetail : AppDestination("plan_detail/{planId}") {
        fun createRoute(planId: Long): String = "plan_detail/$planId"
    }
    data object WorkoutEditor : AppDestination("workout_editor/{workoutTemplateId}") {
        fun createRoute(workoutTemplateId: Long): String = "workout_editor/$workoutTemplateId"
    }
    data object ActiveWorkout : AppDestination("active_workout/{sessionId}") {
        fun createRoute(sessionId: Long): String = "active_workout/$sessionId"
    }
    data object SessionDetail : AppDestination("session_detail/{sessionId}") {
        fun createRoute(sessionId: Long): String = "session_detail/$sessionId"
    }
    data object ExerciseHistory : AppDestination("exercise_history/{exerciseId}") {
        fun createRoute(exerciseId: Long): String = "exercise_history/$exerciseId"
    }
    data object BodyWeight : AppDestination("body_weight") {
        const val ROUTE_WITH_TAB = "body_weight/{tab}"
        fun createRoute(tab: BodyMeasurementTab): String = "body_weight/${tab.name}"
    }
    data object MealPlanDetail : AppDestination("meal_plan_detail/{mealPlanId}") {
        fun createRoute(mealPlanId: Long): String = "meal_plan_detail/$mealPlanId"
    }
    data object MealOptionEditor : AppDestination("meal_option_editor/{mealSlotId}/{optionId}") {
        fun createRoute(mealSlotId: Long, optionId: Long = -1L): String =
            "meal_option_editor/$mealSlotId/$optionId"
    }
    data object Academy : AppDestination("academy")
    data object AcademyStudy : AppDestination("academy_study")
    data object AcademySettings : AppDestination("academy_settings")
    data object Gamification : AppDestination("gamification")
    data object Health : AppDestination("health")
    data object DebugTools : AppDestination("debug_tools")
    data object DebugUiShowcase : AppDestination("debug_ui_showcase")
}

/**
 * Representa uma aba fixa da barra de navegação inferior.
 */
data class BottomNavTab(
    val destination: AppDestination,
    @StringRes val labelRes: Int,
    val icon: ImageVector
)

val BottomNavTabs: List<BottomNavTab> = listOf(
    BottomNavTab(
        destination = AppDestination.Today,
        labelRes = R.string.nav_today,
        icon = Icons.Outlined.CalendarToday
    ),
    BottomNavTab(
        destination = AppDestination.Plans,
        labelRes = R.string.nav_plans,
        icon = Icons.AutoMirrored.Outlined.ListAlt
    ),
    BottomNavTab(
        destination = AppDestination.Catalog,
        labelRes = R.string.nav_catalog,
        icon = Icons.Outlined.FitnessCenter
    ),
    BottomNavTab(
        destination = AppDestination.Meals,
        labelRes = R.string.nav_meals,
        icon = Icons.Outlined.RestaurantMenu
    ),
    BottomNavTab(
        destination = AppDestination.History,
        labelRes = R.string.nav_history,
        icon = Icons.Outlined.History
    )
)
