package com.gymslut.app.feature.catalog

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.MuscleGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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

        composeRule.onNodeWithText("Supino Reto").assertIsDisplayed()
        composeRule.onNodeWithText("Principal: Peito").assertIsDisplayed()
        composeRule.onNodeWithText("Secundário: Tríceps").assertIsDisplayed()
        composeRule.onNodeWithText("Banco Supino").assertIsDisplayed()
        composeRule.onNodeWithText("Ajustar altura dos pinos.").assertIsDisplayed()
        composeRule.onNodeWithText("Descer a barra até tocar o peito.").assertIsDisplayed()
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
}
