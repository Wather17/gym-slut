package com.gymslut.app.feature.today

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollTo
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.model.WorkoutExerciseDetail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TodayScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun weekDaysAreClickableAndOtherWorkoutIsReadOnlyPreview() {
        var selectedDay: Int? = null
        var returnedToToday = false
        val weekDays = (1..7).map { day ->
            WeekDaySummary(
                dayOfWeek = day,
                shortLabel = listOf("", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")[day],
                isToday = day == 3,
                workoutName = if (day == 1) "Treino A" else null,
                isSelected = day == 1
            )
        }
        val state = TodayUiState(
            isLoading = false,
            activePlan = TrainingPlanEntity(1L, "ABC", isActive = true, createdAtEpochMs = 1_000L),
            todayDayOfWeek = 3,
            selectedDayOfWeek = 1,
            weekDays = weekDays,
            scheduledTemplate = WorkoutTemplateEntity(10L, 1L, "Treino A", 0),
            scheduledExercises = listOf(
                WorkoutExerciseDetail(1L, 10L, 1L, 0, 3, 12, 90, "Supino Reto", "Barra")
            ),
            allTemplates = listOf(WorkoutTemplateEntity(10L, 1L, "Treino A", 0))
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                TodayScreenContent(
                    state = state,
                    onNavigateToPlans = {},
                    onOpenActiveSession = {},
                    onStartWorkout = {},
                    onDiscardAndStartWorkout = { _, _ -> },
                    onDiscardInProgressSession = {},
                    onSelectDay = { selectedDay = it },
                    onResetToToday = { returnedToToday = true }
                )
            }
        }

        val dayNames = listOf(
            "Segunda-feira", "Terça-feira", "Quarta-feira", "Quinta-feira",
            "Sexta-feira", "Sábado", "Domingo"
        )
        dayNames.forEachIndexed { index, name ->
            val suffix = when (index + 1) {
                1 -> ", selecionado, Treino A"
                3 -> ", hoje, Descanso"
                else -> ", Descanso"
            }
            composeRule.onNodeWithContentDescription(name + suffix).assertHasClickAction()
        }
        composeRule.onNodeWithContentDescription(
            "Segunda-feira, selecionado, Treino A"
        ).assertIsSelected()
        composeRule.onNodeWithText("PRÉVIA • SEGUNDA-FEIRA").assertIsDisplayed()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("3×12"))
        composeRule.onNodeWithText("Supino Reto").assertIsDisplayed()
        composeRule.onNodeWithText("3×12").assertIsDisplayed()
        composeRule.onNodeWithText("Iniciar treino").assertDoesNotExist()
        composeRule.onNodeWithText("Voltar para hoje").performClick()
        assertTrue(returnedToToday)
        composeRule.onNodeWithContentDescription("Sexta-feira, Descanso").performClick()
        assertEquals(5, selectedDay)
    }

    @Test
    fun otherRestDayPreviewHasNoStartActionAndCanReturnToToday() {
        var returnedToToday = false
        val state = TodayUiState(
            isLoading = false,
            activePlan = TrainingPlanEntity(1L, "ABC", isActive = true, createdAtEpochMs = 1_000L),
            todayDayOfWeek = 3,
            selectedDayOfWeek = 2,
            weekDays = listOf(
                WeekDaySummary(2, "Ter", false, null, isSelected = true),
                WeekDaySummary(3, "Qua", true, "Treino B")
            ),
            allTemplates = listOf(WorkoutTemplateEntity(11L, 1L, "Treino B", 1))
        )
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                TodayScreenContent(
                    state = state,
                    onNavigateToPlans = {},
                    onOpenActiveSession = {},
                    onStartWorkout = {},
                    onDiscardAndStartWorkout = { _, _ -> },
                    onDiscardInProgressSession = {},
                    onResetToToday = { returnedToToday = true }
                )
            }
        }

        composeRule.onNodeWithText("DESCANSO • TERÇA-FEIRA").assertIsDisplayed()
        composeRule.onNodeWithText("Iniciar treino").assertDoesNotExist()
        composeRule.onNodeWithText("Voltar para hoje").performClick()
        assertTrue(returnedToToday)
    }

    @Test
    fun weeklyStrip_exposesConsolidatedAccessibleDayDescriptions() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                TodayScreenContent(
                    state = TodayUiState(
                        isLoading = false,
                        activePlan = TrainingPlanEntity(
                            1L,
                            "ABC",
                            isActive = true,
                            createdAtEpochMs = 1_000L
                        ),
                        todayDayOfWeek = 1,
                        weekDays = listOf(
                            WeekDaySummary(1, "Seg", true, "Treino A"),
                            WeekDaySummary(2, "Ter", false, null)
                        )
                    ),
                    onNavigateToPlans = {},
                    onOpenActiveSession = {},
                    onStartWorkout = {},
                    onDiscardAndStartWorkout = { _, _ -> },
                    onDiscardInProgressSession = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("Segunda-feira, hoje, selecionado, Treino A").assertExists()
        composeRule.onNodeWithContentDescription("Terça-feira, Descanso").assertExists()
        composeRule.onNodeWithText("Seg").assertDoesNotExist()
        composeRule.onNodeWithText("•").assertDoesNotExist()
        composeRule.onNodeWithText("—").assertDoesNotExist()
    }

    @Test
    fun emptyState_navigatesToPlans() {
        var navigatedToPlans = false
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                TodayScreenContent(
                    state = TodayUiState(isLoading = false, activePlan = null),
                    onNavigateToPlans = { navigatedToPlans = true },
                    onOpenActiveSession = {},
                    onStartWorkout = {},
                    onDiscardAndStartWorkout = { _, _ -> },
                    onDiscardInProgressSession = {}
                )
            }
        }

        composeRule.onNodeWithText("Nenhum plano de treino ativo").assertIsDisplayed()
        composeRule.onNodeWithText("Ir para Planos").performClick()
        assertTrue(navigatedToPlans)
    }

    @Test
    fun scheduledWorkout_andOtherWorkoutsDialog_andBodyWeightShortcutWork() {
        val plan = TrainingPlanEntity(1L, "ABC", isActive = true, createdAtEpochMs = 1_000L)
        val tplA = WorkoutTemplateEntity(10L, 1L, "Treino A", 0)
        val tplB = WorkoutTemplateEntity(11L, 1L, "Treino B", 1)
        val startedIds = mutableListOf<Long>()
        var openedBodyWeight = false

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                TodayScreenContent(
                    state = TodayUiState(
                        isLoading = false,
                        activePlan = plan,
                        todayDayOfWeek = 1,
                        weekDays = listOf(WeekDaySummary(1, "Seg", true, "Treino A")),
                        scheduledTemplate = tplA,
                        scheduledExercises = listOf(
                            WorkoutExerciseDetail(1L, 10L, 1L, 0, 3, 10, 90, "Supino Reto", "Barra")
                        ),
                        allTemplates = listOf(tplA, tplB),
                        templateExerciseCounts = mapOf(10L to 1, 11L to 1)
                    ),
                    onNavigateToPlans = {},
                    onOpenActiveSession = {},
                    onOpenBodyWeight = { openedBodyWeight = true },
                    onStartWorkout = { startedIds += it },
                    onDiscardAndStartWorkout = { _, _ -> },
                    onDiscardInProgressSession = {}
                )
            }
        }

        composeRule.onNodeWithText("Iniciar treino").assertIsEnabled().performClick()
        assertEquals(listOf(10L), startedIds)

        composeRule.onNodeWithText("Escolher outro treino").performClick()
        composeRule.onNodeWithText("Treino B").assertIsDisplayed().performClick()
        assertEquals(listOf(10L, 11L), startedIds)

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasText("Medidas corporais", substring = true))
        composeRule.onNodeWithText("Medidas corporais", substring = true).performClick()
        assertTrue(openedBodyWeight)
    }

    @Test
    fun inProgressSession_resumeAndDiscardWithConfirmationWork() {
        val plan = TrainingPlanEntity(1L, "ABC", isActive = true, createdAtEpochMs = 1_000L)
        val tplA = WorkoutTemplateEntity(10L, 1L, "Treino A", 0)
        val openSession = WorkoutSessionEntity(55L, 1L, 10L, "Treino A", 1_000L, null)
        var resumedId: Long? = null
        var discardedId: Long? = null
        var uiState by mutableStateOf(
            TodayUiState(
                isLoading = false,
                activePlan = plan,
                todayDayOfWeek = 1,
                weekDays = listOf(WeekDaySummary(1, "Seg", true, "Treino A")),
                scheduledTemplate = tplA,
                scheduledExercises = listOf(
                    WorkoutExerciseDetail(1L, 10L, 1L, 0, 3, 10, 90, "Supino Reto", "Barra")
                ),
                allTemplates = listOf(tplA),
                inProgressSession = openSession
            )
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                TodayScreenContent(
                    state = uiState,
                    onNavigateToPlans = {},
                    onOpenActiveSession = { resumedId = it },
                    onStartWorkout = {},
                    onDiscardAndStartWorkout = { _, _ -> },
                    onDiscardInProgressSession = {
                        discardedId = it
                        uiState = uiState.copy(inProgressSession = null)
                    }
                )
            }
        }

        composeRule.onNodeWithText("Retomar treino").performClick()
        assertEquals(55L, resumedId)

        composeRule.onNodeWithContentDescription("Opções do treino em andamento").performClick()
        composeRule.onNodeWithText("Descartar").performClick()
        composeRule.onNodeWithText("Descartar treino").assertIsDisplayed()
        composeRule.onAllNodesWithText("Descartar").onLast().performClick()
        assertEquals(55L, discardedId)
    }

    @Test
    fun scheduledExerciseList_collapsesAndResetsOnDayChange() {
        val plan = TrainingPlanEntity(1L, "ABC", isActive = true, createdAtEpochMs = 1_000L)
        val template = WorkoutTemplateEntity(10L, 1L, "Treino A", 0)
        val exercises = (1..4).map { index ->
            WorkoutExerciseDetail(index.toLong(), 10L, index.toLong(), index - 1, 3, 10, 90, "Exercício $index", "Barra")
        }
        var uiState by mutableStateOf(
            TodayUiState(
                isLoading = false,
                activePlan = plan,
                todayDayOfWeek = 1,
                selectedDayOfWeek = 1,
                weekDays = listOf(WeekDaySummary(1, "Seg", true, "Treino A"), WeekDaySummary(2, "Ter", false, "Treino A")),
                scheduledTemplate = template,
                scheduledExercises = exercises
            )
        )
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                TodayScreenContent(
                    state = uiState,
                    onNavigateToPlans = {},
                    onOpenActiveSession = {},
                    onStartWorkout = {},
                    onDiscardAndStartWorkout = { _, _ -> },
                    onDiscardInProgressSession = {},
                    onSelectDay = { day -> uiState = uiState.copy(selectedDayOfWeek = day) }
                )
            }
        }

        composeRule.onNodeWithText("Exercício 1").assertIsDisplayed()
        composeRule.onNodeWithText("Exercício 2").assertIsDisplayed()
        composeRule.onNodeWithText("Exercício 3").assertIsDisplayed()
        composeRule.onNodeWithText("Exercício 4").assertDoesNotExist()
        composeRule.onNodeWithText("Ver mais 1 exercício").performClick()
        composeRule.onNodeWithText("Exercício 4").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Terça-feira, Treino A").performClick()
        composeRule.onNodeWithText("Exercício 4").assertDoesNotExist()
    }

    @Test
    fun scheduledExerciseList_withActiveSessionStartsCollapsedAndCanExpand() {
        val exercises = (1..3).map { index ->
            WorkoutExerciseDetail(index.toLong(), 10L, index.toLong(), index - 1, 3, 10, 90, "Exercício $index", "Barra")
        }
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                TodayScreenContent(
                    state = TodayUiState(
                        isLoading = false,
                        activePlan = TrainingPlanEntity(1L, "ABC", isActive = true, createdAtEpochMs = 1_000L),
                        todayDayOfWeek = 1,
                        weekDays = listOf(WeekDaySummary(1, "Seg", true, "Treino A")),
                        scheduledTemplate = WorkoutTemplateEntity(10L, 1L, "Treino A", 0),
                        scheduledExercises = exercises,
                        inProgressSession = WorkoutSessionEntity(55L, 1L, 10L, "Treino A", 1_000L, null)
                    ),
                    onNavigateToPlans = {},
                    onOpenActiveSession = {},
                    onStartWorkout = {},
                    onDiscardAndStartWorkout = { _, _ -> },
                    onDiscardInProgressSession = {}
                )
            }
        }
        composeRule.onNodeWithText("Exercício 1").assertDoesNotExist()
        composeRule.onNodeWithText("Ver 3 exercícios").performScrollTo().performClick()
        composeRule.onNodeWithText("Recolher exercícios").assertExists()
        composeRule.onNodeWithText("Recolher exercícios").performScrollTo().performClick()
        composeRule.onNodeWithText("Ver 3 exercícios").assertExists()
    }

    @Test
    fun scheduledExerciseList_emptyShowsEmptyStateWithoutToggle() {
        assertSmallScheduledExerciseCount(0)
        composeRule.onNodeWithText("Esta ficha ainda não possui exercícios cadastrados.").assertIsDisplayed()
    }

    @Test
    fun scheduledExerciseList_oneExerciseShowsAllWithoutToggle() {
        assertSmallScheduledExerciseCount(1)
        composeRule.onNodeWithText("Exercício 1").assertExists()
    }

    @Test
    fun scheduledExerciseList_threeExercisesShowAllWithoutToggle() {
        assertSmallScheduledExerciseCount(3)
        (1..3).forEach { composeRule.onNodeWithText("Exercício $it").assertExists() }
    }

    private fun assertSmallScheduledExerciseCount(count: Int) {
        val plan = TrainingPlanEntity(1L, "ABC", isActive = true, createdAtEpochMs = 1_000L)
        val template = WorkoutTemplateEntity(10L, 1L, "Treino A", 0)
        val exercises = (1..count).map { index ->
            WorkoutExerciseDetail(index.toLong(), 10L, index.toLong(), index - 1, 3, 10, 90, "Exercício $index", "Barra")
        }
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                TodayScreenContent(
                    state = TodayUiState(
                        isLoading = false,
                        activePlan = plan,
                        todayDayOfWeek = 1,
                        weekDays = listOf(WeekDaySummary(1, "Seg", true, "Treino A")),
                        scheduledTemplate = template,
                        scheduledExercises = exercises
                    ),
                    onNavigateToPlans = {},
                    onOpenActiveSession = {},
                    onStartWorkout = {},
                    onDiscardAndStartWorkout = { _, _ -> },
                    onDiscardInProgressSession = {}
                )
            }
        }
        composeRule.onNodeWithText("Recolher exercícios").assertDoesNotExist()
    }

    @Test
    fun academyDueCard_isShownOnlyWhenDueCountIsPositive() {
        val plan = TrainingPlanEntity(1L, "ABC", isActive = true, createdAtEpochMs = 1_000L)
        val tplA = WorkoutTemplateEntity(10L, 1L, "Treino A", 0)
        var openedAcademy = false
        var dueCount by mutableStateOf(0)

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                TodayScreenContent(
                    state = TodayUiState(
                        isLoading = false,
                        activePlan = plan,
                        todayDayOfWeek = 1,
                        weekDays = listOf(WeekDaySummary(1, "Seg", true, "Treino A")),
                        scheduledTemplate = tplA,
                        allTemplates = listOf(tplA),
                        academyDueCount = dueCount
                    ),
                    onNavigateToPlans = {},
                    onOpenActiveSession = {},
                    onOpenAcademy = { openedAcademy = true },
                    onStartWorkout = {},
                    onDiscardAndStartWorkout = { _, _ -> },
                    onDiscardInProgressSession = {}
                )
            }
        }

        composeRule.onNodeWithText("Gym Academy").assertDoesNotExist()

        dueCount = 3
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasText("Gym Academy", substring = true))
        composeRule.onNodeWithText("3 revisões prontas para hoje").assertIsDisplayed().performClick()
        assertTrue(openedAcademy)
    }
}
