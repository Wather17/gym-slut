package com.gymslut.app.feature.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.health.connect.client.PermissionController
import androidx.appcompat.app.AppCompatDelegate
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.BuildConfig
import com.gymslut.app.R
import com.gymslut.app.core.cloud.CloudBackupSettings
import com.gymslut.app.core.cloud.CloudSyncStatus
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.health.HealthConnectAvailability
import com.gymslut.app.core.locale.AppLanguage
import com.gymslut.app.core.locale.rememberAppLocale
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
                    } ?: throw IllegalStateException(
                        context.getString(R.string.settings_backup_stream_out_error)
                    )
                }
                viewModel.reportExportCompleted(success = true)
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
            try {
                val inputStream = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)
                } ?: throw IllegalStateException(
                    context.getString(R.string.settings_backup_stream_in_error)
                )
                viewModel.prepareRestore(inputStream)
            } catch (e: Exception) {
                viewModel.reportExportCompleted(
                    success = false,
                    errorMessage = context.getString(R.string.settings_backup_read_error)
                )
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
    val locale = rememberAppLocale()

    val (badgeText, badgeContainer, badgeContent, badgeBorder) = when {
        !cloudState.isConfigured -> Tuple4(
            stringResource(R.string.settings_cloud_badge_unconfigured),
            GymSlutTheme.colors.surfaceVariant,
            GymSlutTheme.colors.onSurfaceVariant,
            GymSlutTheme.colors.outlineVariant
        )
        cloudState.isSyncing -> Tuple4(
            stringResource(R.string.settings_cloud_badge_syncing),
            GymSlutTheme.colors.secondaryContainer,
            GymSlutTheme.colors.onSecondaryContainer,
            GymSlutTheme.colors.secondary
        )
        cloudState.status.lastStatus == CloudSyncStatus.ERROR -> Tuple4(
            stringResource(R.string.settings_cloud_badge_error),
            GymSlutTheme.colors.errorContainer,
            GymSlutTheme.colors.onErrorContainer,
            GymSlutTheme.colors.error
        )
        else -> Tuple4(
            stringResource(R.string.settings_cloud_badge_connected),
            GymSlutTheme.colors.primaryContainer,
            GymSlutTheme.colors.onPrimaryContainer,
            GymSlutTheme.colors.primary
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
                    text = stringResource(R.string.settings_cloud_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = GymSlutTheme.colors.onSurface,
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
                    text = stringResource(R.string.settings_cloud_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(spacing.xs))
                GymSlutPrimaryButton(
                    onClick = onOpenCloudConfig,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.settings_cloud_configure))
                }
            } else {
                Text(
                    text = "${cloudState.bucketName} • ${cloudState.keyPrefix.ifEmpty { "/" }}",
                    style = numeric.metricSmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )

                val lastSuccessMs = cloudState.status.lastSuccessEpochMs
                val lastBytes = cloudState.status.lastUploadedBytes
                if (lastSuccessMs != null) {
                    val sizeLabel = lastBytes?.let { " (${formatBytes(it)})" }.orEmpty()
                    Text(
                        text = stringResource(
                            R.string.settings_cloud_last_backup,
                            formatEpochTimestamp(lastSuccessMs, locale),
                            sizeLabel
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                }

                cloudState.status.lastErrorMessage?.let { errorMsg ->
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.error
                    )
                }

                HorizontalDivider(color = GymSlutTheme.colors.outlineVariant.copy(alpha = 0.5f))

                PreferenceSwitchRow(
                    title = stringResource(R.string.settings_cloud_auto_title),
                    subtitle = stringResource(R.string.settings_cloud_auto_subtitle),
                    checked = cloudState.settings.autoBackupEnabled,
                    onCheckedChange = onSetAutoBackupEnabled
                )
                HorizontalDivider(color = GymSlutTheme.colors.outlineVariant.copy(alpha = 0.5f))
                PreferenceSwitchRow(
                    title = stringResource(R.string.settings_cloud_wifi_title),
                    subtitle = stringResource(R.string.settings_cloud_wifi_subtitle),
                    checked = cloudState.settings.wifiOnly,
                    onCheckedChange = onSetWifiOnly
                )
                HorizontalDivider(color = GymSlutTheme.colors.outlineVariant.copy(alpha = 0.5f))

                Text(
                    text = stringResource(R.string.settings_cloud_retention_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = GymSlutTheme.colors.onSurface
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
                    Text(
                        stringResource(
                            if (isSyncing) R.string.health_syncing_ellipsis
                            else R.string.settings_cloud_backup_now
                        )
                    )
                }
                GymSlutSecondaryButton(
                    onClick = onOpenCloudRestore,
                    enabled = !isSyncing,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.settings_cloud_restore))
                }
                GymSlutTextButton(
                    onClick = onOpenCloudConfig,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.settings_cloud_manage))
                }
            }
        }
    }
}

private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.DARK -> R.string.settings_theme_dark
    ThemeMode.LIGHT -> R.string.settings_theme_light
    ThemeMode.SYSTEM -> R.string.settings_theme_system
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
    val locale = rememberAppLocale()

    val statusText = when {
        healthState.availability == HealthConnectAvailability.NOT_INSTALLED ->
            stringResource(R.string.settings_hc_status_not_installed)
        healthState.availability == HealthConnectAvailability.NOT_SUPPORTED ->
            stringResource(R.string.settings_hc_status_not_supported)
        healthState.permissions.allDataPermissionsGranted ->
            stringResource(R.string.settings_hc_status_connected)
        healthState.permissions.hasAnyDataPermission ->
            stringResource(R.string.settings_hc_status_partial)
        else ->
            stringResource(R.string.settings_hc_status_pending)
    }

    val sleepLabel = stringResource(R.string.health_domain_sleep)
    val stepsLabel = stringResource(R.string.health_domain_steps)
    val hydrationLabel = stringResource(R.string.health_domain_hydration)
    val historyLabel = stringResource(R.string.settings_hc_perm_history)
    val activePermissionsSummary = buildList {
        if (healthState.permissions.sleepGranted) add(sleepLabel)
        if (healthState.permissions.stepsGranted) add(stepsLabel)
        if (healthState.permissions.hydrationGranted) add(hydrationLabel)
        if (healthState.permissions.historyGranted) add(historyLabel)
    }.takeIf { it.isNotEmpty() }?.joinToString(" • ")
        ?: stringResource(R.string.settings_hc_perm_none)

    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.settings_hc_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = GymSlutTheme.colors.onSurface,
                    modifier = Modifier.weight(1f)
                )
                GymSlutStatusBadge(
                    text = statusText.uppercase(locale),
                    containerColor = if (healthState.permissions.hasAnyDataPermission) {
                        GymSlutTheme.colors.primaryContainer
                    } else {
                        GymSlutTheme.colors.surfaceContainerHighest
                    },
                    contentColor = if (healthState.permissions.hasAnyDataPermission) {
                        GymSlutTheme.colors.onPrimaryContainer
                    } else {
                        GymSlutTheme.colors.onSurfaceVariant
                    },
                    borderColor = if (healthState.permissions.hasAnyDataPermission) {
                        GymSlutTheme.colors.primary
                    } else {
                        GymSlutTheme.colors.outlineVariant
                    }
                )
            }

            Text(
                text = stringResource(R.string.settings_hc_active_permissions, activePermissionsSummary),
                style = MaterialTheme.typography.bodySmall,
                color = GymSlutTheme.colors.onSurfaceVariant
            )
            Text(
                text = stringResource(
                    R.string.settings_hc_last_sync,
                    HealthFormatters.formatLastSync(healthState.lastSyncEpochMs, locale = locale)
                ),
                style = numeric.metricSmall,
                color = GymSlutTheme.colors.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.settings_hc_samsung_tip),
                style = MaterialTheme.typography.bodySmall,
                color = GymSlutTheme.colors.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(spacing.xs))

            when (healthState.availability) {
                HealthConnectAvailability.AVAILABLE -> {
                    GymSlutPrimaryButton(
                        onClick = onRequestPermissions,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            stringResource(
                                if (healthState.permissions.hasAnyDataPermission) {
                                    R.string.settings_hc_manage_permissions
                                } else {
                                    R.string.settings_hc_connect
                                }
                            )
                        )
                    }
                    if (healthState.permissions.hasAnyDataPermission) {
                        GymSlutSecondaryButton(
                            onClick = onSyncNow,
                            enabled = !healthState.isSyncing,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                stringResource(
                                    if (healthState.isSyncing) R.string.health_syncing_ellipsis
                                    else R.string.health_sync_now
                                )
                            )
                        }
                        GymSlutSecondaryButton(
                            onClick = onReimportHistory,
                            enabled = !healthState.isSyncing,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.settings_hc_reimport_history))
                        }
                    }
                }
                HealthConnectAvailability.NOT_INSTALLED -> {
                    GymSlutSecondaryButton(
                        onClick = onOpenHealthConnectApp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.health_install_hc))
                    }
                }
                HealthConnectAvailability.NOT_SUPPORTED -> {
                    Text(
                        text = stringResource(R.string.settings_hc_not_supported_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                }
            }

            GymSlutSecondaryButton(
                onClick = onImportSamsungHealthFile,
                enabled = !isImportingSamsungHealth,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    stringResource(
                        if (isImportingSamsungHealth) R.string.settings_hc_reading_export
                        else R.string.settings_hc_import_samsung_file
                    )
                )
            }
            GymSlutTextButton(
                onClick = onImportSamsungHealthFolder,
                enabled = !isImportingSamsungHealth,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.settings_hc_import_samsung_folder))
            }

            GymSlutTextButton(
                onClick = onOpenHealth,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.settings_hc_open_health))
            }
        }
    }
}
