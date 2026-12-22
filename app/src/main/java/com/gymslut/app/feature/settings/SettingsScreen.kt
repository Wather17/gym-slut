package com.gymslut.app.feature.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.health.connect.client.PermissionController
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.BuildConfig
import com.gymslut.app.core.cloud.CloudBackupSettings
import com.gymslut.app.core.cloud.CloudSyncStatus
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.health.HealthConnectAvailability
import com.gymslut.app.feature.health.HealthFormatters
import com.gymslut.app.feature.health.SamsungHealthImportSheet
import com.gymslut.app.data.repository.SamsungHealthDomainSelection
import com.gymslut.app.core.designsystem.components.GymSlutAccentCard
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutWordmark
import com.gymslut.app.core.preferences.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    showDebugTools: Boolean = false,
    onOpenDebugTools: () -> Unit = {},
    onOpenBodyMeasurementReminders: () -> Unit = {},
    onOpenHealth: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    LifecycleResumeEffect(Unit) {
        viewModel.refreshHealthConnectStatus()
        onPauseOrDispose {}
    }

    val healthPermissionsLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) {
        viewModel.onHealthPermissionsResult()
    }

    val samsungFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.prepareSamsungHealthDocument(context, uri)
        }
    }

    val samsungFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.prepareSamsungHealthFolder(context, uri)
        }
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        viewModel.exportBackupToZip(out)
                    } ?: throw IllegalStateException("Fluxo de saída indisponível.")
                }
                viewModel.reportExportCompleted(success = true)
            } catch (e: Exception) {
                viewModel.reportExportCompleted(
                    success = false,
                    errorMessage = "Erro ao gravar arquivo: ${e.message ?: "erro"}"
                )
            }
        }
    }

    val createTelemetryCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            try {
                val csv = viewModel.exportUsageTelemetryCsv()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        output.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("Fluxo de saída indisponível.")
                }
                viewModel.reportTelemetryExportCompleted("CSV", success = true)
            } catch (e: Exception) {
                viewModel.reportTelemetryExportCompleted(
                    "CSV",
                    success = false,
                    errorMessage = "Erro ao gravar CSV: ${e.message ?: "erro"}"
                )
            }
        }
    }

    val createTelemetryJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            try {
                val json = viewModel.exportUsageTelemetryJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        output.write(json.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("Fluxo de saída indisponível.")
                }
                viewModel.reportTelemetryExportCompleted("JSON", success = true)
            } catch (e: Exception) {
                viewModel.reportTelemetryExportCompleted(
                    "JSON",
                    success = false,
                    errorMessage = "Erro ao gravar JSON: ${e.message ?: "erro"}"
                )
            }
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            try {
                val inputStream = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)
                } ?: throw IllegalStateException("Fluxo de entrada indisponível.")
                viewModel.prepareRestore(inputStream)
            } catch (e: Exception) {
                viewModel.reportExportCompleted(
                    success = false,
                    errorMessage = "Não foi possível ler o arquivo selecionado."
                )
            }
        }
    }

    SettingsScreenContent(
        state = state,
        onSelectThemeMode = viewModel::selectThemeMode,
        onSetKeepScreenOn = viewModel::setKeepScreenOn,
        onSetHapticFeedbackEnabled = viewModel::setHapticFeedbackEnabled,
        onSetAutoStartRestTimer = viewModel::setAutoStartRestTimer,
        onSetRestTimerVibrationEnabled = viewModel::setRestTimerVibrationEnabled,
        onSetWorkoutNotificationControlEnabled = viewModel::setWorkoutNotificationControlEnabled,
        onSetGamificationEnabled = viewModel::setGamificationEnabled,
        onSetTelemetryCollectionEnabled = viewModel::setTelemetryCollectionEnabled,
        onSetIncludeTelemetryInBackup = viewModel::setIncludeTelemetryInBackup,
        onExportTelemetryCsvClick = {
            createTelemetryCsvLauncher.launch(viewModel.suggestedTelemetryCsvFileName())
        },
        onExportTelemetryJsonClick = {
            createTelemetryJsonLauncher.launch(viewModel.suggestedTelemetryJsonFileName())
        },
        onExportBackupClick = {
            createDocumentLauncher.launch(viewModel.suggestedBackupFileName())
        },
        onRestoreBackupClick = {
            openDocumentLauncher.launch(
                arrayOf("application/zip", "application/json", "application/octet-stream", "*/*")
            )
        },
        onConfirmRestore = viewModel::confirmRestore,
        onCancelRestore = viewModel::cancelRestore,
        onClearFeedback = viewModel::clearFeedback,
        onOpenCloudConfig = viewModel::openCloudConfigDialog,
        onDismissCloudConfig = viewModel::dismissCloudConfigDialog,
        onTestAndSaveCloudConfig = viewModel::testAndSaveCloudConfig,
        onDisconnectCloudBackup = viewModel::disconnectCloudBackup,
        onSetAutoBackupEnabled = viewModel::setAutoBackupEnabled,
        onSetWifiOnly = viewModel::setWifiOnly,
        onSetRetentionCount = viewModel::setRetentionCount,
        onTriggerManualCloudBackup = viewModel::triggerManualCloudBackup,
        onOpenCloudRestore = viewModel::openCloudRestoreDialog,
        onDismissCloudRestore = viewModel::dismissCloudRestoreDialog,
        onSelectRemoteBackup = viewModel::selectRemoteBackupForRestore,
        showDebugTools = showDebugTools,
        onOpenDebugTools = onOpenDebugTools,
        onOpenBodyMeasurementReminders = onOpenBodyMeasurementReminders,
        onOpenHealth = onOpenHealth,
        onRequestHealthPermissions = {
            coroutineScope.launch {
                val perms = viewModel.getHealthConnectRequiredPermissions()
                if (perms.isNotEmpty()) {
                    runCatching { healthPermissionsLauncher.launch(perms) }
                        .onFailure { viewModel.openHealthConnectApp() }
                } else {
                    viewModel.openHealthConnectApp()
                }
            }
        },
        onSyncHealthNow = viewModel::syncHealthConnectNow,
        onReimportHealthHistory = viewModel::reimportHealthConnectHistory,
        onImportSamsungHealthFile = {
            samsungFileLauncher.launch(arrayOf("application/zip", "text/csv", "text/comma-separated-values", "*/*"))
        },
        onImportSamsungHealthFolder = {
            samsungFolderLauncher.launch(null)
        },
        onConfirmSamsungHealthImport = viewModel::confirmSamsungHealthImport,
        onDismissSamsungHealthImport = viewModel::dismissSamsungHealthImport,
        onOpenHealthConnectApp = viewModel::openHealthConnectApp
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsScreenContent(
    state: SettingsUiState,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onSetHapticFeedbackEnabled: (Boolean) -> Unit,
    onSetAutoStartRestTimer: (Boolean) -> Unit,
    onSetRestTimerVibrationEnabled: (Boolean) -> Unit,
    onSetWorkoutNotificationControlEnabled: (Boolean) -> Unit = {},
    onSetGamificationEnabled: (Boolean) -> Unit = {},
    onSetTelemetryCollectionEnabled: (Boolean) -> Unit = {},
    onSetIncludeTelemetryInBackup: (Boolean) -> Unit = {},
    onExportTelemetryCsvClick: () -> Unit = {},
    onExportTelemetryJsonClick: () -> Unit = {},
    onExportBackupClick: () -> Unit,
    onRestoreBackupClick: () -> Unit,
    onConfirmRestore: () -> Unit,
    onCancelRestore: () -> Unit,
    onClearFeedback: () -> Unit,
    onOpenCloudConfig: () -> Unit = {},
    onDismissCloudConfig: () -> Unit = {},
    onTestAndSaveCloudConfig: (String, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onDisconnectCloudBackup: () -> Unit = {},
    onSetAutoBackupEnabled: (Boolean) -> Unit = {},
    onSetWifiOnly: (Boolean) -> Unit = {},
    onSetRetentionCount: (Int) -> Unit = {},
    onTriggerManualCloudBackup: () -> Unit = {},
    onOpenCloudRestore: () -> Unit = {},
    onDismissCloudRestore: () -> Unit = {},
    onSelectRemoteBackup: (String) -> Unit = {},
    showDebugTools: Boolean = false,
    onOpenDebugTools: () -> Unit = {},
    onOpenBodyMeasurementReminders: () -> Unit = {},
    onOpenHealth: () -> Unit = {},
    onRequestHealthPermissions: () -> Unit = {},
    onSyncHealthNow: () -> Unit = {},
    onReimportHealthHistory: () -> Unit = {},
    onImportSamsungHealthFile: () -> Unit = {},
    onImportSamsungHealthFolder: () -> Unit = {},
    onConfirmSamsungHealthImport: (SamsungHealthDomainSelection) -> Unit = {},
    onDismissSamsungHealthImport: () -> Unit = {},
    onOpenHealthConnectApp: () -> Unit = {}
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val snackbarHostState = remember { SnackbarHostState() }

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
                    Text(
                        text = "Telemetria de uso",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Registra apenas áreas abertas e ações concluídas, sem valores pessoais.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PreferenceSwitchRow(
                        title = "Coletar telemetria de uso",
                        subtitle = "Desativar interrompe novos registros e mantém o histórico existente",
                        checked = state.telemetryCollectionEnabled,
                        onCheckedChange = onSetTelemetryCollectionEnabled
                    )
                    PreferenceSwitchRow(
                        title = "Incluir telemetria nos backups",
                        subtitle = "Desativar mantém eventos no aparelho e fora dos backups R2",
                        checked = state.includeTelemetryInBackup,
                        onCheckedChange = onSetIncludeTelemetryInBackup
                    )
                    GymSlutSecondaryButton(
                        onClick = onExportTelemetryCsvClick,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Exportar telemetria (CSV)")
                    }
                    GymSlutSecondaryButton(
                        onClick = onExportTelemetryJsonClick,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Exportar telemetria (JSON)")
                    }
                }
            }

            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Text(
                        text = "Aparência",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = spacing.minTouchTarget)
                                .clickable { onSelectThemeMode(mode) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = state.themeMode == mode,
                                onClick = { onSelectThemeMode(mode) }
                            )
                            Text(
                                text = mode.labelPtBr,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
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
                        text = "Treino e descanso",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    PreferenceSwitchRow(
                        title = "Manter tela ligada durante o treino",
                        subtitle = "Evita que o celular apague no meio da série",
                        checked = state.workoutPreferences.keepScreenOn,
                        onCheckedChange = onSetKeepScreenOn
                    )
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    PreferenceSwitchRow(
                        title = "Feedback tátil nas séries",
                        subtitle = "Vibração leve ao marcar uma série como concluída",
                        checked = state.workoutPreferences.hapticFeedbackEnabled,
                        onCheckedChange = onSetHapticFeedbackEnabled
                    )
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    PreferenceSwitchRow(
                        title = "Iniciar descanso automaticamente",
                        subtitle = "Começa o timer ao marcar uma série como concluída",
                        checked = state.workoutPreferences.autoStartRestTimer,
                        onCheckedChange = onSetAutoStartRestTimer
                    )
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    PreferenceSwitchRow(
                        title = "Vibrar ao finalizar o descanso",
                        subtitle = "Avisa com vibração quando o tempo zerar",
                        checked = state.workoutPreferences.restTimerVibrationEnabled,
                        onCheckedChange = onSetRestTimerVibrationEnabled
                    )
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    PreferenceSwitchRow(
                        title = "Controle na barra de notificações",
                        subtitle = "Registrar séries, carga e repetições sem abrir o app",
                        checked = state.workoutPreferences.workoutNotificationControlEnabled,
                        onCheckedChange = onSetWorkoutNotificationControlEnabled
                    )
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    PreferenceSwitchRow(
                        title = "Gamificação (XP, níveis e streaks)",
                        subtitle = "Exibe progresso opcional na aba Hoje com base no seu histórico",
                        checked = state.gamificationEnabled,
                        onCheckedChange = onSetGamificationEnabled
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
                        text = "Backup de dados",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Exporte um pacote .zip com seus aparelhos, exercícios, planos, histórico, fotos customizadas e preferências do app, ou restaure backups .zip e .json antigos.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    GymSlutPrimaryButton(
                        onClick = onExportBackupClick,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Exportar backup (.zip)")
                    }
                    GymSlutSecondaryButton(
                        onClick = onRestoreBackupClick,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Restaurar backup (.zip ou .json)")
                    }
                }
            }

            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    Text("Lembretes de medidas corporais", style = MaterialTheme.typography.titleMedium)
                    val weight = state.bodyMeasurementReminders.firstOrNull { it.id == "body_weight" }
                    val waist = state.bodyMeasurementReminders.firstOrNull { it.id == "waist_measurement" }
                    Text(
                        "Peso: ${if (weight?.enabled == true) "Ativo" else "Desativado"} · " +
                            "Cintura: ${if (waist?.enabled == true) "Ativo" else "Desativado"}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    GymSlutSecondaryButton(onClick = onOpenBodyMeasurementReminders) {
                        Text("Configurar medidas")
                    }
                }
            }

            CloudBackupSectionCard(
                cloudState = state.cloudBackup,
                onOpenCloudConfig = onOpenCloudConfig,
                onSetAutoBackupEnabled = onSetAutoBackupEnabled,
                onSetWifiOnly = onSetWifiOnly,
                onSetRetentionCount = onSetRetentionCount,
                onTriggerManualCloudBackup = onTriggerManualCloudBackup,
                onOpenCloudRestore = onOpenCloudRestore
            )

            HealthConnectSectionCard(
                healthState = state.healthConnect,
                isImportingSamsungHealth = state.isImportingSamsungHealth,
                onRequestPermissions = onRequestHealthPermissions,
                onSyncNow = onSyncHealthNow,
                onReimportHistory = onReimportHealthHistory,
                onImportSamsungHealthFile = onImportSamsungHealthFile,
                onImportSamsungHealthFolder = onImportSamsungHealthFolder,
                onOpenHealth = onOpenHealth,
                onOpenHealthConnectApp = onOpenHealthConnectApp
            )

            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Text(
                        text = "Sobre",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    GymSlutWordmark()
                    val buildLabel = if (BuildConfig.DEBUG) " • Debug" else ""
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})$buildLabel",
                        style = numeric.metricSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "100% offline • Licença MIT",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (showDebugTools) {
                GymSlutAccentCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        GymSlutStatusBadge(
                            text = "DEBUG ONLY",
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary,
                            borderColor = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "Ferramentas de Debug",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Diagnóstico local do Room, vitrine do Design System e utilitários exclusivos desta variante de testes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        GymSlutPrimaryButton(
                            onClick = onOpenDebugTools,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Abrir ferramentas de Debug")
                        }
                    }
                }
            }
        }
    }

    state.pendingRestore?.let { summary ->
        val legacyNote = if (summary.isLegacyJson) {
            "\n\nFormato JSON legado (sem fotos locais)."
        } else {
            ""
        }
        val preferencesNote = if (summary.includesUserPreferences) {
            "\n• O tema, as preferências de treino e as políticas de backup na nuvem também serão restaurados."
        } else {
            ""
        }
        GymSlutConfirmDialog(
            onDismissRequest = onCancelRestore,
            title = "Restaurar backup",
            message = "Esta ação substituirá todos os dados atuais por:\n" +
                "• ${summary.planCount} plano(s) de treino e ${summary.sessionCount} sessão(ões)\n" +
                "• ${summary.equipmentCount} aparelho(s) e ${summary.exerciseCount} exercício(s)\n" +
                "• ${summary.mealPlanCount} plano(s) alimentar(es) e ${summary.foodItemCount} alimento(s)\n" +
                "• ${summary.bodyWeightCount} pesagem(ns) e ${summary.waistMeasurementCount} medida(s) de cintura\n" +
                "• ${summary.customPhotoCount} foto(s) customizada(s)$preferencesNote$legacyNote\n\n" +
                "Deseja continuar?",
            confirmLabel = "Restaurar",
            isDestructive = true,
            onConfirm = onConfirmRestore
        )
    }

    if (state.cloudBackup.showConfigDialog) {
        CloudBackupConfigDialog(
            state = state.cloudBackup,
            onDismiss = onDismissCloudConfig,
            onTestAndSave = onTestAndSaveCloudConfig,
            onDisconnect = onDisconnectCloudBackup
        )
    }

    if (state.cloudBackup.showRestoreListDialog) {
        CloudRestoreListDialog(
            state = state.cloudBackup,
            onDismiss = onDismissCloudRestore,
            onSelectBackup = onSelectRemoteBackup,
            onRetryList = onOpenCloudRestore
        )
    }

    if (state.pendingSamsungImport != null) {
        SamsungHealthImportSheet(
            preview = state.pendingSamsungImport,
            isImporting = state.isImportingSamsungHealth,
            onDismiss = onDismissSamsungHealthImport,
            onConfirm = onConfirmSamsungHealthImport
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CloudBackupSectionCard(
    cloudState: CloudBackupUiState,
    onOpenCloudConfig: () -> Unit,
    onSetAutoBackupEnabled: (Boolean) -> Unit,
    onSetWifiOnly: (Boolean) -> Unit,
    onSetRetentionCount: (Int) -> Unit,
    onTriggerManualCloudBackup: () -> Unit,
    onOpenCloudRestore: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography

    val (badgeText, badgeContainer, badgeContent, badgeBorder) = when {
        !cloudState.isConfigured -> Tuple4(
            "NÃO CONFIGURADO",
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.outlineVariant
        )
        cloudState.isSyncing -> Tuple4(
            "SINCRONIZANDO",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            MaterialTheme.colorScheme.secondary
        )
        cloudState.status.lastStatus == CloudSyncStatus.ERROR -> Tuple4(
            "ERRO",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            MaterialTheme.colorScheme.error
        )
        else -> Tuple4(
            "CONECTADO",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            MaterialTheme.colorScheme.primary
        )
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
                    text = "Backup na Nuvem (Cloudflare R2)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                GymSlutStatusBadge(
                    text = badgeText,
                    containerColor = badgeContainer,
                    contentColor = badgeContent,
                    borderColor = badgeBorder
                )
            }

            if (!cloudState.isConfigured) {
                Text(
                    text = "Envie seus backups .zip (dados e fotos) automaticamente para o seu próprio bucket Cloudflare R2, 100% sob seu controle.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(spacing.xs))
                GymSlutPrimaryButton(
                    onClick = onOpenCloudConfig,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Configurar Cloudflare R2")
                }
            } else {
                Text(
                    text = "${cloudState.bucketName} • ${cloudState.keyPrefix.ifEmpty { "/" }}",
                    style = numeric.metricSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val lastSuccessMs = cloudState.status.lastSuccessEpochMs
                val lastBytes = cloudState.status.lastUploadedBytes
                if (lastSuccessMs != null) {
                    val sizeLabel = lastBytes?.let { " (${formatBytes(it)})" }.orEmpty()
                    Text(
                        text = "Último backup: ${formatEpochTimestamp(lastSuccessMs)}$sizeLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                cloudState.status.lastErrorMessage?.let { errorMsg ->
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                PreferenceSwitchRow(
                    title = "Backup automático",
                    subtitle = "Envia ao finalizar treinos e 1× por dia",
                    checked = cloudState.settings.autoBackupEnabled,
                    onCheckedChange = onSetAutoBackupEnabled
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                PreferenceSwitchRow(
                    title = "Somente no Wi-Fi",
                    subtitle = "Evita consumo de dados móveis com fotos",
                    checked = cloudState.settings.wifiOnly,
                    onCheckedChange = onSetWifiOnly
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Text(
                    text = "Manter últimos backups",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    CloudBackupSettings.RETENTION_OPTIONS.forEach { option ->
                        GymSlutFilterChip(
                            selected = cloudState.settings.retentionCount == option,
                            onClick = { onSetRetentionCount(option) },
                            label = "$option"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(spacing.xs))
                val isSyncing = cloudState.isSyncing
                GymSlutPrimaryButton(
                    onClick = onTriggerManualCloudBackup,
                    enabled = !isSyncing,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isSyncing) "Sincronizando..." else "Fazer backup agora")
                }
                GymSlutSecondaryButton(
                    onClick = onOpenCloudRestore,
                    enabled = !isSyncing,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Restaurar da nuvem")
                }
                GymSlutTextButton(
                    onClick = onOpenCloudConfig,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Configurar / Desconectar R2")
                }
            }
        }
    }
}

private data class Tuple4<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)

@Composable
private fun PreferenceSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = spacing.minTouchTarget)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun HealthConnectSectionCard(
    healthState: HealthConnectSettingsUiState,
    isImportingSamsungHealth: Boolean,
    onRequestPermissions: () -> Unit,
    onSyncNow: () -> Unit,
    onReimportHistory: () -> Unit,
    onImportSamsungHealthFile: () -> Unit,
    onImportSamsungHealthFolder: () -> Unit,
    onOpenHealth: () -> Unit,
    onOpenHealthConnectApp: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography

    val statusText = when {
        healthState.availability == HealthConnectAvailability.NOT_INSTALLED ->
            "Health Connect não instalado"
        healthState.availability == HealthConnectAvailability.NOT_SUPPORTED ->
            "Não suportado neste aparelho"
        healthState.permissions.allDataPermissionsGranted ->
            "Conectado"
        healthState.permissions.hasAnyDataPermission ->
            "Permissões parciais"
        else ->
            "Permissões pendentes"
    }

    val activePermissionsSummary = buildList {
        if (healthState.permissions.sleepGranted) add("Sono")
        if (healthState.permissions.stepsGranted) add("Passos")
        if (healthState.permissions.hydrationGranted) add("Hidratação")
        if (healthState.permissions.historyGranted) add("Histórico > 30d")
    }.takeIf { it.isNotEmpty() }?.joinToString(" • ") ?: "Nenhuma permissão concedida"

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
                    text = "Saúde (Health Connect)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                GymSlutStatusBadge(
                    text = statusText.uppercase(),
                    containerColor = if (healthState.permissions.hasAnyDataPermission) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    contentColor = if (healthState.permissions.hasAnyDataPermission) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    borderColor = if (healthState.permissions.hasAnyDataPermission) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                )
            }

            Text(
                text = "Permissões ativas: $activePermissionsSummary",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Última sync: ${HealthFormatters.formatLastSync(healthState.lastSyncEpochMs)}",
                style = numeric.metricSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Para Galaxy Fit/Watch, ative Configurações → Health Connect dentro do app Samsung Health.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(spacing.xs))

            when (healthState.availability) {
                HealthConnectAvailability.AVAILABLE -> {
                    GymSlutPrimaryButton(
                        onClick = onRequestPermissions,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (healthState.permissions.hasAnyDataPermission) {
                                "Gerenciar permissões"
                            } else {
                                "Conectar Health Connect"
                            }
                        )
                    }
                    if (healthState.permissions.hasAnyDataPermission) {
                        GymSlutSecondaryButton(
                            onClick = onSyncNow,
                            enabled = !healthState.isSyncing,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (healthState.isSyncing) "Sincronizando..." else "Sincronizar agora")
                        }
                        GymSlutSecondaryButton(
                            onClick = onReimportHistory,
                            enabled = !healthState.isSyncing,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Reimportar histórico")
                        }
                    }
                }
                HealthConnectAvailability.NOT_INSTALLED -> {
                    GymSlutSecondaryButton(
                        onClick = onOpenHealthConnectApp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Instalar Health Connect")
                    }
                }
                HealthConnectAvailability.NOT_SUPPORTED -> {
                    Text(
                        text = "Este dispositivo não suporta a leitura do Android Health Connect.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            GymSlutSecondaryButton(
                onClick = onImportSamsungHealthFile,
                enabled = !isImportingSamsungHealth,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isImportingSamsungHealth) "Lendo export..." else "Importar Samsung Health (.zip / CSV)")
            }
            GymSlutTextButton(
                onClick = onImportSamsungHealthFolder,
                enabled = !isImportingSamsungHealth,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Importar pasta do Samsung Health")
            }

            GymSlutTextButton(
                onClick = onOpenHealth,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Abrir Saúde")
            }
        }
    }
}
