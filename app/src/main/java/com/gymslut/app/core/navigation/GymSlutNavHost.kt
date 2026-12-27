package com.gymslut.app.core.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.gymslut.app.R
import com.gymslut.app.core.debug.DebugToolsEntry
import com.gymslut.app.core.debug.NoOpDebugToolsEntry
import com.gymslut.app.core.telemetry.NoOpUsageTelemetry
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.core.telemetry.UsageTelemetry
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutBottomBar
import com.gymslut.app.core.designsystem.components.GymSlutBottomNavItem
import com.gymslut.app.core.designsystem.components.GymSlutTopBar
import com.gymslut.app.core.designsystem.components.GymSlutWordmark
import com.gymslut.app.feature.academy.AcademyDashboardScreen
import com.gymslut.app.feature.academy.AcademySettingsScreen
import com.gymslut.app.feature.academy.AcademyStudyScreen
import com.gymslut.app.feature.bodyweight.BodyWeightScreen
import com.gymslut.app.feature.catalog.CatalogScreen
import com.gymslut.app.feature.gamification.GamificationScreen
import com.gymslut.app.feature.health.HealthScreen
import com.gymslut.app.feature.history.ExerciseHistoryScreen
import com.gymslut.app.feature.history.HistoryScreen
import com.gymslut.app.feature.history.SessionDetailScreen
import com.gymslut.app.feature.meals.MealOptionEditorScreen
import com.gymslut.app.feature.meals.MealPlanDetailScreen
import com.gymslut.app.feature.meals.MealsHubScreen
import com.gymslut.app.feature.plans.PlanDetailScreen
import com.gymslut.app.feature.plans.PlansScreen
import com.gymslut.app.feature.plans.WorkoutEditorScreen
import com.gymslut.app.feature.progress.ProgressHubScreen
import com.gymslut.app.feature.settings.SettingsScreen
import com.gymslut.app.feature.today.TodayScreen
import com.gymslut.app.feature.training.TrainingHubScreen
import com.gymslut.app.feature.workout.ActiveWorkoutScreen

internal fun shouldNavigateToActiveWorkout(
    currentRoute: String?,
    currentSessionId: Long?,
    requestedSessionId: Long
): Boolean = currentRoute != AppDestination.ActiveWorkout.route || currentSessionId != requestedSessionId

internal fun shouldShowSettingsAction(route: String?, isTopLevelTab: Boolean): Boolean =
    isTopLevelTab || route == AppDestination.Gamification.route

internal fun resolveTopBarGamificationLevel(
    isLoading: Boolean,
    isEnabled: Boolean,
    level: Int?
): Int? = if (!isLoading && isEnabled) level else null

internal fun usageEventForRoute(route: String?): UsageEventType? = when (route) {
    AppDestination.Today.route -> UsageEventType.SCREEN_TODAY_OPENED
    AppDestination.Training.route,
    AppDestination.Plans.route -> UsageEventType.SCREEN_PLANS_OPENED
    AppDestination.PlanDetail.route -> UsageEventType.SCREEN_PLAN_DETAIL_OPENED
    AppDestination.WorkoutEditor.route -> UsageEventType.SCREEN_WORKOUT_EDITOR_OPENED
    AppDestination.ActiveWorkout.route -> UsageEventType.SCREEN_ACTIVE_WORKOUT_OPENED
    AppDestination.Catalog.route -> UsageEventType.SCREEN_CATALOG_OPENED
    AppDestination.Meals.route -> UsageEventType.SCREEN_MEALS_OPENED
    AppDestination.MealPlanDetail.route -> UsageEventType.SCREEN_MEAL_PLAN_DETAIL_OPENED
    AppDestination.MealOptionEditor.route -> UsageEventType.SCREEN_MEAL_OPTION_EDITOR_OPENED
    AppDestination.Progress.route,
    AppDestination.History.route -> UsageEventType.SCREEN_HISTORY_OPENED
    AppDestination.SessionDetail.route -> UsageEventType.SCREEN_SESSION_DETAIL_OPENED
    AppDestination.ExerciseHistory.route -> UsageEventType.SCREEN_EXERCISE_HISTORY_OPENED
    AppDestination.BodyWeight.route,
    AppDestination.BodyWeight.ROUTE_WITH_TAB -> UsageEventType.SCREEN_BODY_MEASUREMENTS_OPENED
    AppDestination.Academy.route -> UsageEventType.SCREEN_ACADEMY_OPENED
    AppDestination.AcademyStudy.route -> UsageEventType.SCREEN_ACADEMY_STUDY_OPENED
    AppDestination.AcademySettings.route -> UsageEventType.SCREEN_ACADEMY_SETTINGS_OPENED
    AppDestination.Gamification.route -> UsageEventType.SCREEN_GAMIFICATION_OPENED
    AppDestination.Health.route -> UsageEventType.SCREEN_HEALTH_OPENED
    AppDestination.Settings.route -> UsageEventType.SCREEN_SETTINGS_OPENED
    else -> null
}

/**
 * Shell principal com barra de navegação inferior de 4 abas e rotas secundárias.
 */
@Composable
fun GymSlutAppShell(
    debugToolsEntry: DebugToolsEntry = NoOpDebugToolsEntry,
    usageTelemetry: UsageTelemetry = NoOpUsageTelemetry,
    gamificationLevel: Int? = null,
    openActiveWorkoutSessionId: Long? = null,
    onActiveWorkoutNavigationConsumed: (Long) -> Unit = {},
    openReminderRoute: String? = null,
    onReminderNavigationConsumed: (String) -> Unit = {}
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val currentRoute = currentDestination?.route
    val currentUsageEvent = usageEventForRoute(currentRoute)
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val isTopLevelTab = BottomNavTabs.any { it.destination.route == currentRoute }

    LaunchedEffect(backStackEntry?.id, currentUsageEvent) {
        if (currentUsageEvent != null) usageTelemetry.record(currentUsageEvent)
    }

    LaunchedEffect(openActiveWorkoutSessionId) {
        val sessionId = openActiveWorkoutSessionId ?: return@LaunchedEffect
        val currentEntry = navController.currentBackStackEntry
        val currentSessionId = currentEntry?.arguments?.getLong("sessionId")
        if (shouldNavigateToActiveWorkout(currentEntry?.destination?.route, currentSessionId, sessionId)) {
            navController.navigate(AppDestination.ActiveWorkout.createRoute(sessionId)) {
                popUpTo(navController.graph.findStartDestination().id)
                launchSingleTop = true
            }
        }
        onActiveWorkoutNavigationConsumed(sessionId)
    }

    LaunchedEffect(openReminderRoute) {
        val route = openReminderRoute ?: return@LaunchedEffect
        runCatching {
            if (navController.currentDestination?.route != route) {
                navController.navigate(route) { launchSingleTop = true }
            }
        }
        onReminderNavigationConsumed(route)
    }

    val topBarTitle = when (currentRoute) {
        AppDestination.Today.route -> stringResource(R.string.nav_today)
        AppDestination.Training.route -> stringResource(R.string.nav_training)
        AppDestination.Plans.route -> stringResource(R.string.nav_plans)
        AppDestination.Catalog.route -> stringResource(R.string.nav_catalog)
        AppDestination.Meals.route -> stringResource(R.string.nav_meals)
        AppDestination.Progress.route -> stringResource(R.string.nav_progress)
        AppDestination.History.route -> stringResource(R.string.nav_history)
        AppDestination.Settings.route -> stringResource(R.string.nav_settings)
        AppDestination.PlanDetail.route -> stringResource(R.string.nav_plan_detail)
        AppDestination.WorkoutEditor.route -> stringResource(R.string.nav_workout_editor)
        AppDestination.ActiveWorkout.route -> stringResource(R.string.nav_active_workout)
        AppDestination.SessionDetail.route -> stringResource(R.string.nav_session_detail)
        AppDestination.ExerciseHistory.route -> stringResource(R.string.nav_exercise_history)
        AppDestination.BodyWeight.route,
        AppDestination.BodyWeight.ROUTE_WITH_TAB -> stringResource(R.string.nav_body_weight)
        AppDestination.MealPlanDetail.route -> stringResource(R.string.nav_meal_plan_detail)
        AppDestination.MealOptionEditor.route -> stringResource(R.string.nav_meal_option_editor)
        AppDestination.Academy.route -> stringResource(R.string.nav_academy)
        AppDestination.AcademyStudy.route -> stringResource(R.string.nav_academy_study)
        AppDestination.AcademySettings.route -> stringResource(R.string.nav_academy_settings)
        AppDestination.Gamification.route -> stringResource(R.string.nav_gamification)
        AppDestination.Health.route -> stringResource(R.string.nav_health)
        AppDestination.TelemetrySummary.route -> stringResource(R.string.nav_telemetry_summary)
        AppDestination.DebugTools.route -> stringResource(R.string.nav_debug_tools)
        AppDestination.DebugUiShowcase.route -> stringResource(R.string.nav_debug_ui_showcase)
        else -> stringResource(R.string.app_name)
    }

    Scaffold(
        containerColor = GymSlutTheme.colors.background,
        topBar = {
            GymSlutTopBar(
                title = {
                    if (currentRoute == AppDestination.Today.route) {
                        GymSlutWordmark()
                    } else {
                        Text(
                            text = topBarTitle,
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                },
                showBackButton = !isTopLevelTab,
                backContentDescription = stringResource(R.string.action_back),
                onBackClick = { backDispatcher?.onBackPressed() ?: navController.popBackStack() },
                showSettingsAction = shouldShowSettingsAction(currentRoute, isTopLevelTab),
                settingsContentDescription = stringResource(R.string.nav_settings),
                onSettingsClick = {
                    navController.navigate(AppDestination.Settings.route) {
                        launchSingleTop = true
                    }
                },
                gamificationLevel = if (isTopLevelTab) gamificationLevel else null,
                gamificationLabel = gamificationLevel?.let {
                    stringResource(R.string.topbar_gamification_level, it)
                }.orEmpty(),
                gamificationContentDescription = gamificationLevel?.let {
                    stringResource(R.string.topbar_gamification_cd, it)
                }.orEmpty(),
                onGamificationClick = {
                    navController.navigate(AppDestination.Gamification.route) {
                        launchSingleTop = true
                    }
                }
            )
        },
        bottomBar = {
            if (isTopLevelTab) {
                val navItems = BottomNavTabs.map { tab ->
                    val selected = currentDestination
                        ?.hierarchy
                        ?.any { it.route == tab.destination.route } == true
                    GymSlutBottomNavItem(
                        route = tab.destination.route,
                        label = stringResource(tab.labelRes),
                        icon = tab.icon,
                        selected = selected,
                        onClick = {
                            navController.navigate(tab.destination.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
                GymSlutBottomBar(items = navItems)
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            debugToolsEntry.ActiveOverridesBanner(
                onOpenDebugTools = {
                    if (currentRoute != AppDestination.DebugTools.route) {
                        navController.navigate(AppDestination.DebugTools.route) {
                            launchSingleTop = true
                        }
                    }
                }
            )
            NavHost(
                navController = navController,
                startDestination = AppDestination.Today.route,
                modifier = Modifier.weight(1f)
            ) {
            composable(AppDestination.Today.route) {
                TodayScreen(
                    onNavigateToPlans = {
                        navController.navigate(AppDestination.Training.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onNavigateToMeals = {
                        navController.navigate(AppDestination.Meals.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenActiveSession = { sessionId ->
                        navController.navigate(AppDestination.ActiveWorkout.createRoute(sessionId)) {
                            launchSingleTop = true
                        }
                    },
                    onOpenBodyWeight = {
                        navController.navigate(AppDestination.BodyWeight.route) {
                            launchSingleTop = true
                        }
                    },
                    onOpenAcademy = {
                        navController.navigate(AppDestination.Academy.route) {
                            launchSingleTop = true
                        }
                    },
                    onOpenGamification = {
                        navController.navigate(AppDestination.Gamification.route) {
                            launchSingleTop = true
                        }
                    },
                    onOpenHealth = {
                        navController.navigate(AppDestination.Health.route) {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(AppDestination.Training.route) {
                TrainingHubScreen(
                    onOpenPlan = { planId ->
                        navController.navigate(AppDestination.PlanDetail.createRoute(planId)) {
                            launchSingleTop = true
                        }
                    },
                    onOpenAcademyStudy = {
                        navController.navigate(AppDestination.AcademyStudy.route) {
                            launchSingleTop = true
                        }
                    },
                    onOpenAcademySettings = {
                        navController.navigate(AppDestination.AcademySettings.route) {
                            launchSingleTop = true
                        }
                    },
                    onSubTabViewed = { event -> usageTelemetry.record(event) }
                )
            }
            composable(AppDestination.Progress.route) {
                ProgressHubScreen(
                    onOpenSessionDetail = { sessionId ->
                        navController.navigate(AppDestination.SessionDetail.createRoute(sessionId)) {
                            launchSingleTop = true
                        }
                    },
                    onOpenExerciseHistory = { exerciseId ->
                        navController.navigate(AppDestination.ExerciseHistory.createRoute(exerciseId)) {
                            launchSingleTop = true
                        }
                    },
                    onOpenSettings = {
                        navController.navigate(AppDestination.Settings.route) {
                            launchSingleTop = true
                        }
                    },
                    onSubTabViewed = { event -> usageTelemetry.record(event) }
                )
            }
            composable(AppDestination.Health.route) {
                HealthScreen(
                    onOpenSettings = {
                        navController.navigate(AppDestination.Settings.route) {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(AppDestination.Gamification.route) {
                GamificationScreen(
                    onOpenSettings = {
                        navController.navigate(AppDestination.Settings.route) {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(AppDestination.Plans.route) {
                PlansScreen(
                    onOpenPlan = { planId ->
                        navController.navigate(AppDestination.PlanDetail.createRoute(planId)) {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(
                route = AppDestination.PlanDetail.route,
                arguments = listOf(navArgument("planId") { type = NavType.LongType })
            ) {
                PlanDetailScreen(
                    onOpenWorkoutEditor = { templateId ->
                        navController.navigate(AppDestination.WorkoutEditor.createRoute(templateId)) {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(
                route = AppDestination.WorkoutEditor.route,
                arguments = listOf(navArgument("workoutTemplateId") { type = NavType.LongType })
            ) {
                WorkoutEditorScreen()
            }
            composable(
                route = AppDestination.ActiveWorkout.route,
                arguments = listOf(navArgument("sessionId") { type = NavType.LongType })
            ) {
                ActiveWorkoutScreen(
                    onFinished = { navController.popBackStack() },
                    onDiscarded = { navController.popBackStack() },
                    onNavigateBack = { navController.popBackStack() },
                    onOpenExerciseHistory = { exerciseId ->
                        navController.navigate(AppDestination.ExerciseHistory.createRoute(exerciseId)) {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(AppDestination.Catalog.route) {
                CatalogScreen(
                    onOpenAcademy = {
                        navController.navigate(AppDestination.Academy.route) {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(AppDestination.Academy.route) {
                AcademyDashboardScreen(
                    onStartStudy = {
                        navController.navigate(AppDestination.AcademyStudy.route) {
                            launchSingleTop = true
                        }
                    },
                    onOpenSettings = {
                        navController.navigate(AppDestination.AcademySettings.route) {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(AppDestination.AcademyStudy.route) {
                AcademyStudyScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenSettings = {
                        navController.navigate(AppDestination.AcademySettings.route) {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(AppDestination.AcademySettings.route) {
                AcademySettingsScreen()
            }
            composable(AppDestination.Meals.route) {
                MealsHubScreen(
                    onOpenMealPlan = { planId ->
                        navController.navigate(AppDestination.MealPlanDetail.createRoute(planId)) {
                            launchSingleTop = true
                        }
                    },
                    onSubTabViewed = { event -> usageTelemetry.record(event) }
                )
            }
            composable(
                route = AppDestination.MealPlanDetail.route,
                arguments = listOf(navArgument("mealPlanId") { type = NavType.LongType })
            ) {
                MealPlanDetailScreen(
                    onEditOption = { slotId, optionId ->
                        navController.navigate(
                            AppDestination.MealOptionEditor.createRoute(slotId, optionId ?: -1L)
                        ) {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(
                route = AppDestination.MealOptionEditor.route,
                arguments = listOf(
                    navArgument("mealSlotId") { type = NavType.LongType },
                    navArgument("optionId") { type = NavType.LongType }
                )
            ) {
                MealOptionEditorScreen(
                    onSaved = { navController.popBackStack() }
                )
            }
            composable(AppDestination.History.route) {
                HistoryScreen(
                    onOpenSessionDetail = { sessionId ->
                        navController.navigate(AppDestination.SessionDetail.createRoute(sessionId)) {
                            launchSingleTop = true
                        }
                    },
                    onOpenExerciseHistory = { exerciseId ->
                        navController.navigate(AppDestination.ExerciseHistory.createRoute(exerciseId)) {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(AppDestination.BodyWeight.route) {
                BodyWeightScreen()
            }
            composable(
                route = AppDestination.BodyWeight.ROUTE_WITH_TAB,
                arguments = listOf(navArgument("tab") { type = NavType.StringType })
            ) {
                BodyWeightScreen()
            }
            composable(
                route = AppDestination.SessionDetail.route,
                arguments = listOf(navArgument("sessionId") { type = NavType.LongType })
            ) {
                SessionDetailScreen(
                    onOpenExerciseHistory = { exerciseId ->
                        navController.navigate(AppDestination.ExerciseHistory.createRoute(exerciseId)) {
                            launchSingleTop = true
                        }
                    },
                    onDeleted = { navController.popBackStack() }
                )
            }
            composable(
                route = AppDestination.ExerciseHistory.route,
                arguments = listOf(navArgument("exerciseId") { type = NavType.LongType })
            ) {
                ExerciseHistoryScreen()
            }
            composable(AppDestination.Settings.route) {
                SettingsScreen(
                    showDebugTools = debugToolsEntry.isAvailable,
                    onOpenDebugTools = {
                        navController.navigate(AppDestination.DebugTools.route) {
                            launchSingleTop = true
                        }
                    },
                    onOpenBodyMeasurementReminders = {
                        navController.navigate(AppDestination.BodyWeight.route) {
                            launchSingleTop = true
                        }
                    },
                    onOpenHealth = {
                        navController.navigate(AppDestination.Health.route) {
                            launchSingleTop = true
                        }
                    },
                    onOpenTelemetrySummary = {
                        navController.navigate(AppDestination.TelemetrySummary.route) {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(AppDestination.TelemetrySummary.route) {
                com.gymslut.app.feature.telemetry.TelemetrySummaryScreen()
            }
            if (debugToolsEntry.isAvailable) {
                composable(AppDestination.DebugTools.route) {
                    debugToolsEntry.DebugToolsScreen(
                        onOpenUiShowcase = {
                            navController.navigate(AppDestination.DebugUiShowcase.route) {
                                launchSingleTop = true
                            }
                        }
                    )
                }
                composable(AppDestination.DebugUiShowcase.route) {
                    debugToolsEntry.DebugUiShowcaseScreen()
                }
            }
        }
        }
    }
}
