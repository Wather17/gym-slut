package com.gymslut.app.feature.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.localization.CatalogLocalization
import com.gymslut.app.data.local.localization.localizedLabel
import com.gymslut.app.core.workout.WorkoutAnalyticsSummary
import java.util.Locale

@Composable
fun HistoryScreen(
    onOpenSessionDetail: (Long) -> Unit,
    onOpenExerciseHistory: (Long) -> Unit,
    viewModel: HistoryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        viewModel.refreshDate()
        onPauseOrDispose {}
    }

    HistoryScreenContent(
        state = state,
        onOpenSessionDetail = onOpenSessionDetail,
        onOpenExerciseHistory = onOpenExerciseHistory
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HistoryScreenContent(
    state: HistoryUiState,
    onOpenSessionDetail: (Long) -> Unit,
    onOpenExerciseHistory: (Long) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val locale = rememberAppLocale()
    var showExercisePicker by remember { mutableStateOf(false) }
    var muscleDays by rememberSaveable { mutableStateOf(7L) }
    var muscleExpanded by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(GymSlutTheme.colors.background)
            .testTag("history_list"),
        contentPadding = PaddingValues(spacing.lg, spacing.md, spacing.lg, spacing.xl),
        verticalArrangement = Arrangement.spacedBy(spacing.sm)
    ) {
        state.analytics?.let { analytics ->
            item(key = "workout_summary") {
                WorkoutSummaryCard(analytics = analytics, locale = locale)
            }
        }

        if (state.catalogExercises.isNotEmpty()) {
            item(key = "exercise_picker") {
                GymSlutSecondaryButton(
                    onClick = { showExercisePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.history_exercise_picker_button))
                }
            }
        }

        item(key = "muscle_distribution") {
            MuscleDistributionCard(
                distribution = if (muscleDays == 7L) {
                    state.muscleDistribution7d
                } else {
                    state.muscleDistribution30d
                },
                selectedDays = muscleDays,
                onSelectDays = { muscleDays = it },
                expanded = muscleExpanded,
                onToggleExpanded = { muscleExpanded = !muscleExpanded },
                locale = locale
            )
        }

        if (state.sessions.isEmpty()) {
            item(key = "empty_state") {
                GymSlutEmptyState(
                    title = stringResource(R.string.history_empty_title),
                    description = stringResource(R.string.history_empty_description)
                )
            }
        } else {
            item(key = "recent_workouts_header") {
                Text(
                    text = stringResource(R.string.history_recent_workouts_header),
                    style = MaterialTheme.typography.labelMedium,
                    color = GymSlutTheme.colors.onSurfaceVariant,
                    modifier = Modifier.padding(top = spacing.xs)
                )
            }

            items(state.sessions, key = { it.sessionId }) { session ->
                GymSlutCard(
                    onClick = { onOpenSessionDetail(session.sessionId) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = session.workoutName,
                                style = MaterialTheme.typography.titleMedium,
                                color = GymSlutTheme.colors.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = session.formattedDuration,
                                style = numeric.metricSmall,
                                color = GymSlutTheme.colors.onSurfaceVariant
                            )
                        }
                        Text(
                            text = HistoryFormatters.formatEpochMs(
                                session.startedAtEpochMs,
                                locale = locale
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = GymSlutTheme.colors.onSurfaceVariant
                        )
                        HorizontalDivider(
                            thickness = spacing.hairline,
                            color = GymSlutTheme.colors.outlineVariant
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(spacing.sm)
                        ) {
                            MetricCell(
                                label = stringResource(R.string.history_metric_sets),
                                value = session.completedSetsCount.toString()
                            )
                            if (session.hasWeightedVolume) {
                                MetricCell(
                                    label = stringResource(R.string.history_metric_volume),
                                    value = HistoryFormatters.formatKg(session.totalVolumeKg, locale),
                                    accent = true
                                )
                            }
                            session.cardioSummary?.let { cardio ->
                                MetricCell(
                                    label = stringResource(R.string.history_metric_cardio),
                                    value = cardio,
                                    accent = !session.hasWeightedVolume
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExercisePicker) {
        var query by remember { mutableStateOf("") }
        val trimmedQuery = query.trim()
        val filtered = state.catalogExercises.filter { item ->
            val localizedExercise = CatalogLocalization.localizeExerciseName(item.exercise, locale)
            trimmedQuery.isBlank() ||
                item.exercise.name.contains(trimmedQuery, ignoreCase = true) ||
                localizedExercise.contains(trimmedQuery, ignoreCase = true)
        }
        GymSlutDialog(
            onDismissRequest = { showExercisePicker = false },
            title = stringResource(R.string.history_exercise_picker_title),
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    GymSlutTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(stringResource(R.string.history_exercise_picker_placeholder)) },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        items(filtered, key = { it.exercise.id }) { item ->
                            val displayExercise = CatalogLocalization.localizeExerciseName(item.exercise, locale)
                            val displayEquipment = CatalogLocalization.localizeEquipmentSnapshotName(
                                name = item.equipmentName,
                                isCustom = item.equipmentIsCustom,
                                defaultImageKey = item.equipmentDefaultImageKey,
                                locale = locale
                            )
                            GymSlutCard(
                                onClick = {
                                    showExercisePicker = false
                                    onOpenExerciseHistory(item.exercise.id)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(spacing.md)) {
                                    Text(
                                        text = displayExercise,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = GymSlutTheme.colors.onSurface
                                    )
                                    Text(
                                        text = displayEquipment,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GymSlutTheme.colors.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                GymSlutTextButton(onClick = { showExercisePicker = false }) {
                    Text(
                        stringResource(R.string.action_close),
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                }
            }
        )
    }
}

@Composable
internal fun MetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false
) {
    val numeric = GymSlutTheme.numericTypography
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = GymSlutTheme.colors.onSurfaceVariant
        )
        Text(
            text = value,
            style = numeric.metricMedium,
            color = if (accent) {
                GymSlutTheme.colors.primary
            } else {
                GymSlutTheme.colors.onSurface
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorkoutSummaryCard(
    analytics: WorkoutAnalyticsSummary,
    locale: Locale
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                Text(
                    text = stringResource(R.string.history_summary_this_week_header),
                    style = MaterialTheme.typography.labelMedium,
                    color = GymSlutTheme.colors.onSurface
                )
                Text(
                    text = stringResource(
                        R.string.history_summary_streak,
                        analytics.activeWeekStreak
                    ),
                    style = numeric.metricSmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                MetricCell(
                    label = stringResource(R.string.history_summary_workouts_label),
                    value = analytics.currentWeek.sessions.toString(),
                    modifier = Modifier.weight(1f)
                )
                MetricCell(
                    label = stringResource(R.string.history_metric_sets),
                    value = analytics.currentWeek.completedSets.toString(),
                    modifier = Modifier.weight(1f)
                )
                MetricCell(
                    label = stringResource(R.string.history_metric_volume),
                    value = HistoryFormatters.formatKg(analytics.currentWeek.volumeKg, locale),
                    modifier = Modifier.weight(1.4f),
                    accent = true
                )
            }

            HorizontalDivider(
                thickness = spacing.hairline,
                color = GymSlutTheme.colors.outlineVariant
            )

            val delta = analytics.currentWeek.volumeKg - analytics.previousWeek.volumeKg
            Text(
                text = stringResource(
                    R.string.history_summary_delta_30d,
                    if (delta >= 0) "+" else "",
                    HistoryFormatters.formatKg(delta, locale),
                    pluralStringResource(
                        R.plurals.history_workouts_count,
                        analytics.last30DaysSessions,
                        analytics.last30DaysSessions
                    )
                ),
                style = MaterialTheme.typography.bodySmall,
                color = GymSlutTheme.colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MuscleDistributionCard(
    distribution: Map<MuscleGroup?, Int>,
    selectedDays: Long,
    onSelectDays: (Long) -> Unit,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    locale: Locale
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.history_muscle_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = GymSlutTheme.colors.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                GymSlutFilterChip(
                    selected = selectedDays == 7L,
                    onClick = { onSelectDays(7L) },
                    label = stringResource(R.string.history_muscle_7d_short)
                )
                GymSlutFilterChip(
                    selected = selectedDays == 30L,
                    onClick = { onSelectDays(30L) },
                    label = stringResource(R.string.history_muscle_30d_short)
                )
            }

            if (distribution.isEmpty()) {
                Text(
                    text = stringResource(R.string.history_muscle_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
            } else {
                val sorted = distribution.entries.sortedByDescending { it.value }
                val otherLabel = stringResource(R.string.history_muscle_other)
                if (!expanded) {
                    sorted.take(3).forEach { (muscle, count) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = muscle?.localizedLabel(locale) ?: otherLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = GymSlutTheme.colors.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = count.toString(),
                                style = numeric.metricSmall,
                                color = GymSlutTheme.colors.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    val max = distribution.values.maxOrNull()?.coerceAtLeast(1) ?: 1
                    sorted.forEach { (muscle, count) ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = muscle?.localizedLabel(locale) ?: otherLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GymSlutTheme.colors.onSurface,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = count.toString(),
                                    style = numeric.metricSmall,
                                    color = GymSlutTheme.colors.onSurfaceVariant
                                )
                            }
                            LinearProgressIndicator(
                                progress = { count.toFloat() / max },
                                modifier = Modifier.fillMaxWidth(),
                                gapSize = 0.dp,
                                drawStopIndicator = {}
                            )
                        }
                    }
                }
                GymSlutTextButton(
                    onClick = onToggleExpanded,
                    modifier = Modifier
                        .align(Alignment.End)
                        .heightIn(min = spacing.minTouchTarget)
                ) {
                    Text(
                        text = stringResource(
                            if (expanded) {
                                R.string.history_muscle_collapse
                            } else {
                                R.string.history_muscle_expand
                            }
                        )
                    )
                }
            }
        }
    }
}

