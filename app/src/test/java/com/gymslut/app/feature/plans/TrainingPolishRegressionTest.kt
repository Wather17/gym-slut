package com.gymslut.app.feature.plans

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "pt-rBR-w384dp-h800dp-xxhdpi")
class TrainingPolishRegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun plansScreen_importAndAiPromptButtons_haveEqualHeight_atLargeFontScale() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.5f)
            ) {
                GymSlutTheme(themeMode = ThemeMode.DARK) {
                    Box(modifier = Modifier.width(384.dp).height(800.dp)) {
                        PlansScreenContent(
                            state = PlansUiState(
                                plans = listOf(TrainingPlanEntity(1L, "Upper/Lower", true, 0L))
                            ),
                            onOpenPlan = {},
                            onSavePlan = { _, _, _ -> },
                            onActivatePlan = {},
                            onDeletePlan = {},
                            onClearFormError = {},
                            onClearFeedbackMessage = {}
                        )
                    }
                }
            }
        }

        val importBounds = composeRule.onNodeWithTag("plans_import_json_button").getUnclippedBoundsInRoot()
        val promptBounds = composeRule.onNodeWithTag("plans_ai_prompt_button").getUnclippedBoundsInRoot()
        assertEquals((importBounds.bottom - importBounds.top).value, (promptBounds.bottom - promptBounds.top).value, 1f)
    }

    @Test
    fun planDetailScreen_showsSummaryOpenCtaAndOverflowMenu() {
        val template = WorkoutTemplateEntity(id = 10L, planId = 1L, name = "Treino A", orderIndex = 0)
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                Box(modifier = Modifier.width(384.dp).height(800.dp)) {
                    PlanDetailScreenContent(
                        state = PlanDetailUiState(
                            plan = TrainingPlanEntity(1L, "Upper/Lower", true, 0L),
                            templates = listOf(template),
                            templateSummaries = mapOf(10L to TemplateSummary(exerciseCount = 6, totalSets = 18)),
                            isLoading = false
                        ),
                        onActivatePlan = {},
                        onSaveWorkoutTemplate = { _, _, _ -> },
                        onDeleteWorkoutTemplate = {},
                        onMoveWorkoutTemplate = { _, _ -> },
                        onSetScheduleDay = { _, _ -> },
                        onOpenWorkoutEditor = {},
                        onClearFormError = {},
                        onClearFeedbackMessage = {}
                    )
                }
            }
        }

        composeRule.onNodeWithText("Abrir ›").assertIsDisplayed()
        composeRule.onNodeWithText("6 ex. · 18 séries").assertIsDisplayed()
        composeRule.onNodeWithText("Renomear treino").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Mais opções da ficha").performClick()
        composeRule.onNodeWithText("Renomear treino").assertIsDisplayed()
        composeRule.onNodeWithText("Excluir treino").assertIsDisplayed()
    }
}
