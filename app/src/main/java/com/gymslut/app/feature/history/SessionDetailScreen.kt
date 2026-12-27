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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutDestructiveButton
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.data.local.localization.CatalogLocalization

@Composable
fun SessionDetailScreen(
    onOpenExerciseHistory: (Long) -> Unit,
    onDeleted: () -> Unit,
    viewModel: SessionDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    SessionDetailScreenContent(
        state = state,
        onOpenExerciseHistory = onOpenExerciseHistory,
        onDeleteSession = { viewModel.deleteSession(onDeleted) }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SessionDetailScreenContent(
    state: SessionDetailUiState,
    onOpenExerciseHistory: (Long) -> Unit,
    onDeleteSession: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val locale = rememberAppLocale()
    var showDeleteDialog by remember { mutableStateOf(false) }

    val session = state.session
    if (session == null) {
        GymSlutEmptyState(
            title = stringResource(R.string.history_session_not_found),
            modifier = Modifier.background(GymSlutTheme.colors.background)
        )
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(GymSlutTheme.colors.background),
        contentPadding = PaddingValues(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.md)
    ) {
        item {
            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    Text(
                        text = session.workoutNameSnapshot,
                        style = MaterialTheme.typography.headlineSmall,
                        color = GymSlutTheme.colors.onSurface
                    )
                    Text(
                        text = HistoryFormatters.formatEpochMs(session.startedAtEpochMs, locale = locale),
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = GymSlutTheme.colors.outlineVariant
                    )
                    val duration = session.finishedAtEpochMs?.let {
                        HistoryFormatters.formatDuration(session.startedAtEpochMs, it)
                    } ?: "-"
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        MetricCell(
                            label = stringResource(R.string.history_metric_duration),
                            value = duration
                        )
                        if (state.hasWeightedVolume) {
                            MetricCell(
                                label = stringResource(R.string.history_metric_total_volume),
                                value = HistoryFormatters.formatKg(state.totalVolumeKg, locale),
                                accent = true
                            )
                        } else if (state.cardioSummary == null) {
                            MetricCell(
                                label = stringResource(R.string.history_metric_sets),
                                value = "${state.completedSetsCount}",
                                accent = true
                            )
                        }
                        state.cardioSummary?.let { cardio ->
                            MetricCell(
                                label = stringResource(R.string.history_metric_cardio),
                                value = cardio,
                                accent = !state.hasWeightedVolume
                            )
                        }
                    }
                    state.comparison?.let { comparison ->
                        Text(
                            stringResource(
                                R.string.history_session_comparison,
                                if (comparison.volumeDeltaKg >= 0) "+" else "",
                                HistoryFormatters.formatKg(comparison.volumeDeltaKg, locale),
                                if (comparison.completedSetsDelta >= 0) "+" else "",
                                comparison.completedSetsDelta
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = GymSlutTheme.colors.primary
                        )
                    }
                    if (state.prCount > 0) {
                        Text(
                            pluralStringResource(
                                R.plurals.history_session_pr_count,
                                state.prCount,
                                state.prCount
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = GymSlutTheme.colors.primary
                        )
                    }
                }
            }
        }

        items(state.groups, key = { it.exerciseOrderIndex }) { group ->
            val localizedExerciseName = CatalogLocalization.localizeExerciseSnapshotName(
                name = group.exerciseName,
                locale = locale
            )
            val localizedEquipmentName = CatalogLocalization.localizeEquipmentSnapshotName(
                name = group.equipmentName,
                locale = locale
            )
            val cardContent: @Composable () -> Unit = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(GymSlutTheme.spacing.xxs)) {
                        Text(
                            text = localizedExerciseName,
                            style = MaterialTheme.typography.titleMedium,
                            color = GymSlutTheme.colors.onSurface
                        )
                        if (group.exerciseId in state.prExerciseIds) {
                            Text(
                                stringResource(R.string.history_session_pr_badge),
                                style = MaterialTheme.typography.labelMedium,
                                color = GymSlutTheme.colors.primary
                            )
                        }
                        Text(
                            text = localizedEquipmentName,
                            style = MaterialTheme.typography.bodySmall,
                            color = GymSlutTheme.colors.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = GymSlutTheme.colors.outlineVariant
                    )
                    group.sets.forEach { set ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (set.setType == com.gymslut.app.data.local.entity.SessionSetType.WARMUP) {
                                    stringResource(R.string.active_workout_set_warmup_short)
                                } else {
                                    stringResource(R.string.active_workout_set_short_prefix, set.setNumber)
                                },
                                style = numeric.metricSmall,
                                color = GymSlutTheme.colors.onSurfaceVariant
                            )
                            val rirSuffix = set.rir?.let { rir ->
                                val label = if (rir >= 4) "4+" else rir.toString()
                                " • " + stringResource(R.string.active_workout_rir_value, label)
                            }.orEmpty()
                            val incompleteSuffix = if (set.completed) {
                                ""
                            } else {
                                stringResource(R.string.history_session_set_incomplete)
                            }
                            Text(
                                text = HistoryFormatters.formatSetSummary(set, locale) + rirSuffix + incompleteSuffix,
                                style = numeric.metricMedium,
                                color = if (set.completed) {
                                    GymSlutTheme.colors.onSurface
                                } else {
                                    GymSlutTheme.colors.onSurfaceVariant
                                }
                            )
                        }
                    }
                    if (group.exerciseId != null) {
                        Text(
                            text = stringResource(R.string.history_session_open_exercise_history),
                            style = MaterialTheme.typography.labelMedium,
                            color = GymSlutTheme.colors.primary
                        )
                    }
                }
            }

            if (group.exerciseId != null) {
                GymSlutCard(
                    onClick = { onOpenExerciseHistory(group.exerciseId) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    cardContent()
                }
            } else {
                GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                    cardContent()
                }
            }
        }

        item {
            GymSlutDestructiveButton(
                onClick = { showDeleteDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.history_session_delete_button))
            }
        }
    }

    if (showDeleteDialog) {
        GymSlutConfirmDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = stringResource(R.string.history_session_delete_dialog_title),
            message = stringResource(R.string.history_session_delete_dialog_message),
            confirmLabel = stringResource(R.string.action_delete),
            isDestructive = true,
            onConfirm = {
                showDeleteDialog = false
                onDeleteSession()
            }
        )
    }
}
