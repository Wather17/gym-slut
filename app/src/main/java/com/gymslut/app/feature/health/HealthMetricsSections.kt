package com.gymslut.app.feature.health

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.health.CorrelationResult
import com.gymslut.app.core.health.HealthPermissionsState
import com.gymslut.app.core.health.HealthRoutineCorrelations
import com.gymslut.app.core.health.HealthWindowSummary
import com.gymslut.app.core.health.HydrationFreshness
import kotlin.math.roundToInt

@Composable
internal fun StepsSectionCard(
    summary: HealthWindowSummary,
    windowDays: Int,
    permissions: HealthPermissionsState
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val locale = rememberAppLocale()

    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Text(
                text = stringResource(R.string.health_steps_title),
                style = MaterialTheme.typography.labelMedium,
                color = GymSlutTheme.colors.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                MiniMetric(
                    stringResource(R.string.health_today_upper),
                    HealthFormatters.formatSteps(summary.todaySteps, locale)
                )
                MiniMetric(
                    stringResource(R.string.health_average_window_label, windowDays),
                    HealthFormatters.formatSteps(summary.averageSteps?.roundToInt(), locale)
                )
                MiniMetric(
                    stringResource(R.string.health_delta_7d_vs_prev),
                    HealthFormatters.formatSignedPercent(summary.stepsWeeklyDeltaPercent)
                )
            }

            val points = summary.metrics.mapNotNull { entry ->
                entry.stepsCount?.let {
                    HealthBarPoint(
                        epochDay = entry.dateEpochDay,
                        label = HealthFormatters.formatShortDate(entry.dateEpochDay, locale),
                        value = it.toDouble()
                    )
                }
            }
            val stepsEmptyText = stringResource(
                if (permissions.stepsGranted) R.string.health_steps_empty_hc
                else R.string.health_steps_no_permission
            )
            HealthBarTrendChart(
                points = points,
                barColor = GymSlutTheme.colors.secondary,
                emptyStateText = stepsEmptyText,
                a11ySummary = stringResource(R.string.health_steps_chart_a11y, windowDays)
            )
        }
    }
}

@Composable
internal fun ActivityEnergySectionCard(
    summary: HealthWindowSummary,
    windowDays: Int
) {
    val spacing = GymSlutTheme.spacing
    val locale = rememberAppLocale()
    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Text(
                text = stringResource(R.string.health_activity_title),
                style = MaterialTheme.typography.labelMedium,
                color = GymSlutTheme.colors.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniMetric(
                    stringResource(R.string.health_activity_active),
                    HealthFormatters.formatKcal(summary.averageActiveCaloriesKcal, locale)
                )
                MiniMetric(
                    stringResource(R.string.health_activity_basal),
                    HealthFormatters.formatKcal(summary.averageRestCaloriesKcal, locale)
                )
                MiniMetric(
                    stringResource(R.string.health_activity_total_est),
                    HealthFormatters.formatKcal(summary.averageTotalCaloriesKcal, locale)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniMetric(
                    stringResource(R.string.health_activity_active_time),
                    HealthFormatters.formatDurationMinutes(summary.averageActiveTimeMinutes?.roundToInt())
                )
                MiniMetric(
                    stringResource(R.string.health_activity_exercise),
                    HealthFormatters.formatDurationMinutes(summary.averageExerciseTimeMinutes?.roundToInt())
                )
                MiniMetric(
                    stringResource(R.string.health_delta_7d_vs_prev),
                    HealthFormatters.formatSignedPercent(summary.energyWeeklyDeltaPercent)
                )
            }
            val points = summary.metrics.mapNotNull { entry ->
                entry.activeCaloriesKcal?.let {
                    HealthBarPoint(
                        epochDay = entry.dateEpochDay,
                        label = HealthFormatters.formatShortDate(entry.dateEpochDay, locale),
                        value = it
                    )
                }
            }
            HealthBarTrendChart(
                points = points,
                barColor = GymSlutTheme.colors.secondary,
                emptyStateText = stringResource(R.string.health_activity_empty),
                a11ySummary = stringResource(R.string.health_activity_chart_a11y, windowDays)
            )
            Text(
                text = stringResource(R.string.health_activity_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = GymSlutTheme.colors.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun HeartRateSectionCard(
    summary: HealthWindowSummary,
    windowDays: Int
) {
    val spacing = GymSlutTheme.spacing
    val locale = rememberAppLocale()
    val latestMinHr = summary.metrics.lastOrNull { it.minHeartRateBpm != null }?.minHeartRateBpm
    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Text(
                text = stringResource(R.string.health_hr_title),
                style = MaterialTheme.typography.labelMedium,
                color = GymSlutTheme.colors.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniMetric(
                    stringResource(R.string.health_hr_min_latest),
                    HealthFormatters.formatBpm(latestMinHr)
                )
                MiniMetric(
                    stringResource(R.string.health_hr_min_avg),
                    HealthFormatters.formatBpm(summary.averageMinHeartRateBpm?.roundToInt())
                )
                MiniMetric(
                    stringResource(R.string.health_hr_mean),
                    HealthFormatters.formatBpm(summary.averageMeanHeartRateBpm?.roundToInt())
                )
            }
            val points = summary.metrics.mapNotNull { entry ->
                entry.minHeartRateBpm?.let {
                    HealthBarPoint(
                        epochDay = entry.dateEpochDay,
                        label = HealthFormatters.formatShortDate(entry.dateEpochDay, locale),
                        value = it.toDouble()
                    )
                }
            }
            HealthBarTrendChart(
                points = points,
                barColor = GymSlutTheme.colors.primary,
                emptyStateText = stringResource(R.string.health_hr_empty),
                a11ySummary = stringResource(R.string.health_hr_chart_a11y, windowDays)
            )
        }
    }
}

@Composable
internal fun CorrelationsSection(
    correlations: HealthRoutineCorrelations,
    hydrationFreshness: HydrationFreshness
) {
    val spacing = GymSlutTheme.spacing
    val locale = rememberAppLocale()
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        CorrelationCard(
            title = stringResource(R.string.health_corr_sleep_diet_title),
            result = correlations.sleepVsDiet
        ) { data ->
            stringResource(
                R.string.health_corr_sleep_diet_body,
                HealthFormatters.formatPercent(data.adequateSleepAdherencePercent),
                data.adequateSleepDays,
                HealthFormatters.formatPercent(data.shortSleepAdherencePercent),
                data.shortSleepDays
            )
        }

        CorrelationCard(
            title = stringResource(R.string.health_corr_sleep_workouts_title),
            result = correlations.sleepVsWorkouts
        ) { data ->
            stringResource(
                R.string.health_corr_sleep_workouts_body,
                HealthFormatters.formatPercent(data.adequateSleepWorkoutRatePercent),
                data.adequateSleepWorkoutDays,
                data.adequateSleepDays,
                HealthFormatters.formatPercent(data.shortSleepWorkoutRatePercent),
                data.shortSleepWorkoutDays,
                data.shortSleepDays
            )
        }

        CorrelationCard(
            title = stringResource(R.string.health_corr_sleep_weight_title),
            result = correlations.sleepVsWeightFluctuation
        ) { data ->
            stringResource(
                R.string.health_corr_sleep_weight_body,
                HealthFormatters.formatSignedKg(data.adequateSleepAverageDeltaKg, locale),
                data.adequateSleepPairs,
                HealthFormatters.formatSignedKg(data.shortSleepAverageDeltaKg, locale),
                data.shortSleepPairs
            )
        }

        CorrelationCard(
            title = stringResource(R.string.health_corr_steps_weight_title),
            result = correlations.stepsVsWeight
        ) { data ->
            val weightText = data.weightWeeklyDeltaKg?.let {
                stringResource(
                    R.string.health_corr_weight_weekly_suffix,
                    HealthFormatters.formatSignedKg(it, locale)
                )
            }.orEmpty()
            stringResource(
                R.string.health_corr_steps_weight_body,
                HealthFormatters.formatSteps(data.recentWeekAverageSteps.roundToInt(), locale),
                HealthFormatters.formatSteps(data.previousWeekAverageSteps.roundToInt(), locale),
                HealthFormatters.formatSignedPercent(data.stepsDeltaPercent),
                weightText
            )
        }

        val staleSuffix = if (hydrationFreshness.isStale && hydrationFreshness.daysSinceLastRecord != null) {
            pluralStringResource(
                R.plurals.health_corr_hydration_stale_suffix,
                hydrationFreshness.daysSinceLastRecord.toInt(),
                hydrationFreshness.daysSinceLastRecord.toInt()
            )
        } else {
            ""
        }
        CorrelationCard(
            title = stringResource(R.string.health_corr_hydration_title),
            result = correlations.hydrationVsRoutine
        ) { data ->
            val dietPart = if (
                data.wellHydratedDietAdherencePercent != null &&
                data.lowHydrationDietAdherencePercent != null
            ) {
                stringResource(
                    R.string.health_corr_hydration_diet_part,
                    HealthFormatters.formatPercent(data.wellHydratedDietAdherencePercent),
                    HealthFormatters.formatPercent(data.lowHydrationDietAdherencePercent)
                )
            } else {
                ""
            }
            stringResource(
                R.string.health_corr_hydration_body,
                HealthFormatters.formatHydrationLiters(data.referenceMl, locale),
                HealthFormatters.formatPercent(data.wellHydratedWorkoutRatePercent),
                HealthFormatters.formatPercent(data.lowHydrationWorkoutRatePercent),
                dietPart,
                staleSuffix
            )
        }
        CorrelationCard(
            title = stringResource(R.string.health_corr_energy_weight_title),
            result = correlations.energyVsWeight
        ) { data ->
            val weightText = data.weightWeeklyDeltaKg?.let {
                stringResource(
                    R.string.health_corr_weight_weekly_suffix,
                    HealthFormatters.formatSignedKg(it, locale)
                )
            }.orEmpty()
            stringResource(
                R.string.health_corr_energy_weight_body,
                HealthFormatters.formatKcal(data.recentWeekAverageTotalKcal, locale),
                HealthFormatters.formatKcal(data.previousWeekAverageTotalKcal, locale),
                HealthFormatters.formatSignedPercent(data.energyDeltaPercent),
                weightText
            )
        }
    }
}

@Composable
private fun <T> CorrelationCard(
    title: String,
    result: CorrelationResult<T>,
    formatAvailable: @Composable (T) -> String
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = GymSlutTheme.colors.onSurface
            )
            when (result) {
                is CorrelationResult.Available -> Text(
                    text = formatAvailable(result.data),
                    style = numeric.metricSmall,
                    color = GymSlutTheme.colors.onSurface
                )
                is CorrelationResult.InsufficientData -> Text(
                    text = result.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
            }
        }
    }
}
