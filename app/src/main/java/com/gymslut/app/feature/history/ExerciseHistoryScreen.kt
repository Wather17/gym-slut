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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.workout.ExerciseHistoryMetric
import com.gymslut.app.core.workout.ExercisePrRecord
import com.gymslut.app.core.workout.ExerciseProgressPoint
import com.gymslut.app.data.local.entity.ExerciseTrackingType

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

    if (state.entries.isEmpty()) {
        GymSlutEmptyState(
            title = "Sem histórico registrado",
            description = "Nenhuma sessão concluída registrada para este exercício.",
            modifier = Modifier.background(MaterialTheme.colorScheme.background)
        )
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.sm)
    ) {
        item {
            Column(
                modifier = Modifier.padding(bottom = spacing.xs),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = state.exerciseName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (state.equipmentName.isNotBlank()) {
                    Text(
                        text = state.equipmentName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(
                    text = "Recordes pessoais",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (state.personalRecords.isEmpty()) {
                    Text(
                        text = "Ainda não há séries elegíveis para calcular recordes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    state.personalRecords.forEach { record ->
                        PersonalRecordCard(record)
                    }
                    if (
                        state.trackingType == ExerciseTrackingType.WEIGHT_REPS &&
                        state.personalRecords.none { it.metric == ExerciseHistoryMetric.ESTIMATED_ONE_REP_MAX }
                    ) {
                        Text(
                            text = "e1RM indisponível: registre séries entre 1 e 15 repetições.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(
                    text = "Evolução por sessão",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (state.chartPoints.size < 2 || state.selectedChartMetric == null) {
                    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Registre mais uma sessão concluída para comparar a evolução.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                    label = metric.label
                                )
                            }
                        }
                        ExerciseProgressChart(
                            metric = state.selectedChartMetric,
                            points = state.chartPoints
                        )
                    }
                }
            }
        }

        items(state.entries, key = { it.sessionId }) { entry ->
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
                            text = entry.formattedDate,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = entry.workoutName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f)
                        )
                        if (entry.isPersonalRecord) {
                            GymSlutStatusBadge(text = "PR")
                        }
                    }
                    entry.sessionSummary?.let { summary ->
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = MaterialTheme.colorScheme.outlineVariant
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
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = HistoryFormatters.formatSetSummary(set),
                                style = numeric.metricMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonalRecordCard(record: ExercisePrRecord) {
    val spacing = GymSlutTheme.spacing
    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            Text(
                text = record.metric.label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = HistoryFormatters.formatPrValue(record),
                style = GymSlutTheme.numericTypography.metricMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Alcançado em ${HistoryFormatters.formatEpochMs(record.achievedAtEpochMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ExerciseProgressChart(
    metric: ExerciseHistoryMetric,
    points: List<ExerciseProgressPoint>
) {
    val spacing = GymSlutTheme.spacing
    val lineColor = MaterialTheme.colorScheme.primary
    val pointColor = MaterialTheme.colorScheme.primary
    val chartDescription = buildString {
        append("Gráfico de ")
        append(metric.label)
        append(": ")
        append(
            points.joinToString(separator = "; ") {
                "${HistoryFormatters.formatEpochMs(it.dateEpochMs)} ${formatMetricValue(metric, it.value)}"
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
                text = points.lastOrNull()?.let { formatMetricValue(metric, it.value) }.orEmpty(),
                style = GymSlutTheme.numericTypography.metricMedium,
                color = MaterialTheme.colorScheme.onSurface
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
                drawPath(path, color = lineColor, style = Stroke(width = 3.dp.toPx()))
                coordinates.forEach { point ->
                    drawCircle(color = pointColor, radius = 5.dp.toPx(), center = point)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = HistoryFormatters.formatEpochMs(points.first().dateEpochMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = HistoryFormatters.formatEpochMs(points.last().dateEpochMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End
                )
            }
        }
    }
}

private fun formatMetricValue(metric: ExerciseHistoryMetric, value: Double): String =
    HistoryFormatters.formatPrValue(
        ExercisePrRecord(
            metric = metric,
            value = value,
            sessionId = 0L,
            achievedAtEpochMs = 0L
        )
    )
