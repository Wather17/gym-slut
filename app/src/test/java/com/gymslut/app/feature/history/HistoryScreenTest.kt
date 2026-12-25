package com.gymslut.app.feature.history

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.workout.WorkoutAnalyticsSummary
import com.gymslut.app.core.workout.WorkoutPeriodSummary
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.model.ExerciseWithEquipment
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "pt-rBR-w384dp-h800dp-xxhdpi")
class HistoryScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun historyScreen_atLargeFontScale_scrollsToSessionAndHidesDuplicateShortcuts() {
        var openedSessionId: Long? = null
        val state = HistoryUiState(
            sessions = listOf(
                CompletedSessionCard(
                    sessionId = 1L,
                    workoutName = "Push A",
                    startedAtEpochMs = 1_730_000_000_000L,
                    finishedAtEpochMs = 1_730_003_240_000L,
                    formattedDate = "27/10/2024 • 03:33",
                    formattedDuration = "54 min",
                    completedSetsCount = 12,
                    totalVolumeKg = 3_365.0
                ),
                CompletedSessionCard(
                    sessionId = 2L,
                    workoutName = "Pull B",
                    startedAtEpochMs = 1_729_800_000_000L,
                    finishedAtEpochMs = 1_729_802_880_000L,
                    formattedDate = "24/10/2024 • 20:00",
                    formattedDuration = "48 min",
                    completedSetsCount = 14,
                    totalVolumeKg = 5_310.0
                )
            ),
            catalogExercises = listOf(
                ExerciseWithEquipment(
                    exercise = ExerciseEntity(100L, "Supino reto", MuscleGroup.CHEST, null, 1L),
                    equipmentName = "Barra",
                    equipmentCategory = EquipmentCategory.FREE_WEIGHT
                )
            ),
            bodyWeightSummary = "95,5 kg • Tendência 7d: 95,50 kg",
            analytics = WorkoutAnalyticsSummary(
                currentWeek = WorkoutPeriodSummary(2, 26, 6_120, 3_365.0),
                previousWeek = WorkoutPeriodSummary(3, 30, 7_200, 12_960.0),
                last30DaysSessions = 10,
                activeWeekStreak = 4,
                setsByMuscle = mapOf(MuscleGroup.CHEST to 12)
            ),
            muscleDistribution7d = mapOf(
                MuscleGroup.CHEST to 12,
                MuscleGroup.BACK to 10,
                MuscleGroup.SHOULDERS to 8,
                MuscleGroup.CALVES to 6
            ),
            muscleDistribution30d = mapOf(
                MuscleGroup.QUADS to 20,
                MuscleGroup.CHEST to 18,
                MuscleGroup.BACK to 16,
                MuscleGroup.CALVES to 4
            )
        )

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.5f)
            ) {
                GymSlutTheme(themeMode = ThemeMode.DARK) {
                    Box(modifier = Modifier.width(384.dp).height(800.dp)) {
                        HistoryScreenContent(
                            state = state,
                            onOpenSessionDetail = { openedSessionId = it },
                            onOpenExerciseHistory = {}
                        )
                    }
                }
            }
        }

        val list = composeRule.onNodeWithTag("history_list")

        // Duplicate shortcuts removed
        composeRule.onNodeWithText("Medidas corporais").assertDoesNotExist()
        composeRule.onNodeWithText("Body measurements").assertDoesNotExist()
        composeRule.onNodeWithText("Saúde (Sono, Passos e Água)").assertDoesNotExist()
        composeRule.onNodeWithText("Health (Sleep, Steps & Water)").assertDoesNotExist()

        // Muscle distribution starts collapsed showing top 3 only
        list.performScrollToNode(hasText("7d"))
        composeRule.onNodeWithText("7d").assertIsSelected()
        composeRule.onNodeWithText("30d").assertIsNotSelected()
        list.performScrollToNode(hasText("Peito"))
        composeRule.onNodeWithText("Peito").assertIsDisplayed()
        composeRule.onNodeWithText("Panturrilha").assertDoesNotExist()

        // Expanding reveals the 4th group
        list.performScrollToNode(hasText("Expandir"))
        composeRule.onNodeWithText("Expandir").performClick()
        list.performScrollToNode(hasText("Panturrilha"))
        composeRule.onNodeWithText("Panturrilha").assertIsDisplayed()
        list.performScrollToNode(hasText("Recolher"))
        composeRule.onNodeWithText("Recolher").performClick()
        composeRule.onNodeWithText("Panturrilha").assertDoesNotExist()

        // Switching to 30d updates distribution
        list.performScrollToNode(hasText("30d"))
        composeRule.onNodeWithText("30d").performClick()
        composeRule.onNodeWithText("30d").assertIsSelected()
        list.performScrollToNode(hasText("Quadríceps"))
        composeRule.onNodeWithText("Quadríceps").assertIsDisplayed()

        // Scroll to and click a session inside the single LazyColumn
        list.performScrollToNode(hasText("Pull B"))
        composeRule.onNodeWithText("Pull B").assertIsDisplayed().performClick()
        assertEquals(2L, openedSessionId)
    }

    @Test
    fun historyScreen_emptyState_remainsVisibleAndScrollable() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                Box(modifier = Modifier.width(384.dp).height(800.dp)) {
                    HistoryScreenContent(
                        state = HistoryUiState(sessions = emptyList()),
                        onOpenSessionDetail = {},
                        onOpenExerciseHistory = {}
                    )
                }
            }
        }

        val list = composeRule.onNodeWithTag("history_list")
        list.performScrollToNode(hasText("Nenhum treino concluído"))
        composeRule.onNodeWithText("Nenhum treino concluído").assertIsDisplayed()
    }
}
