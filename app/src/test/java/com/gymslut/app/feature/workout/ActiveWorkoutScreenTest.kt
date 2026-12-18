package com.gymslut.app.feature.workout

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.workout.ProgressionSuggestionEngine
import com.gymslut.app.core.workout.WorkoutSetProgressionEvaluator
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.filterCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ActiveWorkoutScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun previousReferenceAndPrStayVisibleAndHistoryShortcutOpensSelectedExercise() {
        var openedExerciseId: Long? = null
        val group = sampleGroup(orderIndex = 0, name = "Supino Reto", existsInTemplate = true)
            .copy(
                progressionBySetId = mapOf(
                    1L to WorkoutSetProgressionEvaluator.SetProgression(
                        previousSummary = "80 kg × 10",
                        deltaLabel = "+2,5 kg • +2 reps",
                        isPr = true,
                        prReasonLabel = "carga"
                    )
                )
            )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                ActiveWorkoutScreenContent(
                    state = ActiveWorkoutUiState(
                        session = WorkoutSessionEntity(1L, 1L, 10L, "Treino A", 1_000L),
                        exerciseGroups = listOf(group)
                    ),
                    timerState = RestTimerState(),
                    onOpenExerciseHistory = { openedExerciseId = it },
                    onWeightChange = { _, _ -> },
                    onRepsChange = { _, _ -> },
                    onToggleCompleted = { _, _ -> },
                    onAddExtraSet = {},
                    onRemoveSet = {},
                    onSubtractTimer15s = {},
                    onAddTimer15s = {},
                    onToggleTimerPause = {},
                    onSkipTimer = {},
                    onConfirmFinish = {},
                    onConfirmDiscard = {}
                )
            }
        }

        composeRule.onNodeWithText("Ant: 80 kg × 10").assertIsDisplayed()
        composeRule.onNodeWithText("+2,5 kg • +2 reps").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Novo recorde pessoal: carga").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Histórico de Supino Reto").performClick()
        assertEquals(11L, openedExerciseId)
    }

    @Test
    fun progressionBannerExplainsLoadIncreaseAndAllowsKeepingPreviousValues() {
        var keptPrevious = false
        val group = sampleGroup(orderIndex = 0, name = "Supino Reto", existsInTemplate = true).copy(
            targetSets = 3,
            targetReps = 12,
            targetRepsMin = 8,
            progressionSuggestion = ProgressionSuggestionEngine.Suggestion(
                suggestedWeightKg = 82.5,
                suggestedReps = 8,
                guidance = ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_LOAD
            )
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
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
                    onKeepPreviousProgression = { keptPrevious = true },
                    onSubtractTimer15s = {},
                    onAddTimer15s = {},
                    onToggleTimerPause = {},
                    onSkipTimer = {},
                    onConfirmFinish = {},
                    onConfirmDiscard = {}
                )
            }
        }

        composeRule.onNodeWithText("Meta 3×8–12 batida • Sugestão: 82,5 kg (8–12 reps)").assertIsDisplayed()
        composeRule.onNodeWithText("Manter anterior").performClick()
        assertTrue(keptPrevious)
    }

    @Test
    fun cardMenu_disablesDeleteOnLastExerciseAndCancelingPickerLeavesSessionIntact() {
        var replaced = false
        var removed = false
        var searchQuery = ""
        var muscleFilter: MuscleGroup? = null

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                ActiveWorkoutScreenContent(
                    state = ActiveWorkoutUiState(
                        session = WorkoutSessionEntity(1L, 1L, 10L, "Treino A", 1_000L),
                        exerciseGroups = listOf(sampleGroup(orderIndex = 0, name = "Supino Reto", existsInTemplate = true)),
                        catalogExercises = sampleCatalog.filterCatalog(searchQuery, muscleFilter),
                        pickerSearchQuery = searchQuery,
                        pickerMuscleFilter = muscleFilter
                    ),
                    timerState = RestTimerState(),
                    onWeightChange = { _, _ -> },
                    onRepsChange = { _, _ -> },
                    onToggleCompleted = { _, _ -> },
                    onAddExtraSet = {},
                    onRemoveSet = {},
                    onUpdatePickerSearch = { searchQuery = it },
                    onSelectPickerMuscle = { muscleFilter = it },
                    onResetPickerFilters = {
                        searchQuery = ""
                        muscleFilter = null
                    },
                    onReplaceExercise = { _, _, _ -> replaced = true },
                    onRemoveExercise = { _, _ -> removed = true },
                    onSubtractTimer15s = {},
                    onAddTimer15s = {},
                    onToggleTimerPause = {},
                    onSkipTimer = {},
                    onConfirmFinish = {},
                    onConfirmDiscard = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("Ações de Supino Reto").performClick()
        composeRule.onNodeWithText("Excluir exercício").assertIsNotEnabled()
        composeRule.onNodeWithText("Use Descartar para cancelar o treino").assertIsDisplayed()

        composeRule.onNodeWithText("Substituir exercício").performClick()
        composeRule.onNodeWithText("Substituir Supino Reto").assertIsDisplayed()
        composeRule.onNodeWithText("Fechar").performClick()

        assertTrue(!replaced && !removed)
        composeRule.onNodeWithText("Supino Reto").assertIsDisplayed()
    }

    @Test
    fun replaceExerciseFlow_supportsSearchFilterAndTemplateOptInCheckboxUncheckedByDefault() {
        val capturedReplacements = mutableListOf<Triple<Int, Long, Boolean>>()

        composeRule.setContent {
            var state by remember {
                mutableStateOf(
                    ActiveWorkoutUiState(
                        session = WorkoutSessionEntity(1L, 1L, 10L, "Treino A", 1_000L),
                        exerciseGroups = listOf(
                            sampleGroup(orderIndex = 0, name = "Supino Reto", existsInTemplate = true, completedFirstSet = true),
                            sampleGroup(orderIndex = 1, idStart = 10L, exerciseId = 20L, name = "Puxada Frontal", existsInTemplate = false)
                        ),
                        catalogExercises = sampleCatalog
                    )
                )
            }
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                ActiveWorkoutScreenContent(
                    state = state,
                    timerState = RestTimerState(),
                    onWeightChange = { _, _ -> },
                    onRepsChange = { _, _ -> },
                    onToggleCompleted = { _, _ -> },
                    onAddExtraSet = {},
                    onRemoveSet = {},
                    onUpdatePickerSearch = { query ->
                        state = state.copy(
                            pickerSearchQuery = query,
                            catalogExercises = sampleCatalog.filterCatalog(query, state.pickerMuscleFilter)
                        )
                    },
                    onSelectPickerMuscle = { muscle ->
                        state = state.copy(
                            pickerMuscleFilter = muscle,
                            catalogExercises = sampleCatalog.filterCatalog(state.pickerSearchQuery, muscle)
                        )
                    },
                    onResetPickerFilters = {
                        state = state.copy(
                            pickerSearchQuery = "",
                            pickerMuscleFilter = null,
                            catalogExercises = sampleCatalog
                        )
                    },
                    onReplaceExercise = { group, newExerciseId, alsoUpdateTemplate ->
                        capturedReplacements += Triple(group.exerciseOrderIndex, newExerciseId, alsoUpdateTemplate)
                    },
                    onRemoveExercise = { _, _ -> },
                    onSubtractTimer15s = {},
                    onAddTimer15s = {},
                    onToggleTimerPause = {},
                    onSkipTimer = {},
                    onConfirmFinish = {},
                    onConfirmDiscard = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("Ações de Supino Reto").performClick()
        composeRule.onNodeWithText("Substituir exercício").performClick()

        composeRule.onNodeWithText("Buscar exercício...").performTextInput("Crucifixo")
        composeRule.onNodeWithText("Peito").performClick()
        composeRule.onNodeWithText("Crucifixo Inclinado").performClick()

        composeRule.onNodeWithText("1 série(s) já concluída(s) deste exercício nesta sessão serão descartadas.").assertIsDisplayed()
        composeRule.onNodeWithText("Também atualizar a ficha original").assertIsDisplayed()

        // Checkbox desmarcado por padrão; usuário precisa optar explicitamente
        composeRule.onNodeWithText("Também atualizar a ficha original").performClick()
        composeRule.onNodeWithText("Substituir").performClick()

        assertEquals(listOf(Triple(0, 12L, true)), capturedReplacements)
    }

    @Test
    fun removeExerciseFlow_enabledWithTwoExercisesAndHidesTemplateOptionWhenNotInTemplate() {
        val capturedRemovals = mutableListOf<Pair<Int, Boolean>>()

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                ActiveWorkoutScreenContent(
                    state = ActiveWorkoutUiState(
                        session = WorkoutSessionEntity(1L, 1L, 10L, "Treino A", 1_000L),
                        exerciseGroups = listOf(
                            sampleGroup(orderIndex = 0, name = "Supino Reto", existsInTemplate = true),
                            sampleGroup(orderIndex = 1, idStart = 10L, exerciseId = 20L, name = "Exercício Avulso", existsInTemplate = false)
                        ),
                        catalogExercises = sampleCatalog
                    ),
                    timerState = RestTimerState(),
                    onWeightChange = { _, _ -> },
                    onRepsChange = { _, _ -> },
                    onToggleCompleted = { _, _ -> },
                    onAddExtraSet = {},
                    onRemoveSet = {},
                    onReplaceExercise = { _, _, _ -> },
                    onRemoveExercise = { group, alsoUpdateTemplate ->
                        capturedRemovals += group.exerciseOrderIndex to alsoUpdateTemplate
                    },
                    onSubtractTimer15s = {},
                    onAddTimer15s = {},
                    onToggleTimerPause = {},
                    onSkipTimer = {},
                    onConfirmFinish = {},
                    onConfirmDiscard = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("Ações de Exercício Avulso").performClick()
        composeRule.onNodeWithText("Excluir exercício").assertIsEnabled().performClick()

        composeRule.onNodeWithText("Remover \"Exercício Avulso\" deste treino?").assertIsDisplayed()
        composeRule.onNodeWithText("Também atualizar a ficha original").assertDoesNotExist()
        composeRule.onNodeWithText("Excluir").performClick()

        assertEquals(listOf(1 to false), capturedRemovals)
    }

    @Test
    fun addExerciseFlow_validatesInputsAndConfirmsWithDefaultsByTrackingType() {
        val capturedAdds = mutableListOf<List<Any>>()
        var resetFiltersCalled = 0
        val cardioCatalog = listOf(
            ExerciseWithEquipment(
                ExerciseEntity(
                    id = 30L,
                    name = "Corrida Esteira",
                    primaryMuscle = MuscleGroup.FULL_BODY,
                    equipmentId = 4L,
                    trackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE
                ),
                "Esteira",
                EquipmentCategory.MACHINE
            )
        ) + sampleCatalog
        val state = ActiveWorkoutUiState(
            session = WorkoutSessionEntity(
                id = 1L,
                workoutTemplateId = 10L,
                workoutNameSnapshot = "Treino A",
                startedAtEpochMs = 1_000L
            ),
            exerciseGroups = listOf(
                sampleGroup(orderIndex = 0, name = "Supino Reto", existsInTemplate = true)
            ),
            catalogExercises = cardioCatalog
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.LIGHT) {
                ActiveWorkoutScreenContent(
                    state = state,
                    timerState = RestTimerState(),
                    onWeightChange = { _, _ -> },
                    onRepsChange = { _, _ -> },
                    onToggleCompleted = { _, _ -> },
                    onAddExtraSet = {},
                    onRemoveSet = {},
                    onResetPickerFilters = { resetFiltersCalled++ },
                    onAddExercise = { exerciseId, targetSets, restSeconds, alsoUpdateTemplate ->
                        capturedAdds += listOf(exerciseId, targetSets, restSeconds, alsoUpdateTemplate)
                    },
                    onSubtractTimer15s = {},
                    onAddTimer15s = {},
                    onToggleTimerPause = {},
                    onSkipTimer = {},
                    onConfirmFinish = {},
                    onConfirmDiscard = {}
                )
            }
        }

        composeRule.onNodeWithText("+ Adicionar exercício").performClick()
        assertEquals(1, resetFiltersCalled)
        composeRule.onNodeWithText("Corrida Esteira").performClick()

        // CARDIO_TIME_DISTANCE pré-preenche 1 série e 0s descanso
        composeRule.onNodeWithText("Corrida Esteira").assertIsDisplayed()
        composeRule.onNodeWithText("Também atualizar a ficha original").assertIsDisplayed()

        // Valor inválido em Séries desabilita o botão Adicionar
        val setsField = composeRule.onNode(hasText("Séries") and hasSetTextAction())
        setsField.performTextReplacement("0")
        composeRule.onNodeWithText("Informe de 1 a 20 séries.").assertIsDisplayed()
        composeRule.onNodeWithText("Adicionar").assertIsNotEnabled()

        setsField.performTextReplacement("2")
        composeRule.onNodeWithText("Também atualizar a ficha original").performClick()
        composeRule.onNodeWithText("Adicionar").assertIsEnabled().performClick()

        assertEquals(listOf(listOf<Any>(30L, 2, 0, true)), capturedAdds)
    }

    private companion object {
        val sampleCatalog = listOf(
            ExerciseWithEquipment(
                ExerciseEntity(11L, "Supino Reto", MuscleGroup.CHEST, MuscleGroup.TRICEPS, 1L),
                "Banco Reto",
                EquipmentCategory.FREE_WEIGHT
            ),
            ExerciseWithEquipment(
                ExerciseEntity(12L, "Crucifixo Inclinado", MuscleGroup.CHEST, MuscleGroup.SHOULDERS, 2L),
                "Halteres",
                EquipmentCategory.FREE_WEIGHT
            ),
            ExerciseWithEquipment(
                ExerciseEntity(20L, "Puxada Frontal", MuscleGroup.BACK, MuscleGroup.BICEPS, 3L),
                "Polia Alta",
                EquipmentCategory.CABLE
            )
        )

        fun sampleGroup(
            orderIndex: Int,
            idStart: Long = 1L,
            exerciseId: Long = 11L,
            name: String,
            existsInTemplate: Boolean,
            completedFirstSet: Boolean = false
        ): ActiveExerciseGroup = ActiveExerciseGroup(
            exerciseOrderIndex = orderIndex,
            exerciseId = exerciseId,
            exerciseName = name,
            equipmentName = "Aparelho",
            restSeconds = 90,
            existsInTemplate = existsInTemplate,
            sets = listOf(
                SessionSetEntity(
                    id = idStart,
                    sessionId = 1L,
                    exerciseId = exerciseId,
                    exerciseNameSnapshot = name,
                    equipmentNameSnapshot = "Aparelho",
                    exerciseOrderIndex = orderIndex,
                    setNumber = 1,
                    weightKg = 80.0,
                    reps = 10,
                    completed = completedFirstSet
                )
            )
        )
    }
}
