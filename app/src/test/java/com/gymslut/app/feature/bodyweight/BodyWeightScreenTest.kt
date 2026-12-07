package com.gymslut.app.feature.bodyweight

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.preferences.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BodyWeightScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun emptyFormGuidanceValidationAndDeleteDialog_workAsExpected() {
        var savedWeight: String? = null
        var deletedId: Long? = null
        var uiState by mutableStateOf(
            BodyWeightUiState(
                effectiveToday = LocalDate.of(2026, 12, 4),
                entries = listOf(
                    BodyWeightEntryItem(
                        id = 10L,
                        weightKg = 80.5,
                        formattedWeight = "80,5 kg",
                        measuredAtEpochMs = 1_733_299_200_000L,
                        date = LocalDate.of(2026, 12, 4),
                        time = LocalTime.of(7, 30),
                        formattedDateTime = "04/12/2026 • 07:30",
                        isDayRepresentative = true,
                        hasMultipleOnSameDay = false
                    )
                ),
                latestWeightLabel = "80,5 kg",
                latestDateLabel = "04/12/2026"
            )
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                BodyWeightScreenContent(
                    state = uiState,
                    defaultFormTime = { LocalTime.of(7, 30) },
                    onSaveWeight = { _, input, _, _, onSuccess ->
                        if (input.isBlank()) {
                            uiState = uiState.copy(formError = "Informe o peso em kg.")
                        } else {
                            savedWeight = input
                            uiState = uiState.copy(formError = null)
                            onSuccess()
                        }
                    },
                    onDeleteWeight = { deletedId = it },
                    onClearFormError = { uiState = uiState.copy(formError = null) },
                    onClearFeedbackMessage = { uiState = uiState.copy(feedbackMessage = null) }
                )
            }
        }

        // Abre formulário e confere orientação padronizada + validação + envio
        composeRule.onNodeWithText("Registrar pesagem").performClick()
        composeRule.onNodeWithText("Pesagem padronizada", substring = true).assertIsDisplayed()
        composeRule.onAllNodesWithText("04/12/2026").assertCountEquals(2)
        composeRule.onNodeWithText("07:30").assertIsDisplayed()

        composeRule.onNodeWithText("Salvar").performClick()
        composeRule.onNodeWithText("Informe o peso em kg.").assertIsDisplayed()

        composeRule.onNodeWithText("Peso (kg)").performTextInput("79,8")
        composeRule.onNodeWithText("Salvar").performClick()
        assertEquals("79,8", savedWeight)

        // Excluir abre confirmação
        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasContentDescription("Excluir pesagem"))
        composeRule.onNodeWithContentDescription("Excluir pesagem").performClick()
        composeRule.onNodeWithText("Excluir pesagem").assertIsDisplayed()
        composeRule.onNodeWithText("Excluir").performClick()
        assertEquals(10L, deletedId)
        assertTrue(uiState.entries.isNotEmpty())
    }

    @Test
    fun waistTab_switchesFromHubShowsStandardGuideValidatesAndDeletes() {
        var savedWaist: String? = null
        var deletedWaistId: Long? = null
        var uiState by mutableStateOf(
            BodyWeightUiState(
                selectedTab = BodyMeasurementTab.WEIGHT,
                effectiveToday = LocalDate.of(2026, 12, 4),
                waistEntries = listOf(
                    WaistEntryItem(
                        id = 20L,
                        circumferenceCm = 93.2,
                        formattedWaist = "93,2 cm",
                        measuredAtEpochMs = 1_733_299_200_000L,
                        date = LocalDate.of(2026, 12, 4),
                        time = LocalTime.of(7, 30),
                        formattedDateTime = "04/12/2026 • 07:30",
                        isDayRepresentative = true,
                        hasMultipleOnSameDay = false
                    )
                ),
                latestWaistLabel = "93,2 cm",
                latestWaistDateLabel = "04/12/2026",
                waistDeltaLabel = "-0,2 cm",
                waistSeriesDeltaLabel = "-0,8 cm",
                waistValidDaysCount = 2
            )
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                BodyWeightScreenContent(
                    state = uiState,
                    defaultFormTime = { LocalTime.of(7, 30) },
                    onSelectTab = { uiState = uiState.copy(selectedTab = it, formError = null) },
                    onSaveWeight = { _, _, _, _, _ -> },
                    onDeleteWeight = {},
                    onSaveWaist = { _, input, _, _, onSuccess ->
                        if (input.isBlank()) {
                            uiState = uiState.copy(formError = "Informe a medida da cintura em cm.")
                        } else {
                            savedWaist = input
                            uiState = uiState.copy(formError = null)
                            onSuccess()
                        }
                    },
                    onDeleteWaist = { deletedWaistId = it },
                    onClearFormError = { uiState = uiState.copy(formError = null) },
                    onClearFeedbackMessage = { uiState = uiState.copy(feedbackMessage = null) }
                )
            }
        }

        composeRule.onNodeWithText("Cintura")
            .assertIsDisplayed()
            .assertHasClickAction()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithText("Cintura do dia").assertIsDisplayed()
        composeRule.onNodeWithText("Variação acumulada na série: -0,8 cm").assertIsDisplayed()

        composeRule.onNodeWithText("Registrar cintura").performClick()
        composeRule.onNodeWithText("Medição padronizada", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Salvar").performClick()
        composeRule.onNodeWithText("Informe a medida da cintura em cm.").assertIsDisplayed()

        composeRule.onNodeWithText("Cintura (cm)").performTextInput("92,9")
        composeRule.onNodeWithText("Salvar").performClick()
        assertEquals("92,9", savedWaist)

        composeRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasContentDescription("Excluir medida"))
        composeRule.onNodeWithContentDescription("Excluir medida").performClick()
        composeRule.onNodeWithText("Excluir medida").assertIsDisplayed()
        composeRule.onNodeWithText("Excluir").performClick()
        assertEquals(20L, deletedWaistId)
    }

    @Test
    fun trendChart_exposesAccessibleContentDescription() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                MeasurementTrendChart(
                    title = "Evolução do peso",
                    points = listOf(
                        TrendChartPoint("03/12", 80.0, null),
                        TrendChartPoint("04/12", 79.5, 79.75)
                    ),
                    dailyLegendLabel = "Peso do dia",
                    trendLegendLabel = "Tendência",
                    emptyStateText = "Sem dados",
                    unitSuffix = "kg"
                )
            }
        }

        composeRule.onNodeWithContentDescription("Gráfico de Evolução do peso", substring = true)
            .assertExists()
    }
}
