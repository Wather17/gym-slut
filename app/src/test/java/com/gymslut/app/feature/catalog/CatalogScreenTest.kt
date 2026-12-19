package com.gymslut.app.feature.catalog

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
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
@Config(sdk = [35])
class CatalogScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun catalogScreen_switchesTabsSearchesCreatesAndDeletes() {
        val equipment = EquipmentEntity(1L, "Barra Reta", EquipmentCategory.FREE_WEIGHT)
        val exercise = ExerciseWithEquipment(
            ExerciseEntity(10L, "Supino Reto", MuscleGroup.CHEST, MuscleGroup.TRICEPS, 1L),
            "Barra Reta",
            EquipmentCategory.FREE_WEIGHT
        )

        var lastQuery = ""
        var savedEquipmentName: String? = null
        var deletedExercise: ExerciseWithEquipment? = null
        var openedAcademy = false
        var state by mutableStateOf(
            CatalogUiState(
                activeTab = CatalogTab.EXERCISES,
                exercises = listOf(exercise),
                allEquipment = listOf(equipment),
                filteredEquipment = listOf(equipment),
                academyDueCount = 2
            )
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                CatalogScreenContent(
                    state = state,
                    onOpenAcademy = { openedAcademy = true },
                    onSelectTab = { state = state.copy(activeTab = it) },
                    onUpdateSearchQuery = {
                        lastQuery = it
                        state = state.copy(searchQuery = it)
                    },
                    onClearFilters = { state = state.copy(searchQuery = "") },
                    onSelectMuscleFilter = { state = state.copy(selectedMuscle = it) },
                    onSelectEquipmentFilter = { state = state.copy(selectedEquipmentId = it) },
                    onSelectCategoryFilter = { state = state.copy(selectedCategory = it) },
                    onSaveEquipment = { _, name, _, _, _, _, _, onSuccess ->
                        savedEquipmentName = name
                        onSuccess()
                    },
                    onDeleteEquipment = {},
                    onSaveExercise = { _, _, _, _, _, _, _, _, _, _, _, onSuccess -> onSuccess() },
                    onDeleteExercise = { deletedExercise = it },
                    onClearFormError = {},
                    onClearFeedbackMessage = {},
                    onResolveMediaFile = { null },
                    onCreateTempCameraCapture = { null },
                    onDeleteTempCaptureFile = {}
                )
            }
        }

        composeRule.onNodeWithText("Gym Academy").assertIsDisplayed().performClick()
        assertEquals(true, openedAcademy)

        composeRule.onNodeWithText("Supino Reto").assertIsDisplayed()
        composeRule.onNodeWithText("Buscar exercício ou aparelho...").performTextInput("Supino")
        assertEquals("Supino", lastQuery)

        composeRule.onNodeWithText("Aparelhos").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithText("Barra Reta").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Adicionar aparelho").performClick()
        composeRule.onNodeWithText("Nome do aparelho").performTextInput("Polia Alta")
        composeRule.onNodeWithText("Salvar").performClick()
        assertEquals("Polia Alta", savedEquipmentName)

        composeRule.onNodeWithText("Exercícios").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithContentDescription("Excluir exercício").performClick()
        composeRule.onNodeWithText("Excluir exercício").assertIsDisplayed()
        composeRule.onNodeWithText("Excluir").performClick()
        assertEquals(exercise, deletedExercise)
    }
}
