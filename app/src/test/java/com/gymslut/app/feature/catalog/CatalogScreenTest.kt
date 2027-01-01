package com.gymslut.app.feature.catalog

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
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
@Config(sdk = [35], qualifiers = "pt-rBR")
class CatalogScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun catalogScreen_switchesTabsSearchesCreatesAndDeletesViaSheet() {
        val equipment = EquipmentEntity(1L, "Barra Reta", EquipmentCategory.FREE_WEIGHT)
        val exercise = ExerciseWithEquipment(
            ExerciseEntity(10L, "Supino Reto", MuscleGroup.CHEST, MuscleGroup.TRICEPS, 1L),
            "Barra Reta",
            EquipmentCategory.FREE_WEIGHT
        )

        var lastQuery = ""
        var savedEquipmentName: String? = null
        var deletedExercise: ExerciseWithEquipment? = null
        var state by mutableStateOf(
            CatalogUiState(
                activeTab = CatalogTab.EXERCISES,
                exercises = listOf(exercise),
                allExercises = listOf(exercise),
                allEquipment = listOf(equipment),
                filteredEquipment = listOf(equipment),
                academyDueCount = 2
            )
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                CatalogScreenContent(
                    state = state,
                    onOpenAcademy = {},
                    onSelectTab = { state = state.copy(activeTab = it) },
                    onUpdateSearchQuery = {
                        lastQuery = it
                        state = state.copy(searchQuery = it)
                    },
                    onClearFilters = {
                        state = state.copy(
                            searchQuery = "",
                            selectedMuscle = null,
                            selectedEquipmentId = null,
                            selectedCategory = null
                        )
                    },
                    onSelectMuscleFilter = { state = state.copy(selectedMuscle = it) },
                    onSelectEquipmentFilter = { state = state.copy(selectedEquipmentId = it) },
                    onSelectCategoryFilter = { state = state.copy(selectedCategory = it) },
                    onSaveEquipment = { _, name, _, _, _, _, _, _, onSuccess ->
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

        // Academy shortcut card must NOT appear inside Library
        composeRule.onAllNodesWithText("Gym Academy").assertCountEquals(0)

        // Inline Edit/Delete buttons must NOT appear on list cards
        composeRule.onAllNodesWithContentDescription("Editar exercício").assertCountEquals(0)
        composeRule.onAllNodesWithContentDescription("Excluir exercício").assertCountEquals(0)

        composeRule.onNodeWithText("Supino Reto").assertIsDisplayed()
        composeRule.onNodeWithText("Buscar exercícios...").performTextReplacement("Supino")
        assertEquals("Supino", lastQuery)
        composeRule.onNodeWithContentDescription("Limpar busca").performClick()
        assertEquals("", lastQuery)

        composeRule.onNodeWithText("Aparelhos").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithText("Barra Reta").assertIsDisplayed()
        composeRule.onAllNodesWithContentDescription("Editar aparelho").assertCountEquals(0)
        composeRule.onAllNodesWithContentDescription("Excluir aparelho").assertCountEquals(0)

        composeRule.onNodeWithContentDescription("Adicionar aparelho").performClick()
        composeRule.onNodeWithText("Nome do aparelho").performTextInput("Polia Alta")
        composeRule.onNodeWithText("Salvar").performClick()
        assertEquals("Polia Alta", savedEquipmentName)

        composeRule.onNodeWithText("Exercícios").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithText("Supino Reto").performClick()
        composeRule.onNode(hasText("Editar exercício") and hasAnyAncestor(isDialog()))
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNode(hasText("Excluir exercício") and hasAnyAncestor(isDialog()))
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithText("Deseja excluir \"Supino Reto\"?").assertIsDisplayed()
        composeRule.onNodeWithText("Excluir").performClick()
        assertEquals(exercise, deletedExercise)
    }

    @Test
    @Config(sdk = [35], qualifiers = "pt-rBR-w384dp-h800dp-xxhdpi")
    fun catalogScreen_filtersSheetAppliesCountsAndClearsAtLargeFontScale() {
        val equipment = EquipmentEntity(1L, "Barra Reta", EquipmentCategory.FREE_WEIGHT)
        val exercise = ExerciseWithEquipment(
            ExerciseEntity(10L, "Supino Reto", MuscleGroup.CHEST, MuscleGroup.TRICEPS, 1L),
            "Barra Reta",
            EquipmentCategory.FREE_WEIGHT
        )

        var deletedEquipment: EquipmentEntity? = null
        var state by mutableStateOf(
            CatalogUiState(
                activeTab = CatalogTab.EXERCISES,
                exercises = listOf(exercise),
                allExercises = listOf(exercise),
                allEquipment = listOf(equipment),
                filteredEquipment = listOf(equipment),
                academyDueCount = 3
            )
        )

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.5f)
            ) {
                GymSlutTheme(themeMode = ThemeMode.DARK) {
                    CatalogScreenContent(
                        state = state,
                        onSelectTab = { state = state.copy(activeTab = it) },
                        onUpdateSearchQuery = { state = state.copy(searchQuery = it) },
                        onClearFilters = {
                            state = state.copy(
                                searchQuery = "",
                                selectedMuscle = null,
                                selectedEquipmentId = null,
                                selectedCategory = null
                            )
                        },
                        onSelectMuscleFilter = { state = state.copy(selectedMuscle = it) },
                        onSelectEquipmentFilter = { state = state.copy(selectedEquipmentId = it) },
                        onSelectCategoryFilter = { state = state.copy(selectedCategory = it) },
                        onSaveEquipment = { _, _, _, _, _, _, _, _, onSuccess -> onSuccess() },
                        onDeleteEquipment = { deletedEquipment = it },
                        onSaveExercise = { _, _, _, _, _, _, _, _, _, _, _, onSuccess -> onSuccess() },
                        onDeleteExercise = {},
                        onClearFormError = {},
                        onClearFeedbackMessage = {},
                        onResolveMediaFile = { null },
                        onCreateTempCameraCapture = { null },
                        onDeleteTempCaptureFile = {}
                    )
                }
            }
        }

        // Filters button starts with no badge count
        composeRule.onNodeWithTag("catalog_filters_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Grupo muscular").assertIsDisplayed()
        composeRule.onNode(hasText("Peito") and hasAnyAncestor(isDialog()))
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNode(hasText("Barra Reta") and hasAnyAncestor(isDialog()))
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNode(hasText("Concluir") and hasAnyAncestor(isDialog()))
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)

        assertEquals(MuscleGroup.CHEST, state.selectedMuscle)
        assertEquals(1L, state.selectedEquipmentId)
        composeRule.onNodeWithText("Filtros (2)").assertIsDisplayed()

        // Switching tabs preserves exercise filters
        composeRule.onNodeWithText("Aparelhos").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithText("Filtros").assertIsDisplayed()
        composeRule.onNodeWithText("Exercícios").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithText("Filtros (2)").assertIsDisplayed()

        // Clearing filters from sheet resets badge
        composeRule.onNodeWithTag("catalog_filters_button").performClick()
        composeRule.onNode(hasText("Limpar filtros") and hasAnyAncestor(isDialog()))
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNode(hasText("Concluir") and hasAnyAncestor(isDialog()))
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithText("Filtros").assertIsDisplayed()
        assertEquals(null, state.selectedMuscle)
        assertEquals(null, state.selectedEquipmentId)

        // Equipment tab: Edit & Delete accessible via EquipmentDetailSheet
        composeRule.onNodeWithText("Aparelhos").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithText("Barra Reta").performClick()
        composeRule.onNode(hasText("Editar aparelho") and hasAnyAncestor(isDialog()))
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNode(hasText("Excluir aparelho") and hasAnyAncestor(isDialog()))
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithText("Deseja excluir \"Barra Reta\"?").assertIsDisplayed()
        composeRule.onNodeWithText("Excluir").performClick()
        assertEquals(equipment, deletedEquipment)
    }

    @Test
    fun orientAndRecycleBitmap_recyclesSourceWhenTransformedOrThrown() {
        val original = android.graphics.Bitmap.createBitmap(4, 4, android.graphics.Bitmap.Config.ARGB_8888)
        val rotated = android.graphics.Bitmap.createBitmap(4, 4, android.graphics.Bitmap.Config.ARGB_8888)
        val returned = orientAndRecycleBitmap(original) { rotated }
        assertEquals(rotated, returned)
        assertEquals(true, original.isRecycled)
        assertEquals(false, rotated.isRecycled)

        val sameSource = android.graphics.Bitmap.createBitmap(4, 4, android.graphics.Bitmap.Config.ARGB_8888)
        val returnedSame = orientAndRecycleBitmap(sameSource) { it }
        assertEquals(sameSource, returnedSame)
        assertEquals(false, sameSource.isRecycled)

        val throwingSource = android.graphics.Bitmap.createBitmap(4, 4, android.graphics.Bitmap.Config.ARGB_8888)
        var threw = false
        try {
            orientAndRecycleBitmap(throwingSource) { error("exif failure") }
        } catch (_: IllegalStateException) {
            threw = true
        }
        assertEquals(true, threw)
        assertEquals(true, throwingSource.isRecycled)
    }
}
