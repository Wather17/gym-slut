package com.gymslut.app.feature.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.health.connect.client.PermissionController
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.isActive
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.BuildConfig
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.locale.AppLanguage
import com.gymslut.app.feature.health.SamsungHealthImportSheet
import com.gymslut.app.data.repository.SamsungHealthDomainSelection
import com.gymslut.app.core.designsystem.components.GymSlutAccentCard
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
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
    onOpenTelemetrySummary: () -> Unit = {},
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
            viewModel.prepareSamsungHealthDocument(context.applicationContext, uri)
        }
    }

    val samsungFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.prepareSamsungHealthFolder(context.applicationContext, uri)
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
                    } ?: throw IllegalStateException(
                        context.getString(R.string.settings_backup_stream_out_error)
                    )
                }
                viewModel.reportExportCompleted(success = true)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                val err = e.message ?: context.getString(R.string.settings_short_error)
                viewModel.reportExportCompleted(
                    success = false,
                    errorMessage = context.getString(R.string.settings_backup_write_error, err)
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
                    } ?: throw IllegalStateException(
                        context.getString(R.string.settings_backup_stream_out_error)
                    )
                }
                viewModel.reportTelemetryExportCompleted("CSV", success = true)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                val err = e.message ?: context.getString(R.string.settings_short_error)
                viewModel.reportTelemetryExportCompleted(
                    "CSV",
                    success = false,
                    errorMessage = context.getString(R.string.settings_telemetry_export_csv_error, err)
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
                    } ?: throw IllegalStateException(
                        context.getString(R.string.settings_backup_stream_out_error)
                    )
                }
                viewModel.reportTelemetryExportCompleted("JSON", success = true)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                val err = e.message ?: context.getString(R.string.settings_short_error)
                viewModel.reportTelemetryExportCompleted(
                    "JSON",
                    success = false,
                    errorMessage = context.getString(R.string.settings_telemetry_export_json_error, err)
                )
            }
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            var openedStream: java.io.InputStream? = null
            var handedOff = false
            try {
                val stream = withContext(Dispatchers.IO) {
                    val s = context.contentResolver.openInputStream(uri)
                    if (s != null && !isActive) {
                        s.close()
                        throw CancellationException("Restore cancelled before handoff")
                    }
                    s
                } ?: throw IllegalStateException(
                    context.getString(R.string.settings_backup_stream_in_error)
                )
                openedStream = stream
                viewModel.prepareRestore(stream)
                handedOff = true
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                viewModel.reportExportCompleted(
                    success = false,
                    errorMessage = context.getString(R.string.settings_backup_read_error)
                )
            } finally {
                if (!handedOff) {
                    runCatching { openedStream?.close() }
                }
            }
        }
    }

    SettingsScreenContent(
        state = state,
        selectedAppLanguage = AppCompatDelegate.getApplicationLocales().toLanguageTags(),
        onSelectAppLanguage = { languageTag ->
            AppCompatDelegate.setApplicationLocales(
                AppLanguage.fromLanguageTags(languageTag).toLocaleListCompat()
            )
        },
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
    selectedAppLanguage: String = "",
    onSelectAppLanguage: (String) -> Unit = {},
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
    onOpenTelemetrySummary: () -> Unit = {},
    onClearTelemetryConfirmed: () -> Unit = {},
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
        containerColor = GymSlutTheme.colors.background,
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
            // 1. Appearance & Language
            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg)
                        .selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Text(
                        text = stringResource(R.string.settings_appearance_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = GymSlutTheme.colors.onSurface
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    ThemeMode.entries.forEach { mode ->
                        val selected = state.themeMode == mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = spacing.minTouchTarget)
                                .selectable(
                                    selected = selected,
                                    role = Role.RadioButton,
                                    onClick = { onSelectThemeMode(mode) }
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = null
                            )
                            Text(
                                text = stringResource(mode.labelRes()),
                                style = MaterialTheme.typography.bodyLarge,
                                color = GymSlutTheme.colors.onSurface,
                                modifier = Modifier.padding(start = spacing.sm)
                            )
                        }
                    }
                }
            }

            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                val currentLanguage = AppLanguage.fromLanguageTags(selectedAppLanguage)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg)
                        .selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Text(
                        stringResource(R.string.settings_language_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = GymSlutTheme.colors.onSurface
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    AppLanguage.entries.forEach { language ->
                        val selected = currentLanguage == language
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = spacing.minTouchTarget)
                                .selectable(
                                    selected = selected,
                                    role = Role.RadioButton,
                                    onClick = { onSelectAppLanguage(language.languageTag) }
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = null
                            )
                            Text(
                                stringResource(language.labelRes),
                                style = MaterialTheme.typography.bodyLarge,
                                color = GymSlutTheme.colors.onSurface,
                                modifier = Modifier.padding(start = spacing.sm)
                            )
                        }
                    }
                }
            }

            // 2. Workout & Rest
            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    Text(
                        text = stringResource(R.string.settings_workout_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = GymSlutTheme.colors.onSurface
                    )
                    PreferenceSwitchRow(
                        title = stringResource(R.string.settings_keep_screen_on_title),
                        subtitle = stringResource(R.string.settings_keep_screen_on_subtitle),
                        checked = state.workoutPreferences.keepScreenOn,
                        onCheckedChange = onSetKeepScreenOn
                    )
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = GymSlutTheme.colors.outlineVariant
                    )
                    PreferenceSwitchRow(
                        title = stringResource(R.string.settings_haptic_title),
                        subtitle = stringResource(R.string.settings_haptic_subtitle),
                        checked = state.workoutPreferences.hapticFeedbackEnabled,
                        onCheckedChange = onSetHapticFeedbackEnabled
                    )
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = GymSlutTheme.colors.outlineVariant
                    )
                    PreferenceSwitchRow(
                        title = stringResource(R.string.settings_auto_rest_title),
                        subtitle = stringResource(R.string.settings_auto_rest_subtitle),
                        checked = state.workoutPreferences.autoStartRestTimer,
                        onCheckedChange = onSetAutoStartRestTimer
                    )
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = GymSlutTheme.colors.outlineVariant
                    )
                    PreferenceSwitchRow(
                        title = stringResource(R.string.settings_rest_vibration_title),
                        subtitle = stringResource(R.string.settings_rest_vibration_subtitle),
                        checked = state.workoutPreferences.restTimerVibrationEnabled,
                        onCheckedChange = onSetRestTimerVibrationEnabled
                    )
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = GymSlutTheme.colors.outlineVariant
                    )
                    PreferenceSwitchRow(
                        title = stringResource(R.string.settings_notif_control_title),
                        subtitle = stringResource(R.string.settings_notif_control_subtitle),
                        checked = state.workoutPreferences.workoutNotificationControlEnabled,
                        onCheckedChange = onSetWorkoutNotificationControlEnabled
                    )
                }
            }

            // 3. Reminders & Gamification
            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    Text(
                        stringResource(R.string.settings_body_reminders_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    val weight = state.bodyMeasurementReminders.firstOrNull { it.id == "body_weight" }
                    val waist = state.bodyMeasurementReminders.firstOrNull { it.id == "waist_measurement" }
                    val enabledText = stringResource(R.string.bodyweight_reminder_enabled)
                    val disabledText = stringResource(R.string.bodyweight_reminder_disabled)
                    Text(
                        stringResource(
                            R.string.settings_body_reminders_status,
                            if (weight?.enabled == true) enabledText else disabledText,
                            if (waist?.enabled == true) enabledText else disabledText
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    GymSlutSecondaryButton(onClick = onOpenBodyMeasurementReminders) {
                        Text(stringResource(R.string.settings_body_reminders_action))
                    }
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = GymSlutTheme.colors.outlineVariant
                    )
                    PreferenceSwitchRow(
                        title = stringResource(R.string.settings_gamification_title),
                        subtitle = stringResource(R.string.settings_gamification_subtitle),
                        checked = state.gamificationEnabled,
                        onCheckedChange = onSetGamificationEnabled
                    )
                }
            }

            // 4. Health Connect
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

            // 5. Backup & Cloud (R2)
            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    Text(
                        text = stringResource(R.string.settings_backup_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = GymSlutTheme.colors.onSurface
                    )
                    Text(
                        text = stringResource(R.string.settings_backup_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    GymSlutPrimaryButton(
                        onClick = onExportBackupClick,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.settings_backup_export))
                    }
                    GymSlutSecondaryButton(
                        onClick = onRestoreBackupClick,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.settings_backup_restore))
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

            // 6. Privacy & Telemetry
            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    Text(
                        text = stringResource(R.string.settings_telemetry_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = GymSlutTheme.colors.onSurface
                    )
                    Text(
                        text = stringResource(R.string.settings_telemetry_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                    PreferenceSwitchRow(
                        title = stringResource(R.string.settings_telemetry_collect_title),
                        subtitle = stringResource(R.string.settings_telemetry_collect_subtitle),
                        checked = state.telemetryCollectionEnabled,
                        onCheckedChange = onSetTelemetryCollectionEnabled
                    )
                    PreferenceSwitchRow(
                        title = stringResource(R.string.settings_telemetry_backup_title),
                        subtitle = stringResource(R.string.settings_telemetry_backup_subtitle),
                        checked = state.includeTelemetryInBackup,
                        onCheckedChange = onSetIncludeTelemetryInBackup
                    )
                    GymSlutSecondaryButton(
                        onClick = onOpenTelemetrySummary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.settings_telemetry_summary_cta))
                    }
                    GymSlutSecondaryButton(
                        onClick = onExportTelemetryCsvClick,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.settings_telemetry_export_csv))
                    }
                    GymSlutSecondaryButton(
                        onClick = onExportTelemetryJsonClick,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.settings_telemetry_export_json))
                    }
                    var showClearTelemetryDialog by remember { mutableStateOf(false) }
                    com.gymslut.app.core.designsystem.components.GymSlutTextButton(
                        onClick = { showClearTelemetryDialog = true },
                        destructive = true,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.settings_telemetry_clear_cta))
                    }
                    if (showClearTelemetryDialog) {
                        com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog(
                            onDismissRequest = { showClearTelemetryDialog = false },
                            title = stringResource(R.string.settings_telemetry_clear_dialog_title),
                            message = stringResource(R.string.settings_telemetry_clear_dialog_message),
                            confirmLabel = stringResource(R.string.settings_telemetry_clear_confirm),
                            dismissLabel = stringResource(R.string.settings_telemetry_clear_cancel),
                            isDestructive = true,
                            onConfirm = {
                                showClearTelemetryDialog = false
                                onClearTelemetryConfirmed()
                            }
                        )
                    }
                }
            }

            // 7. About

            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Text(
                        text = stringResource(R.string.settings_about_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = GymSlutTheme.colors.onSurface
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    GymSlutWordmark()
                    val buildLabel = if (BuildConfig.DEBUG) {
                        stringResource(R.string.settings_about_debug_suffix)
                    } else {
                        ""
                    }
                    Text(
                        text = stringResource(
                            R.string.settings_about_version,
                            BuildConfig.VERSION_NAME,
                            BuildConfig.VERSION_CODE,
                            buildLabel
                        ),
                        style = numeric.metricSmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.settings_about_footer),
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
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
                            text = stringResource(R.string.settings_debug_badge),
                            containerColor = GymSlutTheme.colors.secondary,
                            contentColor = GymSlutTheme.colors.onSecondary,
                            borderColor = GymSlutTheme.colors.secondary
                        )
                        Text(
                            text = stringResource(R.string.settings_debug_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = GymSlutTheme.colors.onSecondaryContainer
                        )
                        Text(
                            text = stringResource(R.string.settings_debug_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = GymSlutTheme.colors.onSecondaryContainer
                        )
                        GymSlutPrimaryButton(
                            onClick = onOpenDebugTools,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.settings_debug_open))
                        }
                    }
                }
            }
        }
    }

    state.pendingRestore?.let { summary ->
        val legacyNote = if (summary.isLegacyJson) {
            stringResource(R.string.settings_restore_legacy_note)
        } else {
            ""
        }
        val preferencesNote = if (summary.includesUserPreferences) {
            stringResource(R.string.settings_restore_preferences_note)
        } else {
            ""
        }
        GymSlutConfirmDialog(
            onDismissRequest = onCancelRestore,
            title = stringResource(R.string.settings_restore_dialog_title),
            message = stringResource(
                R.string.settings_restore_dialog_message,
                summary.planCount,
                summary.sessionCount,
                summary.equipmentCount,
                summary.exerciseCount,
                summary.mealPlanCount,
                summary.foodItemCount,
                summary.bodyWeightCount,
                summary.waistMeasurementCount,
                summary.customPhotoCount,
                preferencesNote,
                legacyNote
            ),
            confirmLabel = stringResource(R.string.action_restore),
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

private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.DARK -> R.string.settings_theme_dark
    ThemeMode.LIGHT -> R.string.settings_theme_light
    ThemeMode.SYSTEM -> R.string.settings_theme_system
}

@Composable
internal fun PreferenceSwitchRow(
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
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(vertical = spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(GymSlutTheme.spacing.xxs)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = GymSlutTheme.colors.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = GymSlutTheme.colors.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null
        )
    }
}
