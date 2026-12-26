package com.gymslut.app.feature.today

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import com.gymslut.app.feature.bodyweight.BodyWeightFormatters
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en-rUS-w390dp-h844dp-xhdpi")
class TodayBodyMeasurementLocaleTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun todayScreen_inEnglish_formatsBodyMeasurementSummaryInEnglishWithOneDecimal() {
        val date = LocalDate.of(2026, 12, 25)
        val zone = ZoneId.systemDefault()
        val state = TodayUiState(
            activePlan = TrainingPlanEntity(id = 1L, name = "Upper/Lower", isActive = true, createdAtEpochMs = 0L),
            isLoading = false,
            bodyWeightSummary = "95,5 kg • Tendência 7d: 95,50 kg",
            waistSummary = "103 cm • Tendência 7d: 103,00 cm",
            bodyWeights = listOf(
                BodyWeightEntity(1L, 95.5, BodyWeightFormatters.combineDateAndTime(date.minusDays(1), LocalTime.of(8, 0), zone)),
                BodyWeightEntity(2L, 95.5, BodyWeightFormatters.combineDateAndTime(date, LocalTime.of(8, 0), zone))
            ),
            waistMeasurements = listOf(
                WaistMeasurementEntity(1L, 103.0, BodyWeightFormatters.combineDateAndTime(date, LocalTime.of(8, 0), zone))
            ),
            effectiveToday = date
        )

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                TodayScreenContent(
                    state = state,
                    onSelectDay = {},
                    onNavigateToPlans = {},
                    onStartWorkout = {},
                    onOpenActiveSession = {},
                    onDiscardAndStartWorkout = { _, _ -> },
                    onDiscardInProgressSession = {}
                )
            }
        }

        composeRule.onNodeWithText("Weight: 95.5 kg • 7d trend: 95.5 kg\nWaist: 103 cm")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
