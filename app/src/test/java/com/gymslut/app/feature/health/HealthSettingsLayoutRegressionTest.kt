package com.gymslut.app.feature.health

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.health.HealthConnectAvailability
import com.gymslut.app.core.health.HealthInsightsCalculator
import com.gymslut.app.core.health.HealthPermissionsState
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import com.gymslut.app.feature.settings.HealthConnectSettingsUiState
import com.gymslut.app.feature.settings.SettingsScreenContent
import com.gymslut.app.feature.settings.SettingsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "pt-rBR-w384dp-h800dp-xxhdpi")
class HealthSettingsLayoutRegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun statusBadge_staysSingleLine_evenInNarrowWidthAtLargeFontScale() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.5f)
            ) {
                GymSlutTheme(themeMode = ThemeMode.DARK) {
                    Box(modifier = Modifier.width(64.dp)) {
                        GymSlutStatusBadge(text = "CONNECTED")
                    }
                }
            }
        }

        val bounds = composeRule.onNodeWithText("CONNECTED", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val heightDp = (bounds.bottom - bounds.top).value
        // Single line at 11sp * 1.5 = 16.5sp (~24dp max with line height, never 3 vertical lines)
        assertTrue("Expected single-line badge height <= 36dp, got ${heightDp}dp", heightDp <= 36f)
    }

    @Test
    fun settingsHealthConnectCard_keepsBadgeSingleLine_atLargeFontScale() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.5f)
            ) {
                GymSlutTheme(themeMode = ThemeMode.DARK) {
                    Box(modifier = Modifier.width(384.dp).height(800.dp)) {
                        SettingsScreenContent(
                            state = SettingsUiState(
                                healthConnect = HealthConnectSettingsUiState(
                                    availability = HealthConnectAvailability.AVAILABLE,
                                    permissions = HealthPermissionsState(
                                        sleepGranted = true,
                                        stepsGranted = true,
                                        hydrationGranted = true,
                                        historyGranted = true
                                    )
                                )
                            ),
                            onSelectThemeMode = {},
                            onSetKeepScreenOn = {},
                            onSetHapticFeedbackEnabled = {},
                            onSetAutoStartRestTimer = {},
                            onSetRestTimerVibrationEnabled = {},
                            onExportBackupClick = {},
                            onRestoreBackupClick = {},
                            onConfirmRestore = {},
                            onCancelRestore = {},
                            onClearFeedback = {}
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText("CONECTADO").performScrollTo().assertIsDisplayed()
        val bounds = composeRule.onNodeWithText("CONECTADO").getUnclippedBoundsInRoot()
        val heightDp = (bounds.bottom - bounds.top).value
        assertTrue("Expected CONECTADO badge single-line height <= 36dp, got ${heightDp}dp", heightDp <= 36f)
    }

    @Test
    fun healthScreen_hydrationButtonsFormEqualHeight2x2Grid_andSleepMetricsDoNotOverlap() {
        val sampleDate = LocalDate.of(2026, 12, 19)
        val zone = ZoneId.of("UTC")
        val dayMs = { offset: Long, h: Int ->
            sampleDate.minusDays(offset).atTime(h, 0).atZone(zone).toInstant().toEpochMilli()
        }
        val metrics = (6 downTo 0).map { offset ->
            DailyHealthMetricEntity(
                dateEpochDay = sampleDate.minusDays(offset.toLong()).toEpochDay(),
                sleepDurationMinutes = if (offset % 2 == 0) 340 else 445,
                sleepStartEpochMs = dayMs(offset.toLong() + 1L, 23),
                sleepEndEpochMs = dayMs(offset.toLong(), 7),
                sleepScore = 78,
                sleepEfficiencyPercent = 88.0,
                stepsCount = 6_420,
                hydrationMl = 1_500,
                syncedAtEpochMs = dayMs(0L, 9)
            )
        }
        val insights = HealthInsightsCalculator.calculate(
            metrics = metrics,
            mealCheckIns = emptyList(),
            workoutSessions = emptyList(),
            bodyWeights = emptyList(),
            today = sampleDate,
            zoneId = zone
        )

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.5f)
            ) {
                GymSlutTheme(themeMode = ThemeMode.DARK) {
                    Box(modifier = Modifier.width(384.dp).height(800.dp)) {
                        HealthScreenContent(
                            state = HealthUiState(
                                isLoading = false,
                                availability = HealthConnectAvailability.AVAILABLE,
                                permissions = HealthPermissionsState(true, true, true, true),
                                lastSyncEpochMs = dayMs(0L, 9),
                                insights = insights,
                                hasAnyMetrics = true,
                                zoneId = zone
                            )
                        )
                    }
                }
            }
        }

        // Sleep metrics: 2-column grid cells must not overlap horizontally
        composeRule.onNodeWithText("≥ 7H").performScrollTo()
        val gte7 = composeRule.onNodeWithText("≥ 7H").getUnclippedBoundsInRoot()
        val lt6 = composeRule.onNodeWithText("< 6H").getUnclippedBoundsInRoot()
        assertTrue("Expected ≥ 7H and < 6H not to overlap", gte7.right <= lt6.left)

        // Hydration 2x2 grid: equal height per row and side-by-side
        composeRule.onNodeWithTag("hydration_btn_250").performScrollTo()
        val b250 = composeRule.onNodeWithTag("hydration_btn_250").getUnclippedBoundsInRoot()
        val b500 = composeRule.onNodeWithTag("hydration_btn_500").getUnclippedBoundsInRoot()
        assertEquals((b250.bottom - b250.top).value, (b500.bottom - b500.top).value, 1f)
        assertTrue("Expected +250 and +500 side-by-side", b250.right <= b500.left)

        composeRule.onNodeWithTag("hydration_btn_other").performScrollTo()
        val bOther = composeRule.onNodeWithTag("hydration_btn_other").getUnclippedBoundsInRoot()
        val bTotal = composeRule.onNodeWithTag("hydration_btn_total").getUnclippedBoundsInRoot()
        assertEquals((bOther.bottom - bOther.top).value, (bTotal.bottom - bTotal.top).value, 1f)
        assertTrue("Expected + Other and Set daily total side-by-side", bOther.right <= bTotal.left)
    }
}
