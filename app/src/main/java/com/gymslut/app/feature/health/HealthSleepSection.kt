package com.gymslut.app.feature.health

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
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
import com.gymslut.app.core.health.HealthPermissionsState
import com.gymslut.app.core.health.HealthWindowSummary
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

internal fun resolveLastLoggedSleepEntry(
    latest: DailyHealthMetricEntity?,
    windowMetrics: List<DailyHealthMetricEntity>,
    referenceToday: LocalDate
): DailyHealthMetricEntity? {
    val todayEpochDay = referenceToday.toEpochDay()
    return latest?.takeIf { it.dateEpochDay == todayEpochDay && it.sleepDurationMinutes != null }
        ?: windowMetrics
            .filter { it.dateEpochDay <= todayEpochDay && it.sleepDurationMinutes != null }
            .maxByOrNull { it.dateEpochDay }
        ?: latest?.takeIf { it.dateEpochDay <= todayEpochDay && it.sleepDurationMinutes != null }
}

@Composable
internal fun SleepSectionCard(
    latest: DailyHealthMetricEntity?,
    summary: HealthWindowSummary,
    referenceToday: LocalDate,
    windowDays: Int,
    zoneId: ZoneId,
    permissions: HealthPermissionsState
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val locale = rememberAppLocale()
    val lastLoggedSleep = resolveLastLoggedSleepEntry(
        latest = latest,
        windowMetrics = summary.metrics,
        referenceToday = referenceToday
    )
    val shortDateSuffix = lastLoggedSleep
        ?.takeIf { it.dateEpochDay != referenceToday.toEpochDay() }
        ?.let { HealthFormatters.formatShortDate(it.dateEpochDay, locale) }

    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Text(
                text = stringResource(R.string.health_sleep_title),
                style = MaterialTheme.typography.labelMedium,
                color = GymSlutTheme.colors.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = HealthFormatters.formatDurationMinutes(lastLoggedSleep?.sleepDurationMinutes),
                        style = numeric.metricLarge,
                        color = GymSlutTheme.colors.onSurface
                    )
                    val windowLabel = if (lastLoggedSleep?.sleepStartEpochMs != null && lastLoggedSleep.sleepEndEpochMs != null) {
                        val timeRange = "${HealthFormatters.formatTime(lastLoggedSleep.sleepStartEpochMs, zoneId)} → ${
                            HealthFormatters.formatTime(lastLoggedSleep.sleepEndEpochMs, zoneId)
                        }"
                        if (shortDateSuffix != null) "$timeRange · $shortDateSuffix" else timeRange
                    } else if (shortDateSuffix != null) {
                        stringResource(R.string.health_sleep_last_night_dated, shortDateSuffix)
                    } else {
                        stringResource(R.string.health_sleep_last_night)
                    }
                    Text(
                        text = windowLabel,
                        style = numeric.metricSmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = stringResource(R.string.health_average_window_label, windowDays),
                        style = MaterialTheme.typography.labelSmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                    Text(
                        text = HealthFormatters.formatDurationMinutes(summary.averageSleepMinutes?.roundToInt()),
                        style = numeric.metricMedium,
                        color = GymSlutTheme.colors.onSurface
                    )
                }
            }

            val hasStages = lastLoggedSleep != null && (
                lastLoggedSleep.sleepDeepMinutes != null ||
                    lastLoggedSleep.sleepRemMinutes != null ||
                    lastLoggedSleep.sleepLightMinutes != null ||
                    lastLoggedSleep.sleepAwakeMinutes != null
                )
            if (hasStages) {
                SleepStagesBar(
                    deepMinutes = lastLoggedSleep.sleepDeepMinutes ?: 0,
                    remMinutes = lastLoggedSleep.sleepRemMinutes ?: 0,
                    lightMinutes = lastLoggedSleep.sleepLightMinutes ?: 0,
                    awakeMinutes = lastLoggedSleep.sleepAwakeMinutes ?: 0
                )
            } else {
                Text(
                    text = stringResource(R.string.health_sleep_no_stages),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
            }

            HorizontalDivider(
                thickness = spacing.hairline,
                color = GymSlutTheme.colors.outlineVariant
            )

            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    MiniMetric(
                        label = stringResource(R.string.health_sleep_gte_7h),
                        value = pluralStringResource(
                            R.plurals.health_nights_count,
                            summary.adequateNightsCount,
                            summary.adequateNightsCount
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    MiniMetric(
                        label = stringResource(R.string.health_sleep_lt_6h),
                        value = pluralStringResource(
                            R.plurals.health_nights_count,
                            summary.shortNightsCount,
                            summary.shortNightsCount
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                val efficiencyPercent = lastLoggedSleep?.sleepEfficiencyPercent ?: summary.averageSleepEfficiencyPercent
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    MiniMetric(
                        label = stringResource(R.string.health_sleep_avg_schedule),
                        value = "${HealthFormatters.formatMinuteOfDay(summary.averageBedtimeMinuteOfDay)} → ${
                            HealthFormatters.formatMinuteOfDay(summary.averageWakeTimeMinuteOfDay)
                        }",
                        modifier = Modifier.weight(1f)
                    )
                    if (efficiencyPercent != null) {
                        MiniMetric(
                            label = stringResource(R.string.health_sleep_efficiency),
                            value = HealthFormatters.formatPercent(efficiencyPercent),
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                if (lastLoggedSleep?.sleepScore != null || summary.sleepScoreDaysCount > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        MiniMetric(
                            label = stringResource(R.string.health_sleep_score_night),
                            value = lastLoggedSleep?.sleepScore?.toString() ?: "—",
                            modifier = Modifier.weight(1f)
                        )
                        MiniMetric(
                            label = stringResource(R.string.health_sleep_score_avg, windowDays),
                            value = summary.averageSleepScore?.roundToInt()?.toString() ?: "—",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            val sleepPoints = summary.metrics.mapNotNull { entry ->
                entry.sleepDurationMinutes?.let {
                    HealthBarPoint(
                        epochDay = entry.dateEpochDay,
                        label = HealthFormatters.formatShortDate(entry.dateEpochDay, locale),
                        value = it.toDouble()
                    )
                }
            }
            val sleepEmptyText = stringResource(
                if (permissions.sleepGranted) R.string.health_sleep_empty_hc
                else R.string.health_sleep_no_permission
            )
            HealthBarTrendChart(
                points = sleepPoints,
                referenceValue = 420.0,
                referenceLabel = stringResource(R.string.health_sleep_ref_7h),
                barColor = GymSlutTheme.colors.primary,
                emptyStateText = sleepEmptyText,
                a11ySummary = stringResource(R.string.health_sleep_chart_a11y, windowDays)
            )
        }
    }
}
