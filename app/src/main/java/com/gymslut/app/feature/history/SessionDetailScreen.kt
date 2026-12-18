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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutDestructiveButton
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState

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
    var showDeleteDialog by remember { mutableStateOf(false) }

    val session = state.session
    if (session == null) {
        GymSlutEmptyState(
            title = "Sessão não encontrada.",
            modifier = Modifier.background(MaterialTheme.colorScheme.background)
        )
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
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
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = HistoryFormatters.formatEpochMs(session.startedAtEpochMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    val duration = session.finishedAtEpochMs?.let {
                        HistoryFormatters.formatDuration(session.startedAtEpochMs, it)
                    } ?: "-"
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        MetricCell(label = "DURAÇÃO", value = duration)
                        if (state.hasWeightedVolume) {
                            MetricCell(
                                label = "VOLUME TOTAL",
                                value = HistoryFormatters.formatKg(state.totalVolumeKg),
                                accent = true
                            )
                        } else if (state.cardioSummary == null) {
                            MetricCell(
                                label = "SÉRIES",
                                value = "${state.completedSetsCount}",
                                accent = true
                            )
                        }
                    state.cardioSummary?.let { cardio ->
                            MetricCell(
                                label = "CARDIO",
                                value = cardio,
                                accent = !state.hasWeightedVolume
                            )
                        }
                    }
                    state.comparison?.let { comparison ->
                        Text(
                            "Vs. sessão anterior da ficha: " +
                                "${if (comparison.volumeDeltaKg >= 0) "+" else ""}${HistoryFormatters.formatKg(comparison.volumeDeltaKg)} · " +
                                "${if (comparison.completedSetsDelta >= 0) "+" else ""}${comparison.completedSetsDelta} séries",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (state.prCount > 0) {
                        Text(
                            "${state.prCount} PR${if (state.prCount == 1) "" else "s"} nesta sessão",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        items(state.groups, key = { it.exerciseOrderIndex }) { group ->
            val cardContent: @Composable () -> Unit = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = group.exerciseName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (group.exerciseId in state.prExerciseIds) {
                            Text("PR nesta sessão", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            text = group.equipmentName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    group.sets.forEach { set ->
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
                                text = HistoryFormatters.formatSetSummary(set) +
                                    if (set.completed) "" else " (não concluída)",
                                style = numeric.metricMedium,
                                color = if (set.completed) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                    if (group.exerciseId != null) {
                        Text(
                            text = "Ver evolução deste exercício →",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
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
                Text("Excluir sessão do histórico")
            }
        }
    }

    if (showDeleteDialog) {
        GymSlutConfirmDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = "Excluir sessão",
            message = "Deseja remover esta sessão concluída do histórico?",
            confirmLabel = "Excluir",
            isDestructive = true,
            onConfirm = {
                showDeleteDialog = false
                onDeleteSession()
            }
        )
    }
}
