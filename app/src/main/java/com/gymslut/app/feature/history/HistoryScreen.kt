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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.data.local.localization.CatalogLocalization
import com.gymslut.app.data.local.localization.localizedLabel
import com.gymslut.app.feature.bodyweight.BodyWeightFormatters
import com.gymslut.app.feature.bodyweight.BodyWeightShortcutCard

@Composable
fun HistoryScreen(
    onOpenSessionDetail: (Long) -> Unit,
    onOpenExerciseHistory: (Long) -> Unit,
    onOpenBodyWeight: () -> Unit = {},
    onOpenHealth: () -> Unit = {},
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
        onOpenExerciseHistory = onOpenExerciseHistory,
        onOpenBodyWeight = onOpenBodyWeight,
        onOpenHealth = onOpenHealth
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HistoryScreenContent(
    state: HistoryUiState,
    onOpenSessionDetail: (Long) -> Unit,
    onOpenExerciseHistory: (Long) -> Unit,
    onOpenBodyWeight: () -> Unit = {},
    onOpenHealth: () -> Unit = {}
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val locale = rememberAppLocale()
    var showExercisePicker by remember { mutableStateOf(false) }
    var muscleDays by remember { mutableStateOf(7L) }

    val localizedWeightSummary = state.effectiveToday?.let { today ->
        BodyWeightFormatters.formatCompactSummary(state.bodyWeights, today, locale = locale)
    } ?: state.bodyWeightSummary
    val localizedWaistSummary = state.effectiveToday?.let { today ->
        BodyWeightFormatters.formatCompactWaistSummary(state.waistMeasurements, today, locale = locale)
    } ?: state.waistSummary

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GymSlutTheme.colors.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            BodyWeightShortcutCard(
                subtitle = BodyWeightFormatters.formatBodyMeasurementsSubtitle(
                    weightSummary = localizedWeightSummary,
                    waistSummary = localizedWaistSummary,
                    emptyFallback = stringResource(R.string.bodyweight_shortcut_empty_fallback),
                    locale = locale
                ),
                onClick = onOpenBodyWeight
            )
            GymSlutSecondaryButton(
                onClick = onOpenHealth,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.history_health_shortcut))
            }
            state.analytics?.let { analytics ->
                GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth().padding(spacing.md),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        Text(
                            stringResource(R.string.history_summary_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            stringResource(
                                R.string.history_summary_this_week,
                                pluralStringResource(
                                    R.plurals.history_workouts_count,
                                    analytics.currentWeek.sessions,
                                    analytics.currentWeek.sessions
                                ),
                                pluralStringResource(
                                    R.plurals.history_sets_count,
                                    analytics.currentWeek.completedSets,
                                    analytics.currentWeek.completedSets
                                ),
                                analytics.currentWeek.durationSeconds / 60
                            )
                        )
                        val delta = analytics.currentWeek.volumeKg - analytics.previousWeek.volumeKg
                        Text(
                            stringResource(
                                R.string.history_summary_volume,
                                HistoryFormatters.formatKg(analytics.currentWeek.volumeKg, locale),
                                if (delta >= 0) "+" else "",
                                HistoryFormatters.formatKg(delta, locale)
                            )
                        )
                        Text(
                            stringResource(
                                R.string.history_summary_30d,
                                pluralStringResource(
                                    R.plurals.history_workouts_count,
                                    analytics.last30DaysSessions,
                                    analytics.last30DaysSessions
                                ),
                                analytics.activeWeekStreak
                            )
                        )
                    }
                }
            }
            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().padding(spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
                        GymSlutTextButton(onClick = { muscleDays = 7 }) {
                            Text(stringResource(R.string.history_muscle_7d))
                        }
                        GymSlutTextButton(onClick = { muscleDays = 30 }) {
                            Text(stringResource(R.string.history_muscle_30d))
                        }
                    }
                    Text(
                        stringResource(R.string.history_muscle_title),
                        style = MaterialTheme.typography.titleSmall
                    )
                    val distribution = if (muscleDays == 7L) state.muscleDistribution7d else state.muscleDistribution30d
                    if (distribution.isEmpty()) {
                        Text(
                            stringResource(R.string.history_muscle_empty),
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        val max = distribution.values.maxOrNull()?.coerceAtLeast(1) ?: 1
                        val otherLabel = stringResource(R.string.history_muscle_other)
                        distribution.entries.sortedByDescending { it.value }.forEach { (muscle, count) ->
                            Text("${muscle?.localizedLabel(locale) ?: otherLabel} · $count")
                            LinearProgressIndicator(
                                progress = { count.toFloat() / max },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            if (state.catalogExercises.isNotEmpty()) {
                GymSlutSecondaryButton(
                    onClick = { showExercisePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.history_exercise_picker_button))
                }
            }
        }

        if (state.sessions.isEmpty()) {
            GymSlutEmptyState(
                title = stringResource(R.string.history_empty_title),
                description = stringResource(R.string.history_empty_description)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(spacing.lg, spacing.xs, spacing.lg, spacing.xl),
                verticalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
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
