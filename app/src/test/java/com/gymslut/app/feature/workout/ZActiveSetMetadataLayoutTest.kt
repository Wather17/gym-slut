package com.gymslut.app.feature.workout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.workout.WorkoutSetProgressionEvaluator
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ZActiveSetMetadataLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun prReasonsAndRirStayVisibleAtNarrowWidthAndLargeFont() {
        var selectedRir: Int? = null
        val group = ActiveExerciseGroup(
            exerciseOrderIndex = 0,
            exerciseId = 11L,
            exerciseName = "Rosca na Polia Baixa",
            equipmentName = "Polia",
            restSeconds = 90,
            existsInTemplate = true,
            sets = listOf(
                SessionSetEntity(1L, 1L, 11L, "Rosca na Polia Baixa", "Polia", 0, 1, 15.0, 12)
            ),
            progressionBySetId = mapOf(
                1L to WorkoutSetProgressionEvaluator.SetProgression(
                    previousSummary = "15 kg × 12",
                    deltaLabel = "+5 kg",
                    isPr = true,
                    prReasonLabel = "carga, volume e 1RM estimado"
                )
            )
        )

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.5f)) {
                GymSlutTheme(themeMode = ThemeMode.DARK) {
                    Box(Modifier.width(360.dp)) {
                        ActiveWorkoutScreenContent(
                            state = ActiveWorkoutUiState(
                                session = WorkoutSessionEntity(1L, 1L, 10L, "Treino A", 1_000L),
                                exerciseGroups = listOf(group)
                            ),
                            timerState = RestTimerState(),
                            onWeightChange = { _, _ -> },
                            onRepsChange = { _, _ -> },
                            onToggleCompleted = { _, _ -> },
                            onAddExtraSet = {},
                            onRemoveSet = {},
                            onRirChange = { _, rir -> selectedRir = rir },
                            onSubtractTimer15s = {},
                            onAddTimer15s = {},
                            onToggleTimerPause = {},
                            onSkipTimer = {},
                            onConfirmFinish = {},
                            onConfirmDiscard = {}
                        )
                    }
                }
            }
        }

        val previousBounds = composeRule.onNodeWithText("Ant: 15 kg × 12")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        val rirNode = composeRule.onNodeWithContentDescription("Repetições em reserva da série 1")
        val rirBounds = rirNode.assertIsDisplayed().getUnclippedBoundsInRoot()
        val prBounds = composeRule.onNodeWithText("PR • carga, volume e 1RM estimado")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()

        assertTrue(
            "previous reference should not collapse to isolated characters: ${previousBounds.right - previousBounds.left}",
            previousBounds.right - previousBounds.left >= 32.dp
        )
        assertTrue("RIR control must not clip at the right edge", rirBounds.right <= 360.dp)
        assertTrue("PR details should appear below the first metadata row", prBounds.top > rirBounds.bottom)

        rirNode.performClick()
        composeRule.onNodeWithText("RIR 2").performClick()
        composeRule.waitForIdle()
        assertEquals(2, selectedRir)
    }
}
