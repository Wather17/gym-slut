package com.gymslut.app.feature.today

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasScrollAction
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.feature.gamification.GamificationTodayCardState
import com.gymslut.app.feature.health.HealthTodayCardState
import com.gymslut.app.feature.meals.MealTodaySummaryState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "pt-rBR-w384dp-h1600dp-xxhdpi")
class TodayHierarchyRegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun todayScreen_ordersHealthFirst_softensAcademyCta_andCompactsEmptyDietAtBottom() {
        val state = TodayUiState(
            activePlan = TrainingPlanEntity(id = 1L, name = "Upper/Lower", isActive = true, createdAtEpochMs = 0L),
            isLoading = false,
            academyDueCount = 4,
            healthCardState = HealthTodayCardState(sleepMinutes = 480, stepsCount = 6500, hydrationMl = 1250),
            gamificationEnabled = true,
            gamificationCardState = GamificationTodayCardState(
                level = 5,
                totalXp = 1200L,
                xpIntoLevel = 200L,
                xpRequiredForNextLevel = 500L,
                progressFraction = 0.4f,
                currentStreakDays = 3
            ),
            effectiveToday = LocalDate.of(2026, 12, 25)
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                TodayScreenContent(
                    state = state,
                    todayDietState = MealTodaySummaryState(plan = null),
                    onSelectDay = {},
                    onNavigateToPlans = {},
                    onStartWorkout = {},
                    onOpenActiveSession = {},
                    onDiscardAndStartWorkout = { _, _ -> },
                    onDiscardInProgressSession = {}
                )
            }
        }

        val healthBounds = composeRule.onNodeWithText("Saúde", useUnmergedTree = true).assertIsDisplayed().getUnclippedBoundsInRoot()
        val academyBounds = composeRule.onNodeWithText("Revisar ›", useUnmergedTree = true).assertIsDisplayed().getUnclippedBoundsInRoot()
        val bodyBounds = composeRule.onNodeWithText("Medidas corporais", useUnmergedTree = true).assertIsDisplayed().getUnclippedBoundsInRoot()
        val gamificationBounds = composeRule.onNodeWithText("Nível 5", substring = true, useUnmergedTree = true).assertIsDisplayed().getUnclippedBoundsInRoot()
        val emptyDietBounds = composeRule.onNodeWithText("Nenhum plano alimentar ativo", useUnmergedTree = true).assertIsDisplayed().getUnclippedBoundsInRoot()
        composeRule.onNodeWithText("Configurar ›", useUnmergedTree = true).assertIsDisplayed()

        assertTrue("Health should appear above Academy", healthBounds.top < academyBounds.top)
        assertTrue("Academy should appear above Body measurements", academyBounds.top < bodyBounds.top)
        assertTrue("Body measurements should appear above Gamification", bodyBounds.top < gamificationBounds.top)
        assertTrue("Empty diet row should appear below Gamification", gamificationBounds.top < emptyDietBounds.top)
    }
}
