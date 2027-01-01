package com.gymslut.app.feature.bodyweight

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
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
import java.time.YearMonth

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

    @Test
    fun collapsibleHistory_groupsByMonthPreservesStatePerTabAndSupportsAccessibility() {
        val dec = YearMonth.of(2026, 12)
        val nov = YearMonth.of(2026, 11)
        var deletedWeightId: Long? = null
        var uiState by mutableStateOf(
            BodyWeightUiState(
                selectedTab = BodyMeasurementTab.WEIGHT,
                effectiveToday = LocalDate.of(2026, 12, 4),
                entries = listOf(
                    BodyWeightEntryItem(1L, 80.0, "80 kg", 4_000L, LocalDate.of(2026, 12, 4), LocalTime.of(7, 0), "04/12/2026 • 07:00", true, false),
                    BodyWeightEntryItem(2L, 80.4, "80,4 kg", 3_000L, LocalDate.of(2026, 12, 1), LocalTime.of(7, 0), "01/12/2026 • 07:00", true, false),
                    BodyWeightEntryItem(3L, 81.2, "81,2 kg", 2_000L, LocalDate.of(2026, 11, 20), LocalTime.of(7, 0), "20/11/2026 • 07:00", true, false)
                ),
                waistEntries = listOf(
                    WaistEntryItem(10L, 92.5, "92,5 cm", 4_000L, LocalDate.of(2026, 12, 4), LocalTime.of(7, 0), "04/12/2026 • 07:00", true, false),
                    WaistEntryItem(11L, 93.4, "93,4 cm", 2_000L, LocalDate.of(2026, 11, 15), LocalTime.of(7, 0), "15/11/2026 • 07:00", true, false)
                ),
                expandedWeightMonths = setOf(dec),
                expandedWaistMonths = setOf(dec)
            )
        )

        fun toggle(tab: BodyMeasurementTab, ym: YearMonth) {
            uiState = when (tab) {
                BodyMeasurementTab.WEIGHT -> {
                    val current = uiState.expandedWeightMonths ?: setOf(dec)
                    uiState.copy(expandedWeightMonths = if (ym in current) current - ym else current + ym)
                }
                BodyMeasurementTab.WAIST -> {
                    val current = uiState.expandedWaistMonths ?: setOf(dec)
                    uiState.copy(expandedWaistMonths = if (ym in current) current - ym else current + ym)
                }
            }
        }

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                BodyWeightScreenContent(
                    state = uiState,
                    onSelectTab = { uiState = uiState.copy(selectedTab = it) },
                    onSaveWeight = { _, _, _, _, _ -> },
                    onDeleteWeight = { deletedWeightId = it },
                    onClearFormError = {},
                    onClearFeedbackMessage = {},
                    onToggleHistoryMonth = ::toggle
                )
            }
        }

        // Dezembro inicia expandido com 2 registros; Novembro inicia recolhido com 1 registro
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Dezembro 2026"))
        composeRule.onNodeWithText("Dezembro 2026", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("2 registros", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNode(
            hasText("Dezembro 2026") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        ).assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expandido"))

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("80 kg"))
        composeRule.onNodeWithText("80 kg").assertIsDisplayed()
        composeRule.onNodeWithText("81,2 kg").assertDoesNotExist()

        // Expande Novembro e confere que a ação de exclusão fica acessível
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Novembro 2026"))
        composeRule.onNode(
            hasText("Novembro 2026") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        ).assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Recolhido"))
            .performClick()

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("81,2 kg"))
        composeRule.onNodeWithText("81,2 kg").assertIsDisplayed()
        composeRule.onNode(
            hasText("Novembro 2026") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        ).assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expandido"))

        // Recolhe Dezembro em Peso; Cintura mantém Dezembro expandido e Novembro recolhido
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Dezembro 2026"))
        composeRule.onNodeWithText("Dezembro 2026").performClick()
        composeRule.onNodeWithText("80 kg").assertDoesNotExist()

        // Excluir item do mês expandido (Novembro)
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasContentDescription("Excluir pesagem"))
        composeRule.onNodeWithContentDescription("Excluir pesagem").performClick()
        composeRule.onNodeWithText("Excluir").performClick()
        assertEquals(3L, deletedWeightId)

        // Troca para Cintura: Dezembro segue expandido e Novembro recolhido
        composeRule.onNodeWithText("Cintura").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("92,5 cm"))
        composeRule.onNodeWithText("92,5 cm").assertIsDisplayed()
        composeRule.onNodeWithText("93,4 cm").assertDoesNotExist()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Novembro 2026"))
        composeRule.onNodeWithText("Novembro 2026").performClick()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("93,4 cm"))
        composeRule.onNodeWithText("93,4 cm").assertIsDisplayed()

        // Volta para Peso: estado anterior preservado (Dezembro recolhido, Novembro expandido)
        composeRule.onNodeWithText("Peso").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithText("80 kg").assertDoesNotExist()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("81,2 kg"))
        composeRule.onNodeWithText("81,2 kg").assertIsDisplayed()
    }

    @Test
    fun collapsibleHistory_emptyState_showsNoMonthHeader() {
        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                BodyWeightScreenContent(
                    state = BodyWeightUiState(effectiveToday = LocalDate.of(2026, 12, 4)),
                    onSaveWeight = { _, _, _, _, _ -> },
                    onDeleteWeight = {},
                    onClearFormError = {},
                    onClearFeedbackMessage = {}
                )
            }
        }

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Nenhuma pesagem registrada"))
        composeRule.onNodeWithText("Nenhuma pesagem registrada").assertIsDisplayed()
        composeRule.onNodeWithText("Dezembro 2026").assertDoesNotExist()
    }

    @Test
    fun isMeasurementDateSelectable_preventsNegativeEpochInUtcPlusZones() {
        val epochDayZeroUtcMs = LocalDate.of(1970, 1, 1)
            .atStartOfDay(java.time.ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val epochDayOneUtcMs = LocalDate.of(1970, 1, 2)
            .atStartOfDay(java.time.ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        org.junit.Assert.assertFalse(isMeasurementDateSelectable(-86_400_000L, java.time.ZoneOffset.UTC))
        org.junit.Assert.assertTrue(isMeasurementDateSelectable(epochDayZeroUtcMs, java.time.ZoneOffset.UTC))
        org.junit.Assert.assertTrue(
            isMeasurementDateSelectable(epochDayZeroUtcMs, java.time.ZoneId.of("America/Sao_Paulo"))
        )
        org.junit.Assert.assertFalse(
            isMeasurementDateSelectable(epochDayZeroUtcMs, java.time.ZoneId.of("UTC+2"))
        )
        org.junit.Assert.assertTrue(
            isMeasurementDateSelectable(epochDayOneUtcMs, java.time.ZoneId.of("UTC+2"))
        )
    }
}
