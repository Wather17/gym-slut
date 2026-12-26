package com.gymslut.app.feature.history

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.core.workout.ExerciseHistoryMetric
import com.gymslut.app.core.workout.ExerciseMetricsFormatter
import com.gymslut.app.core.workout.ExercisePrRecord
import com.gymslut.app.core.workout.ExerciseProgressPoint
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.localization.CatalogLocalization
import com.gymslut.app.data.model.ExerciseHistoryRow
import java.util.Locale

@Composable
fun ExerciseHistoryScreen(
    viewModel: ExerciseHistoryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ExerciseHistoryScreenContent(
        state = state,
        onSelectMetric = viewModel::selectChartMetric
    )
}

@Composable
internal fun ExerciseHistoryScreenContent(
    state: ExerciseHistoryUiState,
    onSelectMetric: (ExerciseHistoryMetric) -> Unit = {}
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val locale = rememberAppLocale()

    if (state.entries.isEmpty()) {
        GymSlutEmptyState(
            title = stringResource(R.string.exercise_history_empty_title),
            description = stringResource(R.string.exercise_history_empty_description),
            modifier = Modifier.background(GymSlutTheme.colors.background)
        )
        return
    }

    val localizedExerciseName = if (state.exerciseName.isBlank()) {
        stringResource(R.string.history_exercise_fallback)
    } else {
        CatalogLocalization.localizeExerciseSnapshotName(
            name = state.exerciseName,
            locale = locale
        )
    }
    val localizedEquipmentName = if (state.equipmentName.isBlank()) {
        ""
    } else {
        CatalogLocalization.localizeEquipmentSnapshotName(
            name = state.equipmentName,
            locale = locale
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(GymSlutTheme.colors.background),
        contentPadding = PaddingValues(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.sm)
    ) {
        item {
            Column(
                modifier = Modifier.padding(bottom = spacing.xs),
                verticalArrangement = Arrangement.spacedBy(GymSlutTheme.spacing.xxs)
            ) {
                Text(
                    text = localizedExerciseName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = GymSlutTheme.colors.onBackground
                )
                if (localizedEquipmentName.isNotBlank()) {
                    Text(
                        text = localizedEquipmentName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(
                    text = stringResource(R.string.exercise_history_prs_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = GymSlutTheme.colors.onBackground
                )
                if (state.personalRecords.isEmpty()) {
                    Text(
                        text = stringResource(R.string.exercise_history_prs_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                } else {
                    state.personalRecords.forEach { record ->
                        PersonalRecordCard(record, locale)
                    }
                    if (
                        state.trackingType == ExerciseTrackingType.WEIGHT_REPS &&
                        state.personalRecords.none { it.metric == ExerciseHistoryMetric.ESTIMATED_ONE_REP_MAX }
                    ) {
                        Text(
                            text = stringResource(R.string.exercise_history_e1rm_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = GymSlutTheme.colors.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(
                    text = stringResource(R.string.exercise_history_evolution_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = GymSlutTheme.colors.onBackground
                )
                if (state.chartPoints.size < 2 || state.selectedChartMetric == null) {
                    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.exercise_history_evolution_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = GymSlutTheme.colors.onSurfaceVariant,
                            modifier = Modifier.padding(spacing.lg)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs)
                        ) {
                            state.chartMetrics.forEach { metric ->
                                GymSlutFilterChip(
                                    selected = metric == state.selectedChartMetric,
                                    onClick = { onSelectMetric(metric) },
                                    label = metric.localizedLabel(locale)
                                )
                            }
                        }
                        ExerciseProgressChart(
                            metric = state.selectedChartMetric,
                            points = state.chartPoints,
                            locale = locale
                        )
                    }
                }
            }
        }

        items(state.entries, key = { it.sessionId }) { entry ->
            val displayDate = if (entry.startedAtEpochMs > 0L) {
                HistoryFormatters.formatEpochMs(entry.startedAtEpochMs, locale = locale)
            } else {
                entry.formattedDate
            }
            val localizedSummary = localizedSessionSummary(entry.sets, locale) ?: entry.sessionSummary
            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = displayDate,
                            style = MaterialTheme.typography.titleMedium,
                            color = GymSlutTheme.colors.onSurface
                        )
                        Text(
                            text = entry.workoutName,
                            style = MaterialTheme.typography.labelMedium,
                            color = GymSlutTheme.colors.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f)
                        )
                        if (entry.isPersonalRecord) {
                            GymSlutStatusBadge(text = stringResource(R.string.exercise_history_pr_badge))
                        }
                    }
                    localizedSummary?.let { summary ->
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.labelMedium,
                            color = GymSlutTheme.colors.primary
                        )
                    }
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = GymSlutTheme.colors.outlineVariant
                    )
                    entry.sets.forEach { set ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "S${set.setNumber}",
                                style = numeric.metricSmall,
                                color = GymSlutTheme.colors.onSurfaceVariant
                            )
                            Text(
                                text = HistoryFormatters.formatSetSummary(set, locale),
                                style = numeric.metricMedium,
                                color = GymSlutTheme.colors.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun localizedSessionSummary(
    rows: List<ExerciseHistoryRow>,
    locale: Locale
): String? {
    val completed = rows.filter { it.completed }
    val type = completed.firstOrNull()?.trackingTypeSnapshot ?: return null
    return when (type) {
        ExerciseTrackingType.WEIGHT_REPS -> {
            val volume = completed
                .filter { it.reps > 0 && it.weightKg.isFinite() && it.weightKg >= 0.0 }
                .sumOf { it.weightKg * it.reps }
            stringResource(
                R.string.history_session_summary_volume,
                HistoryFormatters.formatKg(volume, locale)
            )
        }
        ExerciseTrackingType.BODYWEIGHT_REPS -> {
            val reps = completed.sumOf { it.reps.coerceAtLeast(0) }
            stringResource(R.string.history_session_summary_total_reps, reps)
        }
        ExerciseTrackingType.DURATION -> {
            val seconds = completed.sumOf { it.durationSeconds?.coerceAtLeast(0) ?: 0 }
            stringResource(
                R.string.history_session_summary_total_duration,
                ExerciseMetricsFormatter.formatIsometricDuration(seconds)
            )
        }
        ExerciseTrackingType.CARDIO_TIME_DISTANCE -> {
            val seconds = completed.sumOf { it.durationSeconds?.coerceAtLeast(0) ?: 0 }
            val distance = completed.sumOf {
                it.distanceKm?.takeIf(Double::isFinite)?.coerceAtLeast(0.0) ?: 0.0
            }
            ExerciseMetricsFormatter.formatCardioSummary(
                durationSeconds = seconds,
                distanceKm = distance.takeIf { it > 0.0 }
            )
        }
    }
}

@Composable
private fun PersonalRecordCard(
    record: ExercisePrRecord,
    locale: Locale
) {
    val spacing = GymSlutTheme.spacing
    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            Text(
                text = record.metric.localizedLabel(locale),
                style = MaterialTheme.typography.labelMedium,
                color = GymSlutTheme.colors.onSurfaceVariant
            )
            Text(
                text = HistoryFormatters.formatPrValue(record, locale),
                style = GymSlutTheme.numericTypography.metricMedium,
                color = GymSlutTheme.colors.onSurface
            )
            Text(
                text = stringResource(
                    R.string.exercise_history_pr_achieved,
                    HistoryFormatters.formatEpochMs(record.achievedAtEpochMs, locale = locale)
                ),
                style = MaterialTheme.typography.labelSmall,
                color = GymSlutTheme.colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ExerciseProgressChart(
    metric: ExerciseHistoryMetric,
    points: List<ExerciseProgressPoint>,
    locale: Locale
) {
    val spacing = GymSlutTheme.spacing
    val lineColor = GymSlutTheme.colors.primary
    val pointColor = GymSlutTheme.colors.primary
    val prefix = stringResource(R.string.exercise_history_chart_a11y_prefix, metric.localizedLabel(locale))
    val chartDescription = buildString {
        append(prefix)
        append(
            points.joinToString(separator = "; ") {
                "${HistoryFormatters.formatEpochMs(it.dateEpochMs, locale = locale)} ${formatMetricValue(metric, it.value, locale)}"
            }
        )
    }

    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Text(
                text = points.lastOrNull()?.let { formatMetricValue(metric, it.value, locale) }.orEmpty(),
                style = GymSlutTheme.numericTypography.metricMedium,
                color = GymSlutTheme.colors.onSurface
            )
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .semantics { contentDescription = chartDescription }
            ) {
                if (points.isEmpty()) return@Canvas
                val horizontalPadding = 12.dp.toPx()
                val verticalPadding = 12.dp.toPx()
                val values = points.map { it.value }
                val minValue = values.minOrNull() ?: 0.0
                val maxValue = values.maxOrNull() ?: minValue
                val range = (maxValue - minValue).takeIf { it > 0.0 } ?: 1.0
                val graphWidth = (size.width - horizontalPadding * 2).coerceAtLeast(1f)
                val graphHeight = (size.height - verticalPadding * 2).coerceAtLeast(1f)
                val coordinates = values.mapIndexed { index, value ->
                    val x = if (values.size == 1) {
                        size.width / 2f
                    } else {
                        horizontalPadding + graphWidth * index / (values.size - 1)
                    }
                    val normalized = ((value - minValue) / range).toFloat()
                    val y = size.height - verticalPadding - graphHeight * normalized
                    Offset(x, y)
                }
                val path = Path().apply {
                    coordinates.forEachIndexed { index, point ->
                        if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
                    }
                }
                drawPath(path, color = lineColor, style = Stroke(width = 3.dp.toPx())) // ds-ignore: chart line stroke width
                coordinates.forEach { point ->
                    drawCircle(color = pointColor, radius = 5.dp.toPx(), center = point) // ds-ignore: chart data point radius
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = HistoryFormatters.formatEpochMs(points.first().dateEpochMs, locale = locale),
                    style = MaterialTheme.typography.labelSmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
                Text(
                    text = HistoryFormatters.formatEpochMs(points.last().dateEpochMs, locale = locale),
                    style = MaterialTheme.typography.labelSmall,
                    color = GymSlutTheme.colors.onSurfaceVariant,
                    textAlign = TextAlign.End
                )
            }
        }
    }
}

private fun formatMetricValue(
    metric: ExerciseHistoryMetric,
    value: Double,
    locale: Locale
): String =
    HistoryFormatters.formatPrValue(
        ExercisePrRecord(
            metric = metric,
            value = value,
            sessionId = 0L,
            achievedAtEpochMs = 0L
        ),
        locale = locale
    )
