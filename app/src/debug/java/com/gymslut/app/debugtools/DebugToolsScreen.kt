package com.gymslut.app.debugtools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.core.designsystem.GymSlutTheme
import kotlinx.coroutines.launch
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutDestructiveButton
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.time.WeekdayLabels
import com.gymslut.app.feature.bodyweight.BodyWeightFormatters

private sealed interface PendingDestructiveAction {
    data class ApplyPreset(val preset: DebugMockPreset) : PendingDestructiveAction
    data object ClearHistory : PendingDestructiveAction
    data object ResetPreferences : PendingDestructiveAction
    data object ClearLocalMedia : PendingDestructiveAction
    data object ResetAcademy : PendingDestructiveAction
    data object ClearHealthData : PendingDestructiveAction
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
        onClearProgressionCooldowns = viewModel::clearProgressionCooldowns,
        onCheckRemindersNow = viewModel::checkRemindersNow,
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
        onSimulateNotificationCompleteSet = viewModel::simulateNotificationCompleteSet,
        onSimulateNotificationNextExercise = viewModel::simulateNotificationNextExercise,
        onSimulateNotificationDelete = viewModel::simulateNotificationDelete,
        onTestNotificationRestore = viewModel::testNotificationRestore,
        onNotificationQuickReplyChange = viewModel::updateNotificationQuickReplyInput,
        onSimulateNotificationQuickReply = viewModel::simulateNotificationQuickReply,
        onInsertQuickWeight = viewModel::insertQuickWeight,
        onLoadEightDayWeightScenario = viewModel::loadEightDayWeightScenario,
        onClearSimulatedWeights = viewModel::clearSimulatedWeights,
        onInsertQuickWaist = viewModel::insertQuickWaist,
        onLoadEightDayWaistScenario = viewModel::loadEightDayWaistScenario,
        onClearSimulatedWaistMeasurements = viewModel::clearSimulatedWaistMeasurements,
        onApplyPreset = viewModel::applyPreset,
        onClearHistoryOnly = viewModel::clearHistoryOnly,
        onSeedTelemetrySixMonths = viewModel::seedTelemetrySixMonths,
        onClearTelemetryOnly = viewModel::clearTelemetryOnly,
        onResetPreferences = viewModel::resetPreferences,
        onFactoryReset = viewModel::factoryReset,
        onRestoreDefaultFoods = viewModel::restoreDefaultFoods,
        onAddTestFoodVariants = viewModel::addTestFoodVariants,
        onLoadDemoMealPlan = viewModel::loadDemoMealPlan,
        onPopulateSampleFoodPrices = viewModel::populateSampleFoodPrices,
        onPopulateAcademyDataset = viewModel::populateAcademyDataset,
        onResetAcademyOnly = viewModel::resetAcademyOnly,
        onLoadHealthScenario = viewModel::loadTwentyEightDayHealthScenario,
        onClearHealthDataOnly = viewModel::clearHealthDataOnly,
        onSetHealthSimulationMode = viewModel::setHealthSimulationMode,
        onCopyValidMealPlanJson = {
            clipboardManager.setText(AnnotatedString(viewModel.buildSampleValidMealPlanJson()))
            viewModel.reportSampleMealPlanJsonCopied(valid = true)
        },
        onCopyInvalidMealPlanJson = {
            clipboardManager.setText(AnnotatedString(viewModel.buildSampleInvalidMealPlanJson()))
            viewModel.reportSampleMealPlanJsonCopied(valid = false)
        },
        onGenerateMockCatalogPhotos = viewModel::generateMockCatalogPhotos,
        onApplyTestYouTubeLinks = viewModel::applyTestYouTubeLinks,
        onClearLocalMediaOnly = viewModel::clearLocalMediaOnly,
        onSetCloudBackupMode = viewModel::setCloudBackupMode,
        onApplyMockCloudCredentials = viewModel::applyMockCloudCredentials,
        onRunCloudBackupDirect = viewModel::runCloudBackupDirect,
        onEnqueueCloudBackupWorker = viewModel::enqueueCloudBackupWorker,
        onClearFakeCloudBucket = viewModel::clearFakeCloudBucket,
        onOpenUiShowcase = onOpenUiShowcase,
        onClearFeedback = viewModel::clearFeedback
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DebugToolsScreenContent(
    state: DebugToolsUiState,
    onRefreshDiagnostics: () -> Unit,
    onClearProgressionCooldowns: () -> Unit = {},
    onCheckRemindersNow: () -> Unit = {},
    onCopyDiagnostics: () -> Unit,
    onSelectDayOfWeek: (Int) -> Unit,
    onShiftDateDays: (Long) -> Unit,
    onClearDateOverride: () -> Unit,
    onSelectTimerOverride: (Int?) -> Unit,
    onStartTestTimer5s: () -> Unit,
    onTriggerAlertNow: () -> Unit,
    onCancelActiveTimer: () -> Unit,
    onSimulateNotificationCompleteSet: () -> Unit = {},
    onSimulateNotificationNextExercise: () -> Unit = {},
    onSimulateNotificationDelete: () -> Unit = {},
    onTestNotificationRestore: () -> Unit = {},
    onNotificationQuickReplyChange: (String) -> Unit = {},
    onSimulateNotificationQuickReply: () -> Unit = {},
    onInsertQuickWeight: (String) -> Unit,
    onLoadEightDayWeightScenario: () -> Unit,
    onClearSimulatedWeights: () -> Unit,
    onInsertQuickWaist: (String) -> Unit = {},
    onLoadEightDayWaistScenario: () -> Unit = {},
    onClearSimulatedWaistMeasurements: () -> Unit = {},
    onApplyPreset: (DebugMockPreset) -> Unit,
    onClearHistoryOnly: () -> Unit,
    onSeedTelemetrySixMonths: () -> Unit = {},
    onClearTelemetryOnly: () -> Unit = {},
    onResetPreferences: () -> Unit,
    onFactoryReset: () -> Unit,
    onRestoreDefaultFoods: () -> Unit = {},
    onAddTestFoodVariants: () -> Unit = {},
    onLoadDemoMealPlan: () -> Unit = {},
    onPopulateSampleFoodPrices: () -> Unit = {},
    onPopulateAcademyDataset: () -> Unit = {},
    onResetAcademyOnly: () -> Unit = {},
    onLoadHealthScenario: () -> Unit = {},
    onClearHealthDataOnly: () -> Unit = {},
    onSetHealthSimulationMode: (DebugHealthSimulationMode) -> Unit = {},
    onCopyValidMealPlanJson: () -> Unit = {},
    onCopyInvalidMealPlanJson: () -> Unit = {},
    onGenerateMockCatalogPhotos: () -> Unit = {},
    onApplyTestYouTubeLinks: () -> Unit = {},
    onClearLocalMediaOnly: () -> Unit = {},
    onSetCloudBackupMode: (DebugCloudBackupMode) -> Unit = {},
    onApplyMockCloudCredentials: () -> Unit = {},
    onRunCloudBackupDirect: () -> Unit = {},
    onEnqueueCloudBackupWorker: () -> Unit = {},
    onClearFakeCloudBucket: () -> Unit = {},
    onOpenUiShowcase: () -> Unit,
    onClearFeedback: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val diag = state.diagnostics
    var pendingAction by remember { mutableStateOf<PendingDestructiveAction?>(null) }
    var quickWeightInput by remember { mutableStateOf("80,0") }
    var quickWaistInput by remember { mutableStateOf("93,0") }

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
                    modifier = Modifier.fillMaxWidth().padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    Text("Diagnóstico de progressão", style = MaterialTheme.typography.titleMedium)
                    KeyValueMonoRow("Plano ativo", diag.progression.activePlanName ?: "-")
                    KeyValueMonoRow("Cooldowns ativos", diag.progression.activeCooldownCount.toString())
                    if (diag.progression.exercises.isEmpty()) {
                        Text(diag.progression.emptyMessage, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        diag.progression.exercises.forEach { exercise ->
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text("${exercise.workoutName} · ${exercise.exerciseName}", style = MaterialTheme.typography.titleSmall)
                            KeyValueMonoRow("Tracking / guidance", "${exercise.trackingType} / ${exercise.guidance}")
                            KeyValueMonoRow("Gate", exercise.consolidationReason ?: exercise.gateSummary)
                            KeyValueMonoRow(
                                "Consolidação",
                                "${exercise.consolidatedSessions ?: "-"}/${exercise.requiredSessions ?: "-"}"
                            )
                            KeyValueMonoRow(
                                "Carga / salto",
                                "${exercise.baseLoadKg ?: "-"} → ${exercise.suggestedLoadKg ?: "-"} kg · " +
                                    (exercise.jumpPercent?.let { "${"%.1f".format(it)}%" } ?: "-")
                            )
                            KeyValueMonoRow("Cooldown", if (exercise.inCooldown) "Sim" else "Não")
                        }
                    }
                    GymSlutSecondaryButton(
                        onClick = onClearProgressionCooldowns,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Limpar cooldowns de progressão") }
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
                    val notificationState = state.workoutNotificationState
                    val focusedSet = notificationState as? com.gymslut.app.core.notification.WorkoutNotificationRenderState.PendingSet
                    val pendingExerciseCount = focusedSet?.pendingExerciseOrderIndexes?.size ?: 0
                    Text(
                        text = when (notificationState) {
                            com.gymslut.app.core.notification.WorkoutNotificationRenderState.Inactive ->
                                "Notificação de treino: inativa. Use o preset IN_PROGRESS_SESSION para testar."
                            is com.gymslut.app.core.notification.WorkoutNotificationRenderState.PendingSet ->
                                "Notificação ${notificationState.mode}: ${notificationState.set.exerciseNameSnapshot} • série ${notificationState.set.setNumber}/${notificationState.exerciseSetCount} • ${notificationState.completedSetsCount}/${notificationState.totalSetsCount} concluídas."
                            is com.gymslut.app.core.notification.WorkoutNotificationRenderState.RestTimer ->
                                "Notificação ${notificationState.mode}: descanso ${notificationState.timer.remainingSeconds}s${notificationState.nextSetSummary?.let { " • Próxima: $it" }.orEmpty()}"
                            is com.gymslut.app.core.notification.WorkoutNotificationRenderState.AllSetsCompleted ->
                                "Notificação ${notificationState.mode}: ${notificationState.workoutName} concluído."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Serviço=${state.diagnostics.workoutNotification.isServiceRunning}, " +
                            "tentativas=${state.diagnostics.workoutNotification.startAttempts}, " +
                            "falhas=${state.diagnostics.workoutNotification.startFailures}, " +
                            "republicações=${state.diagnostics.workoutNotification.repostCount}" +
                            state.diagnostics.workoutNotification.lastFailureReason?.let { " • $it" }.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    GymSlutSecondaryButton(
                        onClick = onSimulateNotificationDelete,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Simular descarte (deleteIntent)")
                    }
                    GymSlutSecondaryButton(
                        onClick = onTestNotificationRestore,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Testar restauração pós-boot")
                    }
                    GymSlutSecondaryButton(
                        onClick = onSimulateNotificationCompleteSet,
                        enabled = focusedSet != null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Concluir série (notificação)")
                    }
                    GymSlutSecondaryButton(
                        onClick = onSimulateNotificationNextExercise,
                        enabled = pendingExerciseCount > 1,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Próx. exercício (notificação)")
                    }
                    GymSlutTextField(
                        value = state.notificationQuickReplyInput,
                        onValueChange = onNotificationQuickReplyChange,
                        label = { Text("Simular Resposta Rápida") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    GymSlutSecondaryButton(
                        onClick = onSimulateNotificationQuickReply,
                        enabled = focusedSet != null && state.notificationQuickReplyInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Aplicar e concluir série")
                    }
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

            SimulatedMeasurementCard(
                title = "Simulador de Peso",
                trackedCount = state.simulatedWeightState.trackedIds.size,
                activeBadgeText = "${state.simulatedWeightState.trackedIds.size} SIMULADAS",
                emptyBadgeText = "VAZIO",
                description = "Insere pesagens reais pelo repositório sem contaminar registros manuais. O cenário de 8 dias ancora o Dia 7 na data efetiva atual (${BodyWeightFormatters.formatDate(state.effectiveDate)}) e o Dia 8 em +1 dia.",
                anchorDay7Date = state.simulatedWeightState.anchorDay7Date,
                quickInput = quickWeightInput,
                onQuickInputChange = { quickWeightInput = it },
                inputLabel = "Peso (kg)",
                insertButtonLabel = "Lançar hoje",
                loadButtonLabel = "Carregar cenário de 8 dias",
                clearButtonLabel = "Limpar cenário simulado",
                isBusy = state.isBusy,
                onInsertQuick = { onInsertQuickWeight(quickWeightInput) },
                onLoadScenario = onLoadEightDayWeightScenario,
                onClearSimulated = onClearSimulatedWeights
            )

            SimulatedMeasurementCard(
                title = "Simulador de Cintura",
                trackedCount = state.simulatedWaistState.trackedIds.size,
                activeBadgeText = "${state.simulatedWaistState.trackedIds.size} CINTURAS",
                emptyBadgeText = "SEM CINTURAS",
                description = "Insere medidas de cintura em cm pelo repositório sem contaminar registros manuais. O cenário de 8 dias reproduz 93,50 cm no Dia 7 (${BodyWeightFormatters.formatDate(state.effectiveDate)}) e 93,30 cm no Dia 8.",
                anchorDay7Date = state.simulatedWaistState.anchorDay7Date,
                quickInput = quickWaistInput,
                onQuickInputChange = { quickWaistInput = it },
                inputLabel = "Cintura (cm)",
                insertButtonLabel = "Lançar cintura hoje",
                loadButtonLabel = "Carregar cenário de cintura (8 dias)",
                clearButtonLabel = "Limpar cintura simulada",
                isBusy = state.isBusy,
                onInsertQuick = { onInsertQuickWaist(quickWaistInput) },
                onLoadScenario = onLoadEightDayWaistScenario,
                onClearSimulated = onClearSimulatedWaistMeasurements
            )

            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    Text(
                        text = "Importação de Plano JSON (Debug)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Copie exemplos prontos para testar a importação aditiva na aba Planos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    GymSlutSecondaryButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Plano ABC JSON", DEBUG_VALID_ABC_PLAN_JSON))
                            coroutineScope.launch { snackbarHostState.showSnackbar("JSON válido (ABC) copiado.") }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Copiar plano JSON válido (ABC)")
                    }
                    GymSlutSecondaryButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Plano Markdown Conflito", DEBUG_MARKDOWN_CONFLICT_PLAN_JSON))
                            coroutineScope.launch { snackbarHostState.showSnackbar("JSON c/ conflito + Markdown copiado.") }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Copiar JSON c/ conflito + Markdown")
                    }
                    GymSlutSecondaryButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Plano Misto v2 JSON", DEBUG_MIXED_V2_PLAN_JSON))
                            coroutineScope.launch { snackbarHostState.showSnackbar("JSON misto v2 (4 modos) copiado.") }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Copiar JSON misto v2 (4 modos)")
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
                    GymSlutSecondaryButton(
                        onClick = onRestoreDefaultFoods,
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Restaurar alimentos base (150 itens)")
                    }
                    GymSlutSecondaryButton(
                        onClick = onAddTestFoodVariants,
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Adicionar variantes de teste")
                    }
                    GymSlutSecondaryButton(
                        onClick = onLoadDemoMealPlan,
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Carregar plano alimentar demo")
                    }
                    GymSlutSecondaryButton(
                        onClick = onPopulateSampleFoodPrices,
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Preencher preços de exemplo")
                    }
                    GymSlutSecondaryButton(
                        onClick = onCopyValidMealPlanJson,
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Copiar JSON válido de plano alimentar")
                    }
                    GymSlutSecondaryButton(
                        onClick = onCopyInvalidMealPlanJson,
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Copiar JSON inválido de plano alimentar")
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
                            text = "Gym Academy (Debug)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        GymSlutStatusBadge(
                            text = "${diag.academy.dueNowCards} DEVIDOS",
                            containerColor = if (diag.academy.dueNowCards > 0) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            contentColor = if (diag.academy.dueNowCards > 0) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            borderColor = if (diag.academy.dueNowCards > 0) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                    Text(
                        text = "Popule cartões em todos os estados FSRS (novos, vencidos, aprendidos, aprendizagem e reaprendizado após erro) ou resete apenas a Academy.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TableCountPairRow("Ativos", diag.academy.activeCards, "Arquivados", diag.academy.archivedCards)
                    TableCountPairRow("Devidos agora", diag.academy.dueNowCards, "Novos", diag.academy.newCards)
                    TableCountPairRow("Aprendidos", diag.academy.learnedCards, "Revisões", diag.academy.totalReviews)
                    GymSlutPrimaryButton(
                        onClick = onPopulateAcademyDataset,
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Popular dataset da Gym Academy")
                    }
                    Text(
                        text = "Atalho Time Travel (${DebugDateFormatter.formatShort(state.effectiveDate)})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        GymSlutSecondaryButton(
                            onClick = { onShiftDateDays(1L) },
                            enabled = !state.isBusy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("+1 dia")
                        }
                        GymSlutSecondaryButton(
                            onClick = { onShiftDateDays(7L) },
                            enabled = !state.isBusy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("+7 dias")
                        }
                        GymSlutSecondaryButton(
                            onClick = onClearDateOverride,
                            enabled = !state.isBusy && state.simulatedDate != null,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Hoje real")
                        }
                    }
                    GymSlutDestructiveButton(
                        onClick = { pendingAction = PendingDestructiveAction.ResetAcademy },
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Resetar apenas Gym Academy")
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
                            text = "Saúde (Sono, Passos & Hidratação)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        GymSlutStatusBadge(
                            text = "${diag.health.totalDays} DIAS",
                            containerColor = if (diag.health.totalDays > 0) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = if (diag.health.totalDays > 0) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            borderColor = if (diag.health.totalDays > 0) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        )
                    }
                    Text(
                        text = "Popula 28 dias determinísticos em daily_health_metrics (sono com/sem estágios, >= 5 noites curtas, queda de NEAT > 20%, dias de baixa hidratação e 1 dia parcial sem água) ancorados na data efetiva atual.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    KeyValueMonoRow("Disponibilidade HC", diag.health.availability.name)
                    KeyValueMonoRow(
                        "Última noite de sono",
                        diag.health.latestSleepMinutes?.let { mins ->
                            "${mins / 60}h ${(mins % 60).toString().padStart(2, '0')}min"
                        } ?: "-"
                    )
                    KeyValueMonoRow(
                        "Passos hoje",
                        diag.health.todaySteps?.toString() ?: "-"
                    )
                    KeyValueMonoRow(
                        "Água hoje (mL)",
                        diag.health.todayHydrationMl?.toString() ?: "-"
                    )
                    KeyValueMonoRow(
                        "Registros hidratação",
                        diag.health.hydrationEntriesCount.toString()
                    )
                    KeyValueMonoRow(
                        "Dias sem água",
                        diag.health.daysSinceLastHydration?.toString() ?: "-"
                    )
                    KeyValueMonoRow("Última sync", diag.health.lastSyncFormatted)
                    KeyValueMonoRow(
                        "Backfill inicial",
                        if (diag.health.initialBackfillCompleted) "Concluído" else "Pendente"
                    )
                    KeyValueMonoRow("Último resultado", diag.health.lastSyncOutcome)
                    KeyValueMonoRow("Resumo técnico", diag.health.lastSyncSummary)
                    KeyValueMonoRow(
                        "Gasto est. (kcal)",
                        diag.health.latestEstimatedTotalKcal?.toInt()?.toString() ?: "-"
                    )
                    KeyValueMonoRow(
                        "Última FC mín.",
                        diag.health.latestMinHeartRateBpm?.let { "$it bpm" } ?: "-"
                    )
                    Text(
                        text = "Simular estado de Saúde (Debug)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        DebugHealthSimulationMode.entries.forEach { mode ->
                            GymSlutFilterChip(
                                selected = state.healthSimulationMode == mode,
                                onClick = { onSetHealthSimulationMode(mode) },
                                label = mode.chipLabel
                            )
                        }
                    }
                    GymSlutPrimaryButton(
                        onClick = onLoadHealthScenario,
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Popular cenário Saúde — 28 dias")
                    }
                    GymSlutDestructiveButton(
                        onClick = { pendingAction = PendingDestructiveAction.ClearHealthData },
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Limpar dados de Saúde")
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
                        text = "Mídia & Guia de Execução (Debug)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Gere fotos sintéticas offline (própria, herança, alternância e caminho quebrado) e links do YouTube para validar o catálogo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    GymSlutPrimaryButton(
                        onClick = onGenerateMockCatalogPhotos,
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Gerar fotos mockadas no catálogo")
                    }
                    GymSlutSecondaryButton(
                        onClick = onApplyTestYouTubeLinks,
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Aplicar links YouTube de teste")
                    }
                    GymSlutDestructiveButton(
                        onClick = { pendingAction = PendingDestructiveAction.ClearLocalMedia },
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Limpar apenas fotos locais")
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
                            text = "Backup na Nuvem — R2 (Debug)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        GymSlutStatusBadge(text = state.cloudBackupMode.badgeLabel)
                    }
                    Text(
                        text = "Simule o bucket Cloudflare R2 100% offline (sucesso, erro de rede e erro 403) e dispare sync manual ou via WorkManager.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        DebugCloudBackupMode.entries.forEach { mode ->
                            GymSlutFilterChip(
                                selected = state.cloudBackupMode == mode,
                                onClick = { onSetCloudBackupMode(mode) },
                                label = mode.chipLabel
                            )
                        }
                    }
                    GymSlutPrimaryButton(
                        onClick = onApplyMockCloudCredentials,
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Aplicar credenciais mock")
                    }
                    GymSlutSecondaryButton(
                        onClick = onRunCloudBackupDirect,
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Executar backup agora (direto)")
                    }
                    GymSlutSecondaryButton(
                        onClick = onEnqueueCloudBackupWorker,
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Enfileirar Worker agora (WorkManager)")
                    }
                    GymSlutTextButton(
                        onClick = onClearFakeCloudBucket,
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Limpar bucket simulado")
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
                    KeyValueMonoRow("R2 configurado", if (diag.cloud.configured) "Sim" else "Não")
                    KeyValueMonoRow("Bucket R2", diag.cloud.bucketAndPrefix)
                    KeyValueMonoRow("Modo R2 Debug", diag.cloud.modeLabel)
                    KeyValueMonoRow("Último sync R2", "${diag.cloud.lastStatus} (${diag.cloud.lastSuccessFormatted})")
                    diag.cloud.fakeSnapshotCount?.let { count ->
                        KeyValueMonoRow("Snapshots simulados", count.toString())
                    }
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    KeyValueMonoRow(
                        "Gamificação",
                        "N${diag.gamification.level} • ${diag.gamification.rankTierLabel}" +
                            if (diag.gamification.enabled) "" else " (off)"
                    )
                    KeyValueMonoRow(
                        "XP",
                        "${diag.gamification.totalXp} total (${diag.gamification.todayXp}/${diag.gamification.todayCapXp} hoje)"
                    )
                    KeyValueMonoRow(
                        "Streak / Sem. firmes",
                        "${diag.gamification.currentStreakDays}/${diag.gamification.bestStreakDays}d • ${diag.gamification.currentFirmWorkoutWeeks}/${diag.gamification.totalFirmWorkoutWeeks}"
                    )
                    KeyValueMonoRow(
                        "Conquistas",
                        "${diag.gamification.unlockedAchievements}/${diag.gamification.totalAchievements}"
                    )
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
                    TableCountPairRow("Pesagens", counts.bodyWeights, "Simuladas", state.simulatedWeightState.trackedIds.size)
                    TableCountPairRow("Cintura", counts.waistMeasurements, "Simul. cintura", state.simulatedWaistState.trackedIds.size)
                    KeyValueMonoRow("Alimentos (food_items)", counts.foodItems.toString())
                    TableCountPairRow("Planos dieta", counts.mealPlans, "Combinações", counts.mealOptions)
                    KeyValueMonoRow("Perfil metabólico", counts.metabolicProfile.toString())
                    KeyValueMonoRow("Escalas de refeições", counts.mealDaySchedules.toString())
                    KeyValueMonoRow("Lembretes", counts.reminders.toString())
                    TableCountPairRow("Academy cards", counts.academyCards, "Academy logs", counts.academyReviewLogs)
                    KeyValueMonoRow("Saúde diária (daily_health_metrics)", counts.dailyHealthMetrics.toString())
                    GymSlutSecondaryButton(
                        onClick = onCheckRemindersNow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Verificar lembretes agora")
                    }
                    KeyValueMonoRow("Preços (food_prices)", counts.foodPrices.toString())
                    TableCountPairRow("Pref. compras", counts.shoppingPreferences, "Manuais compras", counts.shoppingManualItems)
                    TableCountPairRow("Fotos aparelhos", diag.media.equipmentWithCustomPhoto, "Fotos exercícios", diag.media.exercisesWithCustomPhoto)
                    TableCountPairRow("Links YouTube", diag.media.exercisesWithYouTubeUrl, "Órfãos disco", diag.media.orphanFileCount)
                    KeyValueMonoRow("Disco mídia (${diag.media.diskFileCount} arq.)", diag.media.formattedDiskSize)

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
                        text = "Telemetria de uso (simulador)",
                        style = MaterialTheme.typography.titleMedium,
                        color = GymSlutTheme.colors.onSurface
                    )
                    Text(
                        text = "Popula 6 meses de eventos realistas (frequentes, ocasionais, em queda e zero-uso) sem alterar planos, sessões ou dietas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                    GymSlutSecondaryButton(
                        onClick = onSeedTelemetrySixMonths,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Semear 6 meses de telemetria")
                    }
                    GymSlutSecondaryButton(
                        onClick = onClearTelemetryOnly,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Limpar apenas telemetria")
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
            PendingDestructiveAction.ClearLocalMedia -> Triple(
                "Limpar apenas fotos locais?",
                "Todas as imagens em catalog_media/ serão apagadas e customImagePath será zerado. Planos e histórico serão mantidos.",
                "Limpar fotos"
            )
            PendingDestructiveAction.ResetAcademy -> Triple(
                "Resetar apenas Gym Academy?",
                "Apenas academy_cards e academy_review_logs serão apagados. Catálogo, treinos, dieta e medições serão preservados.",
                "Resetar Academy"
            )
            PendingDestructiveAction.ClearHealthData -> Triple(
                "Limpar dados de Saúde?",
                "Apenas daily_health_metrics e o timestamp da última sincronização serão apagados. Treinos, dieta e catálogo serão preservados.",
                "Limpar Saúde"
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
                    PendingDestructiveAction.ClearLocalMedia -> onClearLocalMediaOnly()
                    PendingDestructiveAction.ResetAcademy -> onResetAcademyOnly()
                    PendingDestructiveAction.ClearHealthData -> onClearHealthDataOnly()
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

@Composable
private fun SimulatedMeasurementCard(
    title: String,
    trackedCount: Int,
    activeBadgeText: String,
    emptyBadgeText: String,
    description: String,
    anchorDay7Date: java.time.LocalDate?,
    quickInput: String,
    onQuickInputChange: (String) -> Unit,
    inputLabel: String,
    insertButtonLabel: String,
    loadButtonLabel: String,
    clearButtonLabel: String,
    isBusy: Boolean,
    onInsertQuick: () -> Unit,
    onLoadScenario: () -> Unit,
    onClearSimulated: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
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
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                GymSlutStatusBadge(
                    text = if (trackedCount > 0) activeBadgeText else emptyBadgeText,
                    containerColor = if (trackedCount > 0) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    contentColor = if (trackedCount > 0) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                    borderColor = if (trackedCount > 0) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            anchorDay7Date?.let { anchor ->
                Text(
                    text = "Âncora ativa: Dia 7 = ${BodyWeightFormatters.formatDate(anchor)} • Dia 8 = ${BodyWeightFormatters.formatDate(anchor.plusDays(1))}",
                    style = GymSlutTheme.numericTypography.metricSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GymSlutTextField(
                    value = quickInput,
                    onValueChange = onQuickInputChange,
                    label = { Text(inputLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                GymSlutSecondaryButton(
                    onClick = onInsertQuick,
                    enabled = !isBusy
                ) {
                    Text(insertButtonLabel)
                }
            }
            GymSlutPrimaryButton(
                onClick = onLoadScenario,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(loadButtonLabel)
            }
            GymSlutDestructiveButton(
                onClick = onClearSimulated,
                enabled = !isBusy && trackedCount > 0,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(clearButtonLabel)
            }
        }
    }
}

private const val DEBUG_VALID_ABC_PLAN_JSON = """{
  "schemaVersion": 1,
  "planName": "ABC Debug — Hipertrofia",
  "workouts": [
    {
      "name": "Treino A — Peito e Tríceps",
      "exercises": [
        { "name": "Supino Reto", "equipmentName": "Barra Reta", "sets": 4, "reps": 8, "restSeconds": 90 },
        { "name": "Tríceps Corda na Polia", "equipmentName": "Polia Alta", "sets": 3, "reps": 12, "restSeconds": 60 }
      ]
    },
    {
      "name": "Treino B — Costas e Bíceps",
      "exercises": [
        { "name": "Puxada Frontal Aberta", "equipmentName": "Polia Alta", "sets": 4, "reps": 10, "restSeconds": 90 },
        { "name": "Rosca Direta com Barra W", "equipmentName": "Barra W", "sets": 3, "reps": 12, "restSeconds": 60 }
      ]
    },
    {
      "name": "Treino C — Pernas",
      "exercises": [
        { "name": "Leg Press 45°", "equipmentName": "Leg Press 45°", "sets": 4, "reps": 10, "restSeconds": 120 }
      ]
    }
  ],
  "weeklySchedule": {
    "MON": "Treino A — Peito e Tríceps",
    "WED": "Treino B — Costas e Bíceps",
    "FRI": "Treino C — Pernas"
  }
}"""

private const val DEBUG_MARKDOWN_CONFLICT_PLAN_JSON = """Aqui está a sugestão de treino gerada pela IA:

```json
{
  "schemaVersion": 1,
  "planName": "Treino IA com Conflito",
  "workouts": [
    {
      "name": "Treino Único",
      "exercises": [
        { "name": "supino   reto com barra", "sets": 3, "reps": 10, "restSeconds": 60 },
        { "name": "elevacao lateral com halteres", "sets": 3, "reps": 12, "restSeconds": 45 },
        { "name": "Exercicio Inexistente XYZ", "sets": 3, "reps": 12, "restSeconds": 60 }
      ]
    }
  ],
  "weeklySchedule": {
    "SEG": "Treino Único",
    "QUA": "Treino Único"
  }
}
```

Bons treinos!"""

private const val DEBUG_MIXED_V2_PLAN_JSON = """{
  "schemaVersion": 2,
  "planName": "Treino Misto v2 — 4 Modos",
  "workouts": [
    {
      "name": "Treino Misto — Completo",
      "exercises": [
        { "name": "Supino Máquina", "equipmentName": "Supino Máquina", "sets": 3, "reps": 10, "restSeconds": 60 },
        { "name": "Flexão de Braço", "equipmentName": "Peso Corporal", "sets": 3, "reps": 15, "restSeconds": 60 },
        { "name": "Prancha Isométrica", "equipmentName": "Peso Corporal", "sets": 3, "durationSeconds": 45, "restSeconds": 45 },
        { "name": "Caminhada / Trote na Esteira", "equipmentName": "Esteira", "sets": 1, "durationMinutes": 20, "distanceKm": 2.5, "restSeconds": 0 }
      ]
    }
  ],
  "weeklySchedule": {
    "MON": "Treino Misto — Completo",
    "WED": "Treino Misto — Completo",
    "FRI": "Treino Misto — Completo"
  }
}"""
