package com.gymslut.app.core.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.ui.graphics.vector.ImageVector
import com.gymslut.app.R
import com.gymslut.app.feature.bodyweight.BodyMeasurementTab

/**
 * Destinos de navegação principais e secundários do Gym Slut.
 *
 * Rotas legadas de primeiro nível (`plans`, `catalog`, `academy`, `history`, `body_weight`,
 * `health`, `gamification`) permanecem registradas no `NavHost` para compatibilidade total
 * com deep links, lembretes e notificações.
 */
sealed class AppDestination(val route: String) {
    data object Today : AppDestination("today")
    data object Training : AppDestination("training")
    data object Plans : AppDestination("plans")
    data object Catalog : AppDestination("catalog")
    data object Meals : AppDestination("meals")
    data object Progress : AppDestination("progress")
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
    data object TelemetrySummary : AppDestination("telemetry_summary")
    data object DebugTools : AppDestination("debug_tools")
    data object DebugUiShowcase : AppDestination("debug_ui_showcase")
}

val AllowedReminderDeepLinkRoutes: Set<String> = setOf(
    AppDestination.BodyWeight.route,
    AppDestination.BodyWeight.createRoute(BodyMeasurementTab.WEIGHT),
    AppDestination.BodyWeight.createRoute(BodyMeasurementTab.WAIST),
    AppDestination.Academy.route
)

fun isAllowedReminderDeepLinkRoute(route: String?): Boolean =
    route != null && route in AllowedReminderDeepLinkRoutes

fun shouldNavigateToReminderRoute(
    currentRoute: String?,
    currentTabArg: String?,
    targetRoute: String
): Boolean {
    if (!isAllowedReminderDeepLinkRoute(targetRoute)) return false
    if (currentRoute == targetRoute) return false
    if (currentRoute == AppDestination.BodyWeight.ROUTE_WITH_TAB &&
        targetRoute.startsWith("${AppDestination.BodyWeight.route}/")
    ) {
        val targetTab = targetRoute.substringAfter("${AppDestination.BodyWeight.route}/")
        if (currentTabArg == targetTab) return false
    }
    return true
}

/**
 * Representa uma aba fixa da barra de navegação inferior.
 */
data class BottomNavTab(
    val destination: AppDestination,
    @StringRes val labelRes: Int,
    val icon: ImageVector
)

/**
 * As 4 abas lógicas oficiais da barra de navegação inferior, organizadas pela intenção do usuário.
 *
 * | Aba | Pergunta central | O que entra | O que **não** entra |
 * |---|---|---|---|
 * | **Hoje** ([AppDestination.Today]) | *"O que eu faço agora?"* | Hero do treino do dia (ou sessão ativa), resumo rápido de dieta, saúde, cards vencidos da Academy e atalho discreto de sequência. | Cadastros, listas completas ou configurações. |
 * | **Treino** ([AppDestination.Training]) | *"Meus treinos e biblioteca"* | Planos, divisões, editor, import JSON, Biblioteca (Exercícios & Aparelhos) e Gym Academy. | Métricas de saúde, medidas corporais ou dieta. |
 * | **Dieta** ([AppDestination.Meals]) | *"Minha alimentação"* | Planos alimentares, compras, orçamento e catálogo de alimentos. | Treinos, fichas ou histórico de cargas. |
 * | **Progresso** ([AppDestination.Progress]) | *"Estou evoluindo?"* | Histórico de sessões, PRs, medidas (peso/cintura), saúde (sono/passos/hidratação) e gamificação (nível/XP/conquistas). | Edição de fichas ou cadastros de dieta. |
 *
 * `Configurações` ([AppDestination.Settings]) permanece no ícone `⚙` da `TopBar`.
 * Toda nova feature visível deve declarar pertencimento explícito a uma dessas 4 abas (ou `Configurações`).
 */
val BottomNavTabs: List<BottomNavTab> = listOf(
    BottomNavTab(
        destination = AppDestination.Today,
        labelRes = R.string.nav_today,
        icon = Icons.Outlined.CalendarToday
    ),
    BottomNavTab(
        destination = AppDestination.Training,
        labelRes = R.string.nav_training,
        icon = Icons.Outlined.FitnessCenter
    ),
    BottomNavTab(
        destination = AppDestination.Meals,
        labelRes = R.string.nav_meals,
        icon = Icons.Outlined.RestaurantMenu
    ),
    BottomNavTab(
        destination = AppDestination.Progress,
        labelRes = R.string.nav_progress,
        icon = Icons.Outlined.ShowChart
    )
)
