package com.gymslut.app.feature.catalog

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.model.ExerciseWithEquipment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExerciseReferenceSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun referenceSheet_withSavedYoutubeUrl_displaysSavedVideoAndTriggersCallbacks() {
        var openedUrl: String? = null
        var editClicked = false

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                ExerciseReferenceSheetContent(
                    data = ExerciseReferenceUiData(
                        exerciseId = 1L,
                        exerciseName = "Supino Reto",
                        primaryMuscle = MuscleGroup.CHEST,
                        secondaryMuscle = MuscleGroup.TRICEPS,
                        equipmentName = "Banco Supino",
                        equipmentCategory = EquipmentCategory.BENCH_RACK,
                        exerciseNotes = "Descer a barra até tocar o peito.",
                        equipmentNotes = "Ajustar altura dos pinos.",
                        youtubeUrl = "https://youtu.be/abc123"
                    ),
                    onOpenYouTubeUrl = { openedUrl = it },
                    onEditExercise = { editClicked = true }
                )
            }
        }

        composeRule.onNodeWithText("Supino Reto").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Principal: Peito").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Secundário: Tríceps").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Banco Supino").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Ajustar altura dos pinos.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Descer a barra até tocar o peito.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Vídeo salvo").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithText("Assistir execução no YouTube").performScrollTo().performClick()
        assertEquals("https://youtu.be/abc123", openedUrl)

        composeRule.onNodeWithText("Editar exercício").performScrollTo().performClick()
        assertTrue(editClicked)
    }

    @Test
    fun referenceSheet_withoutYoutubeUrl_usesSearchFallback() {
        var openedUrl: String? = null

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.LIGHT) {
                ExerciseReferenceSheetContent(
                    data = snapshotReferenceUiData(
                        exerciseName = "Agachamento Livre",
                        equipmentName = "Rack de Agachamento"
                    ),
                    onOpenYouTubeUrl = { openedUrl = it }
                )
            }
        }

        composeRule.onNodeWithText("Agachamento Livre").assertIsDisplayed()
        composeRule.onNodeWithText("Buscar execução no YouTube").performScrollTo().performClick()
        assertTrue(openedUrl?.startsWith("https://www.youtube.com/results?search_query=") == true)
    }

    @Test
    fun referenceSheet_inheritedAndToggleableEquipmentMedia_displaysBadgeAndToggle() {
        val tempExFile = File.createTempFile("ex_test", ".jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val tempEqFile = File.createTempFile("eq_test", ".jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        try {
            composeRule.setContent {
                GymSlutTheme(themeMode = ThemeMode.DARK) {
                    ExerciseReferenceSheetContent(
                        data = ExerciseReferenceUiData(
                            exerciseId = 1L,
                            exerciseName = "Supino Máquina",
                            primaryMuscle = MuscleGroup.CHEST,
                            equipmentName = "Supino Articulado",
                            equipmentCategory = EquipmentCategory.MACHINE,
                            customImagePath = "exercises/ex.jpg",
                            equipmentCustomImagePath = "equipment/eq.jpg"
                        ),
                        fileResolver = { path ->
                            when (path) {
                                "exercises/ex.jpg" -> tempExFile
                                "equipment/eq.jpg" -> tempEqFile
                                else -> null
                            }
                        },
                        onOpenYouTubeUrl = {}
                    )
                }
            }

            composeRule.onNode(hasText("Exercício") and isSelectable()).assertIsDisplayed().assertIsSelected()
            val eqButton = composeRule.onNode(hasText("Aparelho") and isSelectable())
            eqButton.performClick()
            eqButton.assertIsSelected()
            composeRule.onNodeWithText("Foto do aparelho").assertIsDisplayed()
        } finally {
            tempExFile.delete()
            tempEqFile.delete()
        }
    }

    @Test
    fun referenceSheet_inheritedEquipmentMediaWithoutOwnPhoto_displaysBadge() {
        val tempEqFile = File.createTempFile("eq_only", ".jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        try {
            composeRule.setContent {
                GymSlutTheme(themeMode = ThemeMode.LIGHT) {
                    ExerciseReferenceSheetContent(
                        data = ExerciseReferenceUiData(
                            exerciseId = 2L,
                            exerciseName = "Extensão de Pernas",
                            primaryMuscle = MuscleGroup.QUADS,
                            equipmentName = "Cadeira Extensora",
                            equipmentCategory = EquipmentCategory.MACHINE,
                            customImagePath = null,
                            equipmentCustomImagePath = "equipment/eq.jpg"
                        ),
                        fileResolver = { path ->
                            if (path == "equipment/eq.jpg") tempEqFile else null
                        },
                        onOpenYouTubeUrl = {}
                    )
                }
            }

            composeRule.onNodeWithText("Foto do aparelho").assertIsDisplayed()
        } finally {
            tempEqFile.delete()
        }
    }

    @Test
    fun equipmentDetailSheet_displaysLinkedExercisesAndEditCallback() {
        var edited = false
        val equipment = EquipmentEntity(
            id = 1L,
            name = "Polia Alta",
            category = EquipmentCategory.CABLE,
            notes = "Usar barra reta"
        )
        val linked = listOf(
            ExerciseWithEquipment(
                exercise = ExerciseEntity(10L, "Puxada Frontal", MuscleGroup.BACK, null, 1L),
                equipmentName = "Polia Alta",
                equipmentCategory = EquipmentCategory.CABLE
            )
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                EquipmentDetailSheetContent(
                    equipment = equipment,
                    linkedExercises = linked,
                    fileResolver = { null },
                    onEditEquipment = { edited = true }
                )
            }
        }

        composeRule.onNodeWithText("Polia Alta").assertIsDisplayed()
        composeRule.onNodeWithText("Usar barra reta").assertIsDisplayed()
        composeRule.onNodeWithText("Exercícios vinculados (1)").assertIsDisplayed()
        composeRule.onNodeWithText("• Puxada Frontal").assertIsDisplayed()
        composeRule.onNodeWithText("Editar aparelho").performScrollTo().performClick()
        assertTrue(edited)
    }

    @Test
    fun referenceSheet_displaysInlineExternalError() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                ExerciseReferenceSheetContent(
                    data = ExerciseReferenceUiData(
                        exerciseName = "Supino Reto",
                        equipmentName = "Barra"
                    ),
                    externalErrorMessage = "Nenhum aplicativo encontrado para abrir o vídeo.",
                    onOpenYouTubeUrl = {}
                )
            }
        }

        composeRule.onNodeWithText("Nenhum aplicativo encontrado para abrir o vídeo.").assertIsDisplayed()
    }
}
