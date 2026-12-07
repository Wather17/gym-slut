package com.gymslut.app.feature.plans

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.repository.PlanImportExerciseItem
import com.gymslut.app.data.repository.PlanImportPreview
import com.gymslut.app.data.repository.PlanImportWorkoutPreview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlanImportSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun jsonInputStage_pastesTextAndTriggersAnalysis_andShowsError() {
        var analyzedText: String? = null
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                PlanImportDialog(
                    importPreview = null,
                    activateOnImport = true,
                    importError = "JSON inválido",
                    catalogExercises = emptyList(),
                    onAnalyzeJson = { analyzedText = it },
                    onUpdatePlanName = {},
                    onReplaceUnresolved = { _, _ -> },
                    onIgnoreUnresolved = {},
                    onToggleActivateOnImport = {},
                    onBackToInput = {},
                    onConfirmImport = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithText("JSON inválido").assertIsDisplayed()
        composeRule.onNodeWithText("Analisar plano").assertIsEnabled()
        composeRule.onNodeWithText("JSON do plano").performTextInput("{\"planName\":\"ABC\"}")
        composeRule.onNodeWithText("Analisar plano").assertIsEnabled().performClick()
        assertEquals("{\"planName\":\"ABC\"}", analyzedText)
    }

    @Test
    fun previewStage_resolvesPendingExerciseAndEnablesConfirm() {
        val catalogItem = ExerciseWithEquipment(
            ExerciseEntity(1L, "Supino Reto", MuscleGroup.CHEST, null, 1L),
            "Barra Reta",
            EquipmentCategory.FREE_WEIGHT
        )
        val initialPreview = PlanImportPreview(
            planName = "Upper/Lower",
            workouts = listOf(
                PlanImportWorkoutPreview(
                    name = "Upper",
                    exercises = listOf(
                        PlanImportExerciseItem(
                            key = "0:0",
                            sourceName = "Supino Desconhecido",
                            sourceEquipmentName = null,
                            sets = 4,
                            reps = 8,
                            durationSeconds = null,
                            distanceKm = null,
                            restSeconds = 90,
                            resolvedExercise = null
                        )
                    )
                )
            ),
            weeklySchedule = mapOf(1 to "Upper")
        )

        var previewState by mutableStateOf(initialPreview)
        var confirmed = false

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                PlanImportDialog(
                    importPreview = previewState,
                    activateOnImport = true,
                    importError = null,
                    catalogExercises = listOf(catalogItem),
                    onAnalyzeJson = {},
                    onUpdatePlanName = { previewState = previewState.copy(planName = it) },
                    onReplaceUnresolved = { _, replacement ->
                        val updatedItem = previewState.workouts.first().exercises.first()
                            .copy(resolvedExercise = replacement, ignored = false)
                        previewState = previewState.copy(
                            workouts = listOf(PlanImportWorkoutPreview("Upper", listOf(updatedItem)))
                        )
                    },
                    onIgnoreUnresolved = {
                        val updatedItem = previewState.workouts.first().exercises.first().copy(ignored = true)
                        previewState = previewState.copy(
                            workouts = listOf(PlanImportWorkoutPreview("Upper", listOf(updatedItem)))
                        )
                    },
                    onToggleActivateOnImport = {},
                    onBackToInput = {},
                    onConfirmImport = { confirmed = true },
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithText("Importar plano").assertIsNotEnabled()
        composeRule.onNodeWithText("Substituir").performClick()
        composeRule.onNodeWithText("Supino Reto").performClick()
        composeRule.onNodeWithText("Importar plano").assertIsEnabled().performClick()
        assertTrue(confirmed)
    }
}
