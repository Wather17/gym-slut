package com.gymslut.app.debugtools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutDestructiveButton
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.time.WeekdayLabels

private sealed interface PendingDestructiveAction {
    data class ApplyPreset(val preset: DebugMockPreset) : PendingDestructiveAction
    data object ClearHistory : PendingDestructiveAction
    data object ResetPreferences : PendingDestructiveAction
    data object FactoryReset : PendingDestructiveAction
}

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
        onSelectDayOfWeek = viewModel::selectDayOfWeek,
        onShiftDateDays = viewModel::shiftDateDays,
        onClearDateOverride = viewModel::clearDateOverride,
        onSelectTimerOverride = viewModel::setTimerOverride,
        onStartTestTimer5s = viewModel::startTestTimer5s,
        onTriggerAlertNow = viewModel::triggerAlertNow,
        onCancelActiveTimer = viewModel::cancelActiveTimer,
        onApplyPreset = viewModel::applyPreset,
        onClearHistoryOnly = viewModel::clearHistoryOnly,
        onResetPreferences = viewModel::resetPreferences,
        onFactoryReset = viewModel::factoryReset,
        onOpenUiShowcase = onOpenUiShowcase,
        onClearFeedback = viewModel::clearFeedback
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DebugToolsScreenContent(
    state: DebugToolsUiState,
    onRefreshDiagnostics: () -> Unit,
    onCopyDiagnostics: () -> Unit,
    onSelectDayOfWeek: (Int) -> Unit,
    onShiftDateDays: (Long) -> Unit,
    onClearDateOverride: () -> Unit,
    onSelectTimerOverride: (Int?) -> Unit,
    onStartTestTimer5s: () -> Unit,
    onTriggerAlertNow: () -> Unit,
    onCancelActiveTimer: () -> Unit,
    onApplyPreset: (DebugMockPreset) -> Unit,
    onClearHistoryOnly: () -> Unit,
    onResetPreferences: () -> Unit,
    onFactoryReset: () -> Unit,
    onOpenUiShowcase: () -> Unit,
    onClearFeedback: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val snackbarHostState = remember { SnackbarHostState() }
    val diag = state.diagnostics
    var pendingAction by remember { mutableStateOf<PendingDestructiveAction?>(null) }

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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Simulador de Data (Time Travel)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        val isSimulated = state.simulatedDate != null
                        GymSlutStatusBadge(
                            text = if (isSimulated) "SIMULADA" else "REAL",
                            containerColor = if (isSimulated) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            contentColor = if (isSimulated) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            borderColor = if (isSimulated) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                    Text(
                        text = DebugDateFormatter.formatFull(state.effectiveDate),
                        style = GymSlutTheme.numericTypography.metricSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (state.simulatedDate != null) {
                            "Data simulada ativa. Volte à aba Hoje para validar o treino do dia selecionado."
                        } else {
                            "Usando a data real do sistema. Selecione um dia ou avance/volte para testar o cronograma semanal."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        (1..7).forEach { dayOfWeek ->
                            GymSlutFilterChip(
                                selected = state.effectiveDate.dayOfWeek.value == dayOfWeek,
                                onClick = { onSelectDayOfWeek(dayOfWeek) },
                                label = WeekdayLabels.shortName(dayOfWeek)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        GymSlutSecondaryButton(
                            onClick = { onShiftDateDays(-1L) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("-1 dia")
                        }
                        GymSlutSecondaryButton(
                            onClick = { onShiftDateDays(1L) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("+1 dia")
                        }
                    }
                    GymSlutSecondaryButton(
                        onClick = onClearDateOverride,
                        enabled = state.simulatedDate != null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Usar data real")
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Timer de Descanso (Debug)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        val overrideSec = state.timerOverrideSeconds
                        GymSlutStatusBadge(
                            text = if (overrideSec != null) "${overrideSec}S" else "NORMAL",
                            containerColor = if (overrideSec != null) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            contentColor = if (overrideSec != null) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            borderColor = if (overrideSec != null) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                    Text(
                        text = if (state.activeTimerState.isActive) {
                            val status = if (state.activeTimerState.isPaused) "pausado" else "ativo"
                            "Timer $status: ${state.activeTimerState.remainingSeconds}s (${state.activeTimerState.exerciseName})"
                        } else {
                            "Force durações curtas para testar o descanso automático ou acione o Foreground Service e o alerta diretamente."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        DebugTimerOverrideStore.PRESET_OPTIONS.forEach { option ->
                            GymSlutFilterChip(
                                selected = state.timerOverrideSeconds == option,
                                onClick = { onSelectTimerOverride(option) },
                                label = option?.let { "${it}s" } ?: "Normal"
                            )
                        }
                    }
                    GymSlutSecondaryButton(
                        onClick = onStartTestTimer5s,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Iniciar timer de teste (5s)")
                    }
                    GymSlutSecondaryButton(
                        onClick = onTriggerAlertNow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Disparar alerta agora")
                    }
                    GymSlutSecondaryButton(
                        onClick = onCancelActiveTimer,
                        enabled = state.activeTimerState.isActive,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cancelar timer ativo")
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Cenários Mockados",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        GymSlutStatusBadge(text = "SUBSTITUI DADOS")
                    }
                    Text(
                        text = "Popule o banco local da versão Debug com cenários determinísticos (não afeta o app de produção).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    DebugMockPreset.entries.forEach { preset ->
                        GymSlutCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(spacing.md),
                                verticalArrangement = Arrangement.spacedBy(spacing.xs)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = preset.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    GymSlutStatusBadge(
                                        text = preset.badge,
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        borderColor = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                Text(
                                    text = preset.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                GymSlutSecondaryButton(
                                    onClick = { pendingAction = PendingDestructiveAction.ApplyPreset(preset) },
                                    enabled = !state.isBusy,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (state.isBusy) "Aplicando..." else "Aplicar cenário")
                                }
                            }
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
                        text = "Reset de Estado",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    GymSlutSecondaryButton(
                        onClick = { pendingAction = PendingDestructiveAction.ClearHistory },
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Limpar apenas histórico e sessões")
                    }
                    GymSlutSecondaryButton(
                        onClick = { pendingAction = PendingDestructiveAction.ResetPreferences },
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Resetar preferências (DataStore)")
                    }
                    GymSlutDestructiveButton(
                        onClick = { pendingAction = PendingDestructiveAction.FactoryReset },
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Reset completo de fábrica")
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
                            enabled = !state.isLoading && !state.isBusy,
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

    pendingAction?.let { action ->
        val (title, message, confirmLabel) = when (action) {
            is PendingDestructiveAction.ApplyPreset -> Triple(
                "Aplicar \"${action.preset.title}\"?",
                "Todos os planos, catálogo e sessões atuais desta versão Debug serão substituídos pelo cenário selecionado.",
                "Aplicar"
            )
            PendingDestructiveAction.ClearHistory -> Triple(
                "Limpar histórico e sessões?",
                "Todas as sessões (concluídas e em andamento) serão removidas. Planos, fichas e catálogo serão mantidos.",
                "Limpar"
            )
            PendingDestructiveAction.ResetPreferences -> Triple(
                "Resetar preferências?",
                "Tema (Dark AMOLED) e opções de treino/descanso voltarão aos valores padrão de instalação limpa.",
                "Resetar"
            )
            PendingDestructiveAction.FactoryReset -> Triple(
                "Reset completo de fábrica?",
                "Todos os planos, sessões e preferências desta versão Debug serão apagados, mantendo apenas o catálogo inicial.",
                "Resetar tudo"
            )
        }
        GymSlutConfirmDialog(
            onDismissRequest = { pendingAction = null },
            title = title,
            message = message,
            confirmLabel = confirmLabel,
            isDestructive = true,
            onConfirm = {
                pendingAction = null
                when (action) {
                    is PendingDestructiveAction.ApplyPreset -> onApplyPreset(action.preset)
                    PendingDestructiveAction.ClearHistory -> onClearHistoryOnly()
                    PendingDestructiveAction.ResetPreferences -> onResetPreferences()
                    PendingDestructiveAction.FactoryReset -> onFactoryReset()
                }
            }
        )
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
