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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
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
    var showExercisePicker by remember { mutableStateOf(false) }
    var muscleDays by remember { mutableStateOf(7L) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            BodyWeightShortcutCard(
                subtitle = BodyWeightFormatters.formatBodyMeasurementsSubtitle(
                    weightSummary = state.bodyWeightSummary,
                    waistSummary = state.waistSummary,
                    emptyFallback = "Registrar peso, cintura e acompanhar tendência de 7 dias"
                ),
                onClick = onOpenBodyWeight
            )
            GymSlutSecondaryButton(
                onClick = onOpenHealth,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Saúde (Sono, Passos e Água)")
            }
            state.analytics?.let { analytics ->
                GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth().padding(spacing.md),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        Text("Resumo de treinos", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Esta semana: ${analytics.currentWeek.sessions} treinos · " +
                                "${analytics.currentWeek.completedSets} séries · " +
                                "${analytics.currentWeek.durationSeconds / 60} min"
                        )
                        val delta = analytics.currentWeek.volumeKg - analytics.previousWeek.volumeKg
                        Text(
                            "Volume: ${HistoryFormatters.formatKg(analytics.currentWeek.volumeKg)} " +
                                "(${if (delta >= 0) "+" else ""}${HistoryFormatters.formatKg(delta)} vs. semana anterior)"
                        )
                        Text(
                            "Últimos 30 dias: ${analytics.last30DaysSessions} treinos · " +
                                "sequência: ${analytics.activeWeekStreak} sem."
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
                        GymSlutTextButton(onClick = { muscleDays = 7 }) { Text("7 dias") }
                        GymSlutTextButton(onClick = { muscleDays = 30 }) { Text("30 dias") }
                    }
                    Text("Séries por grupo muscular", style = MaterialTheme.typography.titleSmall)
                    val distribution = if (muscleDays == 7L) state.muscleDistribution7d else state.muscleDistribution30d
                    if (distribution.isEmpty()) {
                        Text("Sem séries concluídas neste período.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        val max = distribution.values.maxOrNull()?.coerceAtLeast(1) ?: 1
                        distribution.entries.sortedByDescending { it.value }.forEach { (muscle, count) ->
                            Text("${muscle?.labelPtBr ?: "Outros"} · $count")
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
                    Text("Consultar cargas por exercício")
                }
            }
        }

        if (state.sessions.isEmpty()) {
            GymSlutEmptyState(
                title = "Nenhum treino concluído",
                description = "Finalize um treino na aba Hoje para acompanhar seu histórico e volume aqui."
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
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = session.formattedDuration,
                                    style = numeric.metricSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = session.formattedDate,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(
                                thickness = spacing.hairline,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(spacing.sm)
                            ) {
                                MetricCell(
                                    label = "SÉRIES",
                                    value = session.completedSetsCount.toString()
                                )
                                if (session.hasWeightedVolume) {
                                    MetricCell(
                                        label = "VOLUME",
                                        value = HistoryFormatters.formatKg(session.totalVolumeKg),
                                        accent = true
                                    )
                                }
                                session.cardioSummary?.let { cardio ->
                                    MetricCell(
                                        label = "CARDIO",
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
        val filtered = state.catalogExercises.filter {
            query.isBlank() || it.exercise.name.contains(query.trim(), ignoreCase = true)
        }
        GymSlutDialog(
            onDismissRequest = { showExercisePicker = false },
            title = "Histórico por exercício",
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    GymSlutTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Buscar exercício...") },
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
                            GymSlutCard(
                                onClick = {
                                    showExercisePicker = false
                                    onOpenExerciseHistory(item.exercise.id)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(spacing.md)) {
                                    Text(
                                        text = item.exercise.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = item.equipmentName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    Text("Fechar", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = numeric.metricMedium,
            color = if (accent) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        )
    }
}
