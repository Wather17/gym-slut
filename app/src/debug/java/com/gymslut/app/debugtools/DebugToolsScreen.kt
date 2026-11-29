package com.gymslut.app.debugtools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge

@Composable
fun DebugToolsScreen(
    onOpenUiShowcase: () -> Unit,
    viewModel: DebugToolsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboardManager = LocalClipboardManager.current

    DebugToolsScreenContent(
        state = state,
        onRefreshDiagnostics = viewModel::refreshDiagnostics,
        onCopyDiagnostics = {
            clipboardManager.setText(AnnotatedString(viewModel.buildClipboardReport()))
            viewModel.reportCopiedToClipboard()
        },
        onOpenUiShowcase = onOpenUiShowcase,
        onClearFeedback = viewModel::clearFeedback
    )
}

@Composable
internal fun DebugToolsScreenContent(
    state: DebugToolsUiState,
    onRefreshDiagnostics: () -> Unit,
    onCopyDiagnostics: () -> Unit,
    onOpenUiShowcase: () -> Unit,
    onClearFeedback: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val snackbarHostState = remember { SnackbarHostState() }
    val diag = state.diagnostics

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onClearFeedback()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Build & Ambiente",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        GymSlutStatusBadge(text = diag.buildType.uppercase())
                    }
                    KeyValueMonoRow("Application ID", diag.applicationId)
                    KeyValueMonoRow("Versão", "${diag.versionName} (${diag.versionCode})")
                    KeyValueMonoRow("Schema Backup", "v${diag.backupSchemaVersion}")
                    KeyValueMonoRow("Tema atual", diag.themeMode.labelPtBr)
                    val timerSummary = if (diag.timerState.isActive) {
                        val suffix = if (diag.timerState.isPaused) "pausado" else "ativo"
                        "${diag.timerState.remainingSeconds}s ($suffix)"
                    } else {
                        "Inativo"
                    }
                    KeyValueMonoRow("Timer descanso", timerSummary)
                }
            }

            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    Text(
                        text = "Inspetor de Banco (Room)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    val counts = diag.tableCounts
                    TableCountPairRow("Aparelhos", counts.equipment, "Exercícios", counts.exercises)
                    TableCountPairRow("Planos", counts.trainingPlans, "Fichas", counts.workoutTemplates)
                    TableCountPairRow("Prescrições", counts.workoutExercises, "Cronograma", counts.weeklySchedule)
                    TableCountPairRow("Sessões", counts.workoutSessions, "Séries", counts.sessionSets)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        GymSlutSecondaryButton(
                            onClick = onRefreshDiagnostics,
                            enabled = !state.isLoading,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (state.isLoading) "Atualizando..." else "Atualizar")
                        }
                        GymSlutPrimaryButton(
                            onClick = onCopyDiagnostics,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Copiar resumo")
                        }
                    }
                }
            }

            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    Text(
                        text = "Design System Lab",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Inspecione a vitrine Industrial Neon (wordmark, paleta, botões, inputs, cards e máscaras do ícone) diretamente no aparelho.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    GymSlutSecondaryButton(
                        onClick = onOpenUiShowcase,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Abrir UI Showcase")
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyValueMonoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = GymSlutTheme.numericTypography.metricSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun TableCountPairRow(
    leftLabel: String,
    leftValue: Int,
    rightLabel: String,
    rightValue: Int
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.md)
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = leftLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = leftValue.toString(),
                style = numeric.metricSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = rightLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = rightValue.toString(),
                style = numeric.metricSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
