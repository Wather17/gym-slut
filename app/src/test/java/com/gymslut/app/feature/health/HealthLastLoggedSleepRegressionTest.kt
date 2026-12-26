package com.gymslut.app.feature.health

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.health.HealthConnectAvailability
import com.gymslut.app.core.health.HealthInsightsCalculator
import com.gymslut.app.core.health.HealthPermissionsState
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "pt-rBR-w384dp-h1200dp-xxhdpi")
class HealthLastLoggedSleepRegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 25)
    private val zone = ZoneId.of("UTC")

    @Test
    fun resolveLastLoggedSleepEntry_fallsBackToPreviousNightWhenTodayHasNoSleep() {
        val yesterday = DailyHealthMetricEntity(
            dateEpochDay = today.minusDays(1).toEpochDay(),
            sleepDurationMinutes = 532,
            sleepScore = 88,
            sleepEfficiencyPercent = 91.0,
            syncedAtEpochMs = 1L
        )
        val todayNoSleep = DailyHealthMetricEntity(
            dateEpochDay = today.toEpochDay(),
            sleepDurationMinutes = null,
            stepsCount = 4200,
            hydrationMl = 1000,
            syncedAtEpochMs = 2L
        )

        val resolved = resolveLastLoggedSleepEntry(
            latest = todayNoSleep,
            windowMetrics = listOf(yesterday, todayNoSleep),
            referenceToday = today
        )
        assertEquals(yesterday, resolved)

        val empty = resolveLastLoggedSleepEntry(
            latest = todayNoSleep,
            windowMetrics = listOf(todayNoSleep),
            referenceToday = today
        )
        assertNull(empty)
    }

    @Test
    fun healthScreen_whenTodayHasNoSleep_showsPreviousNightDurationScoreAndDate_ptBr() {
        val yesterday = DailyHealthMetricEntity(
            dateEpochDay = today.minusDays(1).toEpochDay(),
            sleepDurationMinutes = 532, // 8h 52min
            sleepScore = 88,
            sleepEfficiencyPercent = 91.0,
            syncedAtEpochMs = 1L
        )
        val todayNoSleep = DailyHealthMetricEntity(
            dateEpochDay = today.toEpochDay(),
            sleepDurationMinutes = null,
            stepsCount = 4200,
            hydrationMl = 1000,
            syncedAtEpochMs = 2L
        )
        val insights = HealthInsightsCalculator.calculate(
            metrics = listOf(yesterday, todayNoSleep),
            mealCheckIns = emptyList(),
            workoutSessions = emptyList(),
            bodyWeights = emptyList(),
            today = today,
            zoneId = zone
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                HealthScreenContent(
                    state = HealthUiState(
                        isLoading = false,
                        availability = HealthConnectAvailability.AVAILABLE,
                        permissions = HealthPermissionsState(true, true, true, true),
                        lastSyncEpochMs = 2L,
                        insights = insights,
                        hasAnyMetrics = true,
                        zoneId = zone
                    )
                )
            }
        }

        // Regression: would have shown "—" before #325 fix
        assertEquals(true, composeRule.onAllNodesWithText("8h 52min").fetchSemanticsNodes().isNotEmpty())
        composeRule.onNodeWithText("Última noite · 24/12").assertIsDisplayed()
        assertEquals(true, composeRule.onAllNodesWithText("88").fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    @Config(sdk = [34], qualifiers = "en-rUS-w384dp-h1200dp-xxhdpi")
    fun healthScreen_whenTodayHasNoSleep_showsDatedEnglishLabel() {
        val yesterday = DailyHealthMetricEntity(
            dateEpochDay = today.minusDays(1).toEpochDay(),
            sleepDurationMinutes = 532,
            syncedAtEpochMs = 1L
        )
        val todayNoSleep = DailyHealthMetricEntity(
            dateEpochDay = today.toEpochDay(),
            sleepDurationMinutes = null,
            stepsCount = 4200,
            syncedAtEpochMs = 2L
        )
        val insights = HealthInsightsCalculator.calculate(
            metrics = listOf(yesterday, todayNoSleep),
            mealCheckIns = emptyList(),
            workoutSessions = emptyList(),
            bodyWeights = emptyList(),
            today = today,
            zoneId = zone
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                HealthScreenContent(
                    state = HealthUiState(
                        isLoading = false,
                        availability = HealthConnectAvailability.AVAILABLE,
                        permissions = HealthPermissionsState(true, true, true, true),
                        lastSyncEpochMs = 2L,
                        insights = insights,
                        hasAnyMetrics = true,
                        zoneId = zone
                    )
                )
            }
        }

        assertEquals(true, composeRule.onAllNodesWithText("8h 52min").fetchSemanticsNodes().isNotEmpty())
        composeRule.onNodeWithText("Last logged night · 12/24").assertIsDisplayed()
    }

    @Test
    fun healthScreen_whenTodayHasSleep_showsDurationWithoutDateSuffix() {
        val todaySleep = DailyHealthMetricEntity(
            dateEpochDay = today.toEpochDay(),
            sleepDurationMinutes = 450, // 7h 30min
            syncedAtEpochMs = 2L
        )
        val insights = HealthInsightsCalculator.calculate(
            metrics = listOf(todaySleep),
            mealCheckIns = emptyList(),
            workoutSessions = emptyList(),
            bodyWeights = emptyList(),
            today = today,
            zoneId = zone
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                HealthScreenContent(
                    state = HealthUiState(
                        isLoading = false,
                        availability = HealthConnectAvailability.AVAILABLE,
                        permissions = HealthPermissionsState(true, true, true, true),
                        lastSyncEpochMs = 2L,
                        insights = insights,
                        hasAnyMetrics = true,
                        zoneId = zone
                    )
                )
            }
        }

        assertEquals(true, composeRule.onAllNodesWithText("7h 30min").fetchSemanticsNodes().isNotEmpty())
        composeRule.onNodeWithText("Última noite registrada").assertIsDisplayed()
    }

    @Test
    fun healthScreen_whenWindowHasNoSleep_showsEmDash() {
        val todayNoSleep = DailyHealthMetricEntity(
            dateEpochDay = today.toEpochDay(),
            sleepDurationMinutes = null,
            stepsCount = 4200,
            syncedAtEpochMs = 2L
        )
        val insights = HealthInsightsCalculator.calculate(
            metrics = listOf(todayNoSleep),
            mealCheckIns = emptyList(),
            workoutSessions = emptyList(),
            bodyWeights = emptyList(),
            today = today,
            zoneId = zone
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                HealthScreenContent(
                    state = HealthUiState(
                        isLoading = false,
                        availability = HealthConnectAvailability.AVAILABLE,
                        permissions = HealthPermissionsState(true, true, true, true),
                        lastSyncEpochMs = 2L,
                        insights = insights,
                        hasAnyMetrics = true,
                        zoneId = zone
                    )
                )
            }
        }

        assertEquals(true, composeRule.onAllNodesWithText("—").fetchSemanticsNodes().isNotEmpty())
        composeRule.onNodeWithText("Última noite registrada").assertIsDisplayed()
    }
}
