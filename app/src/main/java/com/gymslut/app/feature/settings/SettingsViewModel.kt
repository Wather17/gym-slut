package com.gymslut.app.feature.settings

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.R
import com.gymslut.app.core.cloud.CloudBackupClient
import com.gymslut.app.core.cloud.CloudBackupException
import com.gymslut.app.core.cloud.CloudBackupManager
import com.gymslut.app.core.cloud.CloudBackupPreferencesStore
import com.gymslut.app.core.cloud.CloudBackupScheduler
import com.gymslut.app.core.cloud.CloudBackupSettings
import com.gymslut.app.core.cloud.CloudBackupStatus
import com.gymslut.app.core.cloud.NoOpCloudBackupScheduler
import com.gymslut.app.core.cloud.R2Config
import com.gymslut.app.core.cloud.R2CredentialsStore
import com.gymslut.app.core.cloud.RemoteBackupObject
import com.gymslut.app.core.health.HealthConnectAvailability
import com.gymslut.app.core.health.HealthConnectGateway
import com.gymslut.app.core.health.HealthPermissionsState
import com.gymslut.app.core.health.HealthSyncManager
import com.gymslut.app.core.locale.AppLocaleHelper
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.notification.ReminderConfig
import com.gymslut.app.core.notification.ReminderManager
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.time.SystemCurrentDateProvider
import com.gymslut.app.core.telemetry.NoOpUsageTelemetry
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.core.telemetry.UsageTelemetryExport
import com.gymslut.app.core.telemetry.UsageTelemetry
import com.gymslut.app.data.repository.BackupRepository
import com.gymslut.app.data.repository.BackupValidationException
import com.gymslut.app.data.repository.PreparedBackup
import com.gymslut.app.data.repository.PreparedBackupSummary
import com.gymslut.app.data.repository.SamsungHealthDomainSelection
import com.gymslut.app.data.repository.SamsungHealthImportManager
import com.gymslut.app.data.repository.SamsungHealthImportPreview
import com.gymslut.app.feature.health.HealthSyncFeedbackFormatter
import com.gymslut.app.feature.health.formatSamsungHealthImportSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject

data class CloudBackupUiState(
    val isConfigured: Boolean = false,
    val accountId: String = "",
    val bucketName: String? = null,
    val keyPrefix: String = R2Config.defaultKeyPrefix(),
    val accessKeyId: String = "",
    val hasSavedSecretKey: Boolean = false,
    val settings: CloudBackupSettings = CloudBackupSettings(),
    val status: CloudBackupStatus = CloudBackupStatus(),
    val isSyncing: Boolean = false,
    val showConfigDialog: Boolean = false,
    val isTestingConnection: Boolean = false,
    val configDialogError: String? = null,
    val showRestoreListDialog: Boolean = false,
    val isLoadingRemoteBackups: Boolean = false,
    val remoteBackupsError: String? = null,
    val remoteBackups: List<RemoteBackupObject> = emptyList(),
    val isDownloadingRestore: Boolean = false
) {
    override fun toString(): String {
        return "CloudBackupUiState(isConfigured=$isConfigured, accountId=$accountId, " +
            "bucketName=$bucketName, keyPrefix=$keyPrefix, accessKeyId=***, " +
            "hasSavedSecretKey=$hasSavedSecretKey, settings=$settings, status=$status, " +
            "isSyncing=$isSyncing, showConfigDialog=$showConfigDialog, isTestingConnection=$isTestingConnection, " +
            "configDialogError=$configDialogError, showRestoreListDialog=$showRestoreListDialog, " +
            "isLoadingRemoteBackups=$isLoadingRemoteBackups, remoteBackupsError=$remoteBackupsError, " +
            "remoteBackupsCount=${remoteBackups.size}, isDownloadingRestore=$isDownloadingRestore)"
    }
}

data class HealthConnectSettingsUiState(
    val availability: HealthConnectAvailability = HealthConnectAvailability.NOT_SUPPORTED,
    val permissions: HealthPermissionsState = HealthPermissionsState(),
    val historyFeatureAvailable: Boolean = false,
    val lastSyncEpochMs: Long? = null,
    val isSyncing: Boolean = false
)

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.DEFAULT,
    val workoutPreferences: WorkoutPreferences = WorkoutPreferences(),
    val gamificationEnabled: Boolean = true,
    val telemetryCollectionEnabled: Boolean = true,
    val includeTelemetryInBackup: Boolean = true,
    val pendingRestore: PreparedBackupSummary? = null,
    val feedbackMessage: String? = null,
    val isError: Boolean = false,
    val cloudBackup: CloudBackupUiState = CloudBackupUiState(),
    val bodyMeasurementReminders: List<ReminderConfig> = emptyList(),
    val healthConnect: HealthConnectSettingsUiState = HealthConnectSettingsUiState(),
    val pendingSamsungImport: SamsungHealthImportPreview? = null,
    val isImportingSamsungHealth: Boolean = false
)

private data class CloudDialogTransientState(
    val showConfigDialog: Boolean = false,
    val isTestingConnection: Boolean = false,
    val configDialogError: String? = null,
    val showRestoreListDialog: Boolean = false,
    val isLoadingRemoteBackups: Boolean = false,
    val remoteBackupsError: String? = null,
    val remoteBackups: List<RemoteBackupObject> = emptyList(),
    val isDownloadingRestore: Boolean = false
)

private data class SettingsPreferencesUiState(
    val themeMode: ThemeMode,
    val workoutPreferences: WorkoutPreferences,
    val telemetryCollectionEnabled: Boolean,
    val includeTelemetryInBackup: Boolean
)

@HiltViewModel
class SettingsViewModel internal constructor(
    private val preferencesRepository: PreferencesRepository,
    private val backupRepository: BackupRepository,
    private val r2CredentialsStore: R2CredentialsStore? = null,
    private val cloudBackupClient: CloudBackupClient? = null,
    private val cloudBackupPreferencesStore: CloudBackupPreferencesStore? = null,
    private val cloudBackupManager: CloudBackupManager? = null,
    private val cloudBackupScheduler: CloudBackupScheduler = NoOpCloudBackupScheduler,
    private val reminderManager: ReminderManager? = null,
    private val currentDateProvider: CurrentDateProvider? = null,
    private val healthConnectGateway: HealthConnectGateway? = null,
    private val healthSyncManager: HealthSyncManager? = null,
    private val usageTelemetry: UsageTelemetry = NoOpUsageTelemetry,
    private val samsungHealthImportManager: SamsungHealthImportManager? = null,
    private val currentTimeProvider: com.gymslut.app.core.time.CurrentTimeProvider? = null,
    private val appContext: Context? = null
) : ViewModel() {

    @Inject
    constructor(
        @ApplicationContext appContext: Context,
        preferencesRepository: PreferencesRepository,
        backupRepository: BackupRepository,
        r2CredentialsStore: R2CredentialsStore? = null,
        cloudBackupClient: CloudBackupClient? = null,
        cloudBackupPreferencesStore: CloudBackupPreferencesStore? = null,
        cloudBackupManager: CloudBackupManager? = null,
        cloudBackupScheduler: CloudBackupScheduler = NoOpCloudBackupScheduler,
        reminderManager: ReminderManager? = null,
        currentDateProvider: CurrentDateProvider? = null,
        healthConnectGateway: HealthConnectGateway? = null,
        healthSyncManager: HealthSyncManager? = null,
        usageTelemetry: UsageTelemetry = NoOpUsageTelemetry,
        samsungHealthImportManager: SamsungHealthImportManager? = null,
        currentTimeProvider: com.gymslut.app.core.time.CurrentTimeProvider? = null
    ) : this(
        preferencesRepository = preferencesRepository,
        backupRepository = backupRepository,
        r2CredentialsStore = r2CredentialsStore,
        cloudBackupClient = cloudBackupClient,
        cloudBackupPreferencesStore = cloudBackupPreferencesStore,
        cloudBackupManager = cloudBackupManager,
        cloudBackupScheduler = cloudBackupScheduler,
        reminderManager = reminderManager,
        currentDateProvider = currentDateProvider,
        healthConnectGateway = healthConnectGateway,
        healthSyncManager = healthSyncManager,
        usageTelemetry = usageTelemetry,
        samsungHealthImportManager = samsungHealthImportManager,
        currentTimeProvider = currentTimeProvider,
        appContext = appContext as Context?
    )

    private fun localizedContext(): Context? = appContext?.let(AppLocaleHelper::localizedContext)

    private fun activeLocale(): Locale =
        if (appContext != null) AppLocaleHelper.activeLocale(appContext) else AppLocaleHelper.PT_BR

    private fun string(@StringRes resId: Int, fallback: String, vararg args: Any): String {
        val ctx = localizedContext()
        return if (ctx != null) ctx.getString(resId, *args) else fallback
    }

    private val pendingRestoreSummary = MutableStateFlow<PreparedBackupSummary?>(null)
    private val feedbackState = MutableStateFlow<Pair<String?, Boolean>>(null to false)
    private val cloudTransientState = MutableStateFlow(CloudDialogTransientState())
    private var activePreparedBackup: PreparedBackup? = null
    internal var activePreparedIsFromCloud: Boolean = false
    private var cloudConfigJob: Job? = null
    private var manualBackupJob: Job? = null
    private var cloudRestoreListJob: Job? = null
    private var cloudRestoreDownloadJob: Job? = null
    private val healthAvailabilityFlow = MutableStateFlow(HealthConnectAvailability.NOT_SUPPORTED)
    private val healthPermissionsFlow = MutableStateFlow(HealthPermissionsState())
    private val healthHistoryAvailableFlow = MutableStateFlow(false)
    private val healthIsSyncingFlow = MutableStateFlow(false)
    private val pendingSamsungImportFlow = MutableStateFlow<SamsungHealthImportPreview?>(null)
    private val isImportingSamsungFlow = MutableStateFlow(false)

    private val cloudConfigFlow: Flow<R2Config?> =
        r2CredentialsStore?.observeConfig() ?: flowOf(null)
    private val cloudSettingsFlow: Flow<CloudBackupSettings> =
        cloudBackupPreferencesStore?.settings ?: flowOf(CloudBackupSettings())
    private val cloudStatusFlow: Flow<CloudBackupStatus> =
        cloudBackupPreferencesStore?.status ?: flowOf(CloudBackupStatus())
    private val cloudIsSyncingFlow: Flow<Boolean> =
        cloudBackupManager?.isSyncing ?: flowOf(false)
    private val bodyRemindersFlow = reminderManager?.observeAll()?.map { reminders ->
        reminders.filter { it.id in setOf(ReminderManager.BODY_WEIGHT_ID, ReminderManager.WAIST_MEASUREMENT_ID) }
    } ?: flowOf(emptyList())

    init {
        viewModelScope.launch {
            if (reminderManager != null) {
                reminderManager.ensureBodyMeasurementDefaults(
                    (currentDateProvider ?: SystemCurrentDateProvider()).today()
                )
            }
        }
        refreshHealthConnectStatus()
    }

    private val cloudUiStateFlow: Flow<CloudBackupUiState> = combine(
        cloudConfigFlow,
        cloudSettingsFlow,
        cloudStatusFlow,
        cloudIsSyncingFlow,
        cloudTransientState
    ) { config, settings, status, isSyncing, transient ->
        CloudBackupUiState(
            isConfigured = config != null,
            accountId = config?.accountId.orEmpty(),
            bucketName = config?.bucketName,
            keyPrefix = config?.keyPrefix ?: R2Config.defaultKeyPrefix(),
            accessKeyId = config?.accessKeyId.orEmpty(),
            hasSavedSecretKey = config?.secretAccessKey?.isNotBlank() == true,
            settings = settings,
            status = status,
            isSyncing = isSyncing,
            showConfigDialog = transient.showConfigDialog,
            isTestingConnection = transient.isTestingConnection,
            configDialogError = transient.configDialogError,
            showRestoreListDialog = transient.showRestoreListDialog,
            isLoadingRemoteBackups = transient.isLoadingRemoteBackups,
            remoteBackupsError = transient.remoteBackupsError,
            remoteBackups = transient.remoteBackups,
            isDownloadingRestore = transient.isDownloadingRestore
        )
    }

    private val preferencesUiState = combine(
        preferencesRepository.themeMode,
        preferencesRepository.workoutPreferences,
        preferencesRepository.telemetryCollectionEnabled,
        preferencesRepository.includeTelemetryInBackup
    ) { theme, workoutPrefs, telemetryCollectionEnabled, includeTelemetryInBackup ->
        SettingsPreferencesUiState(theme, workoutPrefs, telemetryCollectionEnabled, includeTelemetryInBackup)
    }

    private val restoreUiState = combine(
        pendingRestoreSummary,
        feedbackState,
        cloudUiStateFlow
    ) { pendingSummary, feedback, cloudState ->
        Triple(pendingSummary, feedback, cloudState)
    }

    private val baseUiState = combine(preferencesUiState, restoreUiState) { preferences, restore ->
        SettingsUiState(
            themeMode = preferences.themeMode,
            workoutPreferences = preferences.workoutPreferences,
            telemetryCollectionEnabled = preferences.telemetryCollectionEnabled,
            includeTelemetryInBackup = preferences.includeTelemetryInBackup,
            pendingRestore = restore.first,
            feedbackMessage = restore.second.first,
            isError = restore.second.second,
            cloudBackup = restore.third
        )
    }

    private val healthConnectUiStateFlow: Flow<HealthConnectSettingsUiState> = combine(
        healthAvailabilityFlow,
        healthPermissionsFlow,
        healthHistoryAvailableFlow,
        preferencesRepository.healthConnectLastSyncEpochMs,
        healthIsSyncingFlow
    ) { availability, permissions, historyAvailable, lastSync, isSyncing ->
        HealthConnectSettingsUiState(
            availability = availability,
            permissions = permissions,
            historyFeatureAvailable = historyAvailable,
            lastSyncEpochMs = lastSync,
            isSyncing = isSyncing
        )
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        baseUiState,
        bodyRemindersFlow,
        preferencesRepository.gamificationEnabled,
        healthConnectUiStateFlow,
        combine(pendingSamsungImportFlow, isImportingSamsungFlow) { p, loading -> p to loading }
    ) { state, bodyReminders, gamificationEnabled, healthConnect, samsung ->
        state.copy(
            bodyMeasurementReminders = bodyReminders,
            gamificationEnabled = gamificationEnabled,
            healthConnect = healthConnect,
            pendingSamsungImport = samsung.first,
            isImportingSamsungHealth = samsung.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun selectThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
            usageTelemetry.record(UsageEventType.THEME_CHANGED)
        }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setKeepScreenOn(enabled)
        }
    }

    fun setHapticFeedbackEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setHapticFeedbackEnabled(enabled)
        }
    }

    fun setAutoStartRestTimer(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoStartRestTimer(enabled)
        }
    }

    fun setRestTimerVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setRestTimerVibrationEnabled(enabled)
        }
    }

    fun setWorkoutNotificationControlEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setWorkoutNotificationControlEnabled(enabled)
        }
    }

    fun setGamificationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setGamificationEnabled(enabled)
            usageTelemetry.record(UsageEventType.GAMIFICATION_TOGGLED)
        }
    }

    fun setTelemetryCollectionEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setTelemetryCollectionEnabled(enabled)
        }
    }

    fun setIncludeTelemetryInBackup(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setIncludeTelemetryInBackup(enabled)
        }
    }

    suspend fun exportUsageTelemetryCsv(): String = UsageTelemetryExport.toCsv(usageTelemetry.getAll())

    suspend fun exportUsageTelemetryJson(): String {
        val nowInstant = currentTimeProvider?.nowInstant() ?: java.time.Instant.ofEpochMilli(
            usageTelemetry.getAll().maxOfOrNull { it.occurredAtEpochMs } ?: 0L
        )
        return UsageTelemetryExport.toJsonV2(
            events = usageTelemetry.getAll(),
            nowInstant = nowInstant,
            zoneId = java.time.ZoneId.systemDefault()
        )
    }

    fun clearUsageTelemetry() {
        viewModelScope.launch {
            usageTelemetry.clearAll()
            feedbackState.value = string(
                R.string.settings_telemetry_clear_success,
                "Histórico de telemetria limpo." // i18n-ignore: JVM test fallback when appContext is null
            ) to false
        }
    }

    fun reportTelemetryExportCompleted(formatLabel: String, success: Boolean, errorMessage: String? = null) {
        feedbackState.value = if (success) {
            string(
                R.string.settings_telemetry_export_success,
                "Telemetria exportada em $formatLabel com sucesso.",
                formatLabel
            ) to false
        } else {
            (errorMessage ?: string(
                R.string.settings_telemetry_export_error_generic,
                "Não foi possível salvar a exportação de telemetria." // i18n-ignore: JVM test fallback when appContext is null
            )) to true
        }
    }

    fun refreshHealthConnectStatus() {
        val gateway = healthConnectGateway ?: return
        viewModelScope.launch {
            val availability = gateway.getAvailability()
            healthAvailabilityFlow.value = availability
            if (availability == HealthConnectAvailability.AVAILABLE) {
                healthHistoryAvailableFlow.value = gateway.isHistoryFeatureAvailable()
                healthPermissionsFlow.value = gateway.getGrantedPermissions()
            } else {
                healthHistoryAvailableFlow.value = false
                healthPermissionsFlow.value = HealthPermissionsState()
            }
        }
    }

    suspend fun getHealthConnectRequiredPermissions(): Set<String> =
        healthConnectGateway?.getRequiredPermissions(includeHistoryIfAvailable = true).orEmpty()

    fun onHealthPermissionsResult() {
        refreshHealthConnectStatus()
        viewModelScope.launch {
            val granted = healthConnectGateway?.getGrantedPermissions()
            if (granted?.hasAnyDataPermission == true) {
                syncHealthConnectNow()
            }
        }
    }

    fun syncHealthConnectNow() {
        runHealthSync(forceFullBackfill = false)
    }

    fun reimportHealthConnectHistory() {
        runHealthSync(forceFullBackfill = true)
    }

    private fun runHealthSync(forceFullBackfill: Boolean) {
        val manager = healthSyncManager ?: return
        if (healthIsSyncingFlow.value) return
        viewModelScope.launch {
            healthIsSyncingFlow.value = true
            try {
                val result = manager.syncIfNeeded(force = true, forceFullBackfill = forceFullBackfill)
                val ctx = localizedContext()
                feedbackState.value = if (ctx != null) {
                    HealthSyncFeedbackFormatter.format(ctx, result)
                } else {
                    HealthSyncFeedbackFormatter.format(result, activeLocale())
                }
                refreshHealthConnectStatus()
            } finally {
                healthIsSyncingFlow.value = false
            }
        }
    }

    fun openHealthConnectApp() {
        val opened = healthConnectGateway?.openHealthConnectSettingsOrStore() ?: false
        if (!opened) {
            feedbackState.value = string(
                R.string.health_open_hc_error,
                "Não foi possível abrir o Health Connect neste aparelho." // i18n-ignore: JVM test fallback when appContext is null
            ) to true
        }
    }

    fun prepareSamsungHealthDocument(context: Context, uri: Uri) {
        val importer = samsungHealthImportManager ?: return
        if (isImportingSamsungFlow.value) return
        val appContext = context.applicationContext
        viewModelScope.launch {
            isImportingSamsungFlow.value = true
            try {
                val preview = importer.prepareFromDocumentUri(appContext, uri)
                if (preview.parsedData.isEmpty) {
                    feedbackState.value = string(
                        R.string.samsung_import_file_empty,
                        "Nenhum dado compatível do Samsung Health foi encontrado neste arquivo." // i18n-ignore: JVM test fallback when appContext is null
                    ) to true
                } else {
                    pendingSamsungImportFlow.value = preview
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                feedbackState.value = (e.message ?: string(
                    R.string.samsung_import_read_file_error,
                    "Erro ao ler export do Samsung Health."
                )) to true
            } finally {
                isImportingSamsungFlow.value = false
            }
        }
    }

    fun prepareSamsungHealthFolder(context: Context, treeUri: Uri) {
        val importer = samsungHealthImportManager ?: return
        if (isImportingSamsungFlow.value) return
        val appContext = context.applicationContext
        viewModelScope.launch {
            isImportingSamsungFlow.value = true
            try {
                val preview = importer.prepareFromDocumentTree(appContext, treeUri)
                if (preview.parsedData.isEmpty) {
                    feedbackState.value = string(
                        R.string.samsung_import_folder_empty,
                        "Nenhum CSV compatível do Samsung Health foi encontrado nesta pasta." // i18n-ignore: JVM test fallback when appContext is null
                    ) to true
                } else {
                    pendingSamsungImportFlow.value = preview
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                feedbackState.value = (e.message ?: string(
                    R.string.samsung_import_read_folder_error,
                    "Erro ao ler pasta do Samsung Health."
                )) to true
            } finally {
                isImportingSamsungFlow.value = false
            }
        }
    }

    fun confirmSamsungHealthImport(selection: SamsungHealthDomainSelection) {
        val importer = samsungHealthImportManager ?: return
        val preview = pendingSamsungImportFlow.value ?: return
        if (isImportingSamsungFlow.value) return
        viewModelScope.launch {
            isImportingSamsungFlow.value = true
            try {
                val result = importer.commitImport(preview, selection)
                pendingSamsungImportFlow.value = null
                usageTelemetry.record(UsageEventType.SAMSUNG_HEALTH_IMPORTED)
                feedbackState.value = formatSamsungHealthImportSummary(localizedContext(), result) to false
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                val err = e.message ?: string(R.string.settings_short_error, "erro")
                feedbackState.value = string(
                    R.string.samsung_import_commit_error,
                    "Erro ao importar Samsung Health: $err",
                    err
                ) to true
            } finally {
                isImportingSamsungFlow.value = false
            }
        }
    }

    fun dismissSamsungHealthImport() {
        pendingSamsungImportFlow.value = null
    }

    fun openCloudConfigDialog() {
        cloudTransientState.update {
            it.copy(
                showConfigDialog = true,
                isTestingConnection = false,
                configDialogError = null
            )
        }
    }

    fun dismissCloudConfigDialog() {
        cloudConfigJob?.cancel()
        cloudConfigJob = null
        cloudTransientState.update {
            it.copy(
                showConfigDialog = false,
                isTestingConnection = false,
                configDialogError = null
            )
        }
    }

    fun testAndSaveCloudConfig(
        accountId: String,
        bucketName: String,
        accessKeyId: String,
        secretAccessKey: String,
        keyPrefix: String
    ) {
        val store = r2CredentialsStore ?: return
        val client = cloudBackupClient ?: return
        cloudConfigJob?.cancel()
        cloudConfigJob = viewModelScope.launch {
            cloudTransientState.update {
                it.copy(isTestingConnection = true, configDialogError = null)
            }
            try {
                val resolvedSecretKey = if (secretAccessKey.isBlank()) {
                    store.getConfig()?.secretAccessKey.orEmpty()
                } else {
                    secretAccessKey
                }
                val config = R2Config(
                    accountId = accountId,
                    bucketName = bucketName,
                    accessKeyId = accessKeyId,
                    secretAccessKey = resolvedSecretKey,
                    keyPrefix = keyPrefix
                ).validated()

                client.testConnection(config)
                store.saveConfig(config)
                cloudBackupScheduler.syncPeriodicSchedule()
                usageTelemetry.record(UsageEventType.R2_CONFIGURED)

                cloudTransientState.update {
                    it.copy(
                        showConfigDialog = false,
                        isTestingConnection = false,
                        configDialogError = null
                    )
                }
                feedbackState.value = string(
                    R.string.settings_cloud_connected_feedback,
                    "Cloudflare R2 conectado com sucesso."
                ) to false
            } catch (e: CancellationException) {
                throw e
            } catch (e: CloudBackupException) {
                cloudTransientState.update {
                    it.copy(
                        isTestingConnection = false,
                        configDialogError = e.message
                    )
                }
            } catch (e: Exception) {
                cloudTransientState.update {
                    it.copy(
                        isTestingConnection = false,
                        configDialogError = e.message ?: string(
                            R.string.settings_cloud_validate_error,
                            "Não foi possível validar a conexão." // i18n-ignore: JVM test fallback when appContext is null
                        )
                    )
                }
            }
        }
    }

    fun disconnectCloudBackup() {
        val store = r2CredentialsStore ?: return
        cloudConfigJob?.cancel()
        cloudConfigJob = null
        manualBackupJob?.cancel()
        manualBackupJob = null
        cloudRestoreListJob?.cancel()
        cloudRestoreListJob = null
        cloudRestoreDownloadJob?.cancel()
        cloudRestoreDownloadJob = null
        viewModelScope.launch {
            store.clearConfig()
            cloudBackupPreferencesStore?.clearStatus()
            cloudBackupScheduler.cancelAll()
            cloudTransientState.update {
                it.copy(
                    showConfigDialog = false,
                    isTestingConnection = false,
                    configDialogError = null
                )
            }
            feedbackState.value = string(
                R.string.settings_cloud_disconnected_feedback,
                "Cloudflare R2 desconectado."
            ) to false
        }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        val prefs = cloudBackupPreferencesStore ?: return
        viewModelScope.launch {
            prefs.setAutoBackupEnabled(enabled)
            cloudBackupScheduler.syncPeriodicSchedule()
        }
    }

    fun setWifiOnly(wifiOnly: Boolean) {
        val prefs = cloudBackupPreferencesStore ?: return
        viewModelScope.launch {
            prefs.setWifiOnly(wifiOnly)
            cloudBackupScheduler.syncPeriodicSchedule()
        }
    }

    fun setRetentionCount(count: Int) {
        val prefs = cloudBackupPreferencesStore ?: return
        viewModelScope.launch {
            prefs.setRetentionCount(count)
        }
    }

    fun triggerManualCloudBackup() {
        val manager = cloudBackupManager ?: return
        if (manualBackupJob?.isActive == true || manager.isSyncing.value) return
        manualBackupJob = viewModelScope.launch {
            try {
                manager.uploadBackupNow()
                usageTelemetry.record(UsageEventType.R2_MANUAL_BACKUP_TRIGGERED)
                feedbackState.value = string(
                    R.string.settings_cloud_uploaded_feedback,
                    "Backup enviado para o Cloudflare R2."
                ) to false
            } catch (e: CancellationException) {
                throw e
            } catch (e: CloudBackupException) {
                feedbackState.value = e.message to true
            } catch (e: Exception) {
                val err = e.message ?: string(R.string.settings_short_error, "erro")
                feedbackState.value = string(
                    R.string.settings_cloud_upload_error,
                    "Falha no backup em nuvem: $err",
                    err
                ) to true
            }
        }
    }

    fun openCloudRestoreDialog() {
        val manager = cloudBackupManager ?: return
        cloudRestoreListJob?.cancel()
        cloudRestoreListJob = viewModelScope.launch {
            cloudTransientState.update {
                it.copy(
                    showRestoreListDialog = true,
                    isLoadingRemoteBackups = true,
                    remoteBackupsError = null,
                    remoteBackups = emptyList(),
                    isDownloadingRestore = false
                )
            }
            try {
                val items = manager.listRemoteBackups()
                cloudTransientState.update {
                    it.copy(
                        isLoadingRemoteBackups = false,
                        remoteBackups = items
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: CloudBackupException) {
                cloudTransientState.update {
                    it.copy(
                        isLoadingRemoteBackups = false,
                        remoteBackupsError = e.message
                    )
                }
            } catch (e: Exception) {
                cloudTransientState.update {
                    it.copy(
                        isLoadingRemoteBackups = false,
                        remoteBackupsError = e.message ?: string(
                            R.string.settings_cloud_list_error,
                            "Não foi possível listar os backups." // i18n-ignore: JVM test fallback when appContext is null
                        )
                    )
                }
            }
        }
    }

    fun dismissCloudRestoreDialog() {
        cloudRestoreListJob?.cancel()
        cloudRestoreListJob = null
        cloudRestoreDownloadJob?.cancel()
        cloudRestoreDownloadJob = null
        cloudTransientState.update {
            it.copy(
                showRestoreListDialog = false,
                isLoadingRemoteBackups = false,
                remoteBackupsError = null,
                isDownloadingRestore = false
            )
        }
    }

    fun selectRemoteBackupForRestore(remoteKey: String) {
        val manager = cloudBackupManager ?: return
        if (cloudRestoreDownloadJob?.isActive == true) return
        cloudRestoreDownloadJob = viewModelScope.launch {
            backupRepository.discardPreparedRestore(activePreparedBackup)
            activePreparedBackup = null
            activePreparedIsFromCloud = false
            pendingRestoreSummary.value = null
            cloudTransientState.update {
                it.copy(isDownloadingRestore = true, remoteBackupsError = null)
            }
            try {
                val prepared = manager.prepareCloudRestore(remoteKey)
                activePreparedBackup = prepared
                activePreparedIsFromCloud = true
                pendingRestoreSummary.value = prepared.summary
                cloudTransientState.update {
                    it.copy(
                        showRestoreListDialog = false,
                        isDownloadingRestore = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupValidationException) {
                cloudTransientState.update {
                    it.copy(
                        isDownloadingRestore = false,
                        remoteBackupsError = e.message ?: string(
                            R.string.settings_backup_invalid,
                            "Arquivo de backup inválido." // i18n-ignore: JVM test fallback when appContext is null
                        )
                    )
                }
            } catch (e: CloudBackupException) {
                cloudTransientState.update {
                    it.copy(
                        isDownloadingRestore = false,
                        remoteBackupsError = e.message
                    )
                }
            } catch (e: Exception) {
                val err = e.message ?: string(R.string.settings_short_error, "erro")
                cloudTransientState.update {
                    it.copy(
                        isDownloadingRestore = false,
                        remoteBackupsError = string(
                            R.string.settings_cloud_download_error,
                            "Erro ao baixar backup: $err",
                            err
                        )
                    )
                }
            }
        }
    }

    suspend fun exportBackupToZip(outputStream: OutputStream) {
        backupRepository.exportToZip(outputStream)
        usageTelemetry.record(UsageEventType.BACKUP_EXPORTED)
    }

    fun reportExportCompleted(success: Boolean, errorMessage: String? = null) {
        feedbackState.value = if (success) {
            string(
                R.string.settings_backup_export_success,
                "Backup ZIP exportado com sucesso."
            ) to false
        } else {
            (errorMessage ?: string(
                R.string.settings_backup_export_error_generic,
                "Não foi possível salvar o arquivo de backup." // i18n-ignore: JVM test fallback when appContext is null
            )) to true
        }
    }

    fun prepareRestore(inputStream: InputStream) {
        viewModelScope.launch {
            backupRepository.discardPreparedRestore(activePreparedBackup)
            activePreparedBackup = null
            activePreparedIsFromCloud = false
            pendingRestoreSummary.value = null
            try {
                val prepared = backupRepository.prepareRestore(inputStream)
                activePreparedBackup = prepared
                activePreparedIsFromCloud = false
                pendingRestoreSummary.value = prepared.summary
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: BackupValidationException) {
                feedbackState.value = (e.message ?: string(
                    R.string.settings_backup_invalid,
                    "Arquivo de backup inválido." // i18n-ignore: JVM test fallback when appContext is null
                )) to true
            } catch (e: Exception) {
                val err = e.message ?: string(R.string.settings_short_error, "erro")
                feedbackState.value = string(
                    R.string.settings_backup_prepare_error,
                    "Não foi possível ler o backup: $err", // i18n-ignore: JVM test fallback when appContext is null
                    err
                ) to true
            }
        }
    }

    fun confirmRestore() {
        val prepared = activePreparedBackup ?: return
        val fromCloud = activePreparedIsFromCloud
        activePreparedBackup = null
        activePreparedIsFromCloud = false
        pendingRestoreSummary.value = null
        viewModelScope.launch {
            try {
                backupRepository.confirmRestore(prepared)
                usageTelemetry.record(UsageEventType.BACKUP_RESTORED)
                if (fromCloud) {
                    usageTelemetry.record(UsageEventType.R2_RESTORE_COMPLETED)
                }
                feedbackState.value = string(
                    R.string.settings_backup_restore_success,
                    "Backup restaurado com sucesso."
                ) to false
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: BackupValidationException) {
                feedbackState.value = (e.message ?: string(
                    R.string.settings_backup_restore_validation_error,
                    "Falha na validação do backup." // i18n-ignore: JVM test fallback when appContext is null
                )) to true
            } catch (e: Exception) {
                val err = e.message ?: string(R.string.settings_unknown_error, "erro desconhecido")
                feedbackState.value = string(
                    R.string.settings_backup_restore_error,
                    "Erro ao restaurar backup: $err",
                    err
                ) to true
            }
        }
    }

    fun cancelRestore() {
        val toDiscard = activePreparedBackup
        activePreparedBackup = null
        activePreparedIsFromCloud = false
        pendingRestoreSummary.value = null
        backupRepository.discardPreparedRestore(toDiscard)
    }

    fun suggestedBackupFileName(): String =
        "gym-slut-backup-${(currentDateProvider ?: SystemCurrentDateProvider()).today()}.zip"

    fun suggestedTelemetryCsvFileName(): String = "gym-slut-usage-telemetry.csv"

    fun suggestedTelemetryJsonFileName(): String = "gym-slut-usage-telemetry.json"

    fun clearFeedback() {
        feedbackState.value = null to false
    }

    override fun onCleared() {
        super.onCleared()
        val toDiscard = activePreparedBackup
        activePreparedBackup = null
        if (toDiscard != null) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                backupRepository.discardPreparedRestore(toDiscard)
            }
        }
    }
}
