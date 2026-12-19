package com.gymslut.app.feature.academy

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import com.gymslut.app.core.academy.AcademyCardContent
import com.gymslut.app.core.academy.AcademyCategoryProgress
import com.gymslut.app.core.academy.AcademyDashboardStats
import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.academy.fsrs.AcademyRating
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.data.local.entity.AcademyCardCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AcademyScreensUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun dashboardScreen_distinguishesDesiredRetentionFromObservedAccuracyAndHasNoGamification() {
        var studyClicked = false
        var settingsClicked = false

        val state = AcademyDashboardUiState(
            isLoading = false,
            stats = AcademyDashboardStats(
                totalActiveCards = 291,
                dueCount = 4,
                newAvailableToday = 5,
                newReviewedToday = 0,
                dailyNewLimit = 5,
                learnedCount = 42,
                learningCount = 6,
                newTotalCount = 243,
                desiredRetention = 0.90,
                observedAccuracy = 0.82,
                totalReviewCount = 50,
                passedReviewCount = 41,
                categoryProgress = listOf(
                    AcademyCategoryProgress(AcademyCardCategory.EQUIPMENT, "Aparelhos", 55, 18, 2, 2),
                    AcademyCategoryProgress(AcademyCardCategory.EXERCISE, "Exercícios", 118, 14, 2, 1),
                    AcademyCategoryProgress(AcademyCardCategory.MUSCLE_GROUP, "Grupos Musculares", 118, 10, 2, 1)
                )
            ),
            nextWorkoutHint = "Treino A — Peito e Tríceps"
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                AcademyDashboardScreenContent(
                    state = state,
                    onStartStudy = { studyClicked = true },
                    onOpenSettings = { settingsClicked = true }
                )
            }
        }

        composeRule.onNodeWithText("Estudar agora (9)").assertIsDisplayed().performClick()
        assertTrue(studyClicked)

        composeRule.onNodeWithText("Configurações").assertIsDisplayed().performClick()
        assertTrue(settingsClicked)

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Retenção desejada (meta FSRS)"))
        composeRule.onNodeWithText("Retenção desejada (meta FSRS)").assertIsDisplayed()
        composeRule.onNodeWithText("90%").assertIsDisplayed()
        composeRule.onNodeWithText("Taxa de acerto observada").assertIsDisplayed()
        composeRule.onNodeWithText("82%").assertIsDisplayed()

        // No gamification elements
        composeRule.onNodeWithText("XP", substring = true, ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("Streak", substring = true, ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("Nível", substring = true, ignoreCase = true).assertDoesNotExist()
    }

    @Test
    fun dashboardScreen_emptyAndErrorStatesOfferRecoveryActions() {
        var retried = false
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.LIGHT) {
                AcademyDashboardScreenContent(
                    state = AcademyDashboardUiState(
                        isLoading = false,
                        stats = AcademyDashboardStats.EMPTY,
                        errorMessage = "Falha de teste"
                    ),
                    onStartStudy = {},
                    onOpenSettings = {},
                    onRetrySync = { retried = true }
                )
            }
        }

        composeRule.onNodeWithText("Não foi possível carregar a Gym Academy").assertIsDisplayed()
        composeRule.onNodeWithText("Tentar novamente").performClick()
        assertTrue(retried)
    }

    @Test
    fun studyScreen_revealsAnswerShowsPredictedIntervalsAndSupportsLargeFont() {
        var revealed by mutableStateOf(false)
        var selectedRating: AcademyRating? = null

        val card = AcademyStudyCardUi(
            cardId = 1L,
            stableKey = "exercise:1:exercise",
            state = AcademyCardState.NEW,
            requestKey = "req-1",
            content = AcademyCardContent(
                category = AcademyCardCategory.EXERCISE,
                categoryLabelPtBr = "Exercícios",
                questionTitle = "Identifique o exercício",
                isTextFallbackMode = true,
                fallbackClues = listOf(
                    "Músculo principal: Peito",
                    "Aparelho: Banco Regulável",
                    "Rastreamento: Carga × Repetições"
                ),
                answerTitle = "Crucifixo com Halteres",
                answerDetails = listOf("Músculo principal: Peito", "Aparelho: Banco Regulável")
            ),
            ratingOptions = listOf(
                AcademyRatingOptionUi(AcademyRating.AGAIN, "Errei", "1 min"),
                AcademyRatingOptionUi(AcademyRating.HARD, "Difícil", "5 min"),
                AcademyRatingOptionUi(AcademyRating.GOOD, "Bom", "10 min"),
                AcademyRatingOptionUi(AcademyRating.EASY, "Fácil", "4 dias")
            )
        )

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.5f)
            ) {
                GymSlutTheme(themeMode = ThemeMode.DARK) {
                    AcademyStudyScreenContent(
                        state = AcademyStudyUiState(
                            isLoading = false,
                            currentCard = card,
                            isAnswerRevealed = revealed,
                            remainingDueCount = 2,
                            remainingNewCount = 5
                        ),
                        onRevealAnswer = { revealed = true },
                        onSubmitRating = { selectedRating = it }
                    )
                }
            }
        }

        composeRule.onNodeWithText("Modo textual • sem foto").assertIsDisplayed()
        composeRule.onNodeWithText("Crucifixo com Halteres").assertDoesNotExist()
        composeRule.onNodeWithText("Mostrar resposta").assertIsDisplayed().performClick()
        assertTrue(revealed)

        composeRule.onNodeWithText("Crucifixo com Halteres").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Errei, próxima revisão em 1 min").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Difícil, próxima revisão em 5 min").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Bom, próxima revisão em 10 min").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Fácil, próxima revisão em 4 dias").assertIsDisplayed()
            .performClick()
        assertEquals(AcademyRating.EASY, selectedRating)
    }

    @Test
    fun settingsScreen_allowsSteppingPresetsAndReset() {
        var lastLimit = 5
        var lastRetention = 90
        var resetCalled = false

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.LIGHT) {
                AcademySettingsScreenContent(
                    state = AcademySettingsUiState(
                        dailyNewLimit = 5,
                        desiredRetentionPercent = 90
                    ),
                    onSetDailyNewLimit = { lastLimit = it },
                    onStepDailyNewLimit = { lastLimit += it },
                    onSetDesiredRetentionPercent = { lastRetention = it },
                    onStepDesiredRetentionPercent = { lastRetention += it },
                    onResetDefaults = { resetCalled = true }
                )
            }
        }

        composeRule.onNodeWithContentDescription("Aumentar cartões novos por dia").performClick()
        assertEquals(6, lastLimit)

        composeRule.onNodeWithText("15/dia").performClick()
        assertEquals(15, lastLimit)

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasText("Retenção desejada (FSRS-6)"))
        composeRule.onNodeWithContentDescription("Diminuir retenção desejada").performClick()
        assertEquals(89, lastRetention)

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasText("85%"))
        composeRule.onNodeWithText("85%").performClick()
        assertEquals(85, lastRetention)

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasText("Restaurar padrões (5 novos/dia • 90%)"))
        composeRule.onNodeWithText("Restaurar padrões (5 novos/dia • 90%)").performClick()
        assertTrue(resetCalled)
    }

    @Test
    fun settingsScreen_allowsTogglingAcademyReminderAndPickingPresetTime() {
        var reminderEnabled = false
        var selectedTime = java.time.LocalTime.of(20, 0)

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                AcademySettingsScreenContent(
                    state = AcademySettingsUiState(
                        dailyNewLimit = 5,
                        desiredRetentionPercent = 90,
                        reminderEnabled = false,
                        reminderTime = java.time.LocalTime.of(20, 0)
                    ),
                    onSetDailyNewLimit = {},
                    onStepDailyNewLimit = {},
                    onSetDesiredRetentionPercent = {},
                    onStepDesiredRetentionPercent = {},
                    onResetDefaults = {},
                    onToggleReminder = { reminderEnabled = it },
                    onSetReminderTime = { selectedTime = it }
                )
            }
        }

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasText("Lembrete diário da Academy"))
        composeRule.onNodeWithText("Lembrete diário da Academy").assertIsDisplayed()
        composeRule.onNodeWithText("Desativado").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Ativar ou desativar lembrete diário da Gym Academy")
            .performClick()
        assertTrue(reminderEnabled)

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasText("18:00"))
        composeRule.onNodeWithText("18:00").performClick()
        assertEquals(java.time.LocalTime.of(18, 0), selectedTime)
    }
}
