package com.gymslut.app.feature.history

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.workout.ExerciseHistoryMetric
import com.gymslut.app.core.workout.ExercisePrRecord
import com.gymslut.app.core.workout.ExerciseProgressPoint
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExerciseHistoryScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun showsPrCardsChartAccessibleDescriptionAndMetricSelection() {
        var selectedMetric: ExerciseHistoryMetric? = null
        val state = ExerciseHistoryUiState(
            exerciseName = "Supino reto",
            equipmentName = "Barra",
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            entries = listOf(
                ExerciseSessionHistoryCard(
                    sessionId = 2L,
                    workoutName = "Treino A",
                    formattedDate = "02/01/2026 • 08:00",
                    sets = emptyList(),
                    isPersonalRecord = true,
                    sessionSummary = "Volume 1.200 kg"
                ),
                ExerciseSessionHistoryCard(
                    sessionId = 1L,
                    workoutName = "Treino A",
                    formattedDate = "01/01/2026 • 08:00",
                    sets = emptyList(),
                    sessionSummary = "Volume 1.000 kg"
                )
            ),
            personalRecords = listOf(
                ExercisePrRecord(
                    ExerciseHistoryMetric.MAX_LOAD,
                    100.0,
                    sessionId = 2L,
                    achievedAtEpochMs = 1_767_340_800_000L
                )
            ),
            chartMetrics = listOf(
                ExerciseHistoryMetric.MAX_LOAD,
                ExerciseHistoryMetric.ESTIMATED_ONE_REP_MAX,
                ExerciseHistoryMetric.SESSION_VOLUME
            ),
            selectedChartMetric = ExerciseHistoryMetric.MAX_LOAD,
            chartPoints = listOf(
                ExerciseProgressPoint(1L, 1_767_254_400_000L, 90.0),
                ExerciseProgressPoint(2L, 1_767_340_800_000L, 100.0)
            )
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                ExerciseHistoryScreenContent(
                    state = state,
                    onSelectMetric = { selectedMetric = it }
                )
            }
        }

        composeRule.onNodeWithText("Supino reto").assertIsDisplayed()
        composeRule.onNodeWithText("Recordes pessoais").assertIsDisplayed()
        composeRule.onAllNodesWithText("Carga máx.").assertCountEquals(2)
        composeRule.onAllNodesWithText("100 kg").assertCountEquals(2)
        composeRule.onNodeWithText("Evolução por sessão").assertIsDisplayed()
        composeRule.onAllNodesWithContentDescription(
            "Gráfico de Carga máx.",
            substring = true
        ).assertCountEquals(1)
        composeRule.onNodeWithText("e1RM").performClick()
        assertEquals(ExerciseHistoryMetric.ESTIMATED_ONE_REP_MAX, selectedMetric)
    }

    @Test
    fun oneSessionShowsFriendlyChartEmptyState() {
        val state = ExerciseHistoryUiState(
            exerciseName = "Prancha",
            trackingType = ExerciseTrackingType.DURATION,
            entries = listOf(
                ExerciseSessionHistoryCard(
                    sessionId = 1L,
                    workoutName = "Treino A",
                    formattedDate = "01/01/2026 • 08:00",
                    sets = emptyList()
                )
            ),
            chartMetrics = listOf(
                ExerciseHistoryMetric.MAX_DURATION,
                ExerciseHistoryMetric.TOTAL_DURATION
            ),
            selectedChartMetric = ExerciseHistoryMetric.MAX_DURATION,
            chartPoints = listOf(ExerciseProgressPoint(1L, 1_767_254_400_000L, 60.0))
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.LIGHT) {
                ExerciseHistoryScreenContent(state = state)
            }
        }

        composeRule.onNodeWithText(
            "Registre mais uma sessão concluída para comparar a evolução."
        ).assertIsDisplayed()
        composeRule.onNodeWithText("01/01/2026 • 08:00").assertIsDisplayed()
    }
}
