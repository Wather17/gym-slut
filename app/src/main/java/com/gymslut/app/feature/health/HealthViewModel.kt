package com.gymslut.app.feature.health

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.R
import com.gymslut.app.core.health.HealthConnectAvailability
import com.gymslut.app.core.health.HealthConnectGateway
import com.gymslut.app.core.health.HealthInsightsCalculator
import com.gymslut.app.core.health.HealthInsightsSnapshot
import com.gymslut.app.core.health.HealthPermissionsState
import com.gymslut.app.core.health.HealthSyncManager
import com.gymslut.app.core.health.HealthSyncResult
import com.gymslut.app.core.health.HealthWindowSummary
import com.gymslut.app.core.health.HydrationAggregationResolver
import com.gymslut.app.core.locale.AppLocaleHelper
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.core.telemetry.NoOpUsageTelemetry
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.core.telemetry.UsageTelemetry
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import com.gymslut.app.data.local.entity.HydrationEntryEntity
import com.gymslut.app.data.local.entity.HydrationEntrySource
import com.gymslut.app.data.local.entity.MealCheckInEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.repository.BodyWeightRepository
import com.gymslut.app.data.repository.HealthMetricRepository
import com.gymslut.app.data.repository.HydrationEntryRepository
import com.gymslut.app.data.repository.MealPlanRepository
import com.gymslut.app.data.repository.SamsungHealthDomainSelection
import com.gymslut.app.data.repository.SamsungHealthImportManager
import com.gymslut.app.data.repository.SamsungHealthImportPreview
import com.gymslut.app.data.repository.SamsungHealthImportResult
import com.gymslut.app.data.repository.SessionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject

enum class HealthWindowOption(val days: Int, val label: String) {
    DAYS_7(7, "7d"),
    DAYS_14(14, "14d"),
    DAYS_28(28, "28d")
}

data class HealthUiState(
    val isLoading: Boolean = true,
    val selectedWindow: HealthWindowOption = HealthWindowOption.DAYS_7,
    val availability: HealthConnectAvailability = HealthConnectAvailability.NOT_SUPPORTED,
    val permissions: HealthPermissionsState = HealthPermissionsState(),
    val lastSyncEpochMs: Long? = null,
    val isSyncing: Boolean = false,
    val feedbackMessage: String? = null,
    val insights: HealthInsightsSnapshot? = null,
    val hasAnyMetrics: Boolean = false,
    val zoneId: ZoneId = ZoneId.systemDefault(),
    val todayHydrationEntries: List<HydrationEntryEntity> = emptyList(),
    val todayHydrationSource: HydrationEntrySource? = null,
    val todayHydrationTotalMl: Int? = null,
    val todayEpochDay: Long = 0L,
    val defaultTimeText: String = "12:00",
    val pendingSamsungImport: SamsungHealthImportPreview? = null,
    val isImportingSamsungHealth: Boolean = false
) {
    val activeWindowSummary: HealthWindowSummary?
        get() = insights?.let {
            when (selectedWindow) {
                HealthWindowOption.DAYS_7 -> it.last7Days
                HealthWindowOption.DAYS_14 -> it.last14Days
                HealthWindowOption.DAYS_28 -> it.last28Days
            }
        }
}

private data class HealthConnectionMeta(
    val availability: HealthConnectAvailability = HealthConnectAvailability.NOT_SUPPORTED,
    val permissions: HealthPermissionsState = HealthPermissionsState(),
    val lastSyncEpochMs: Long? = null,
    val isSyncing: Boolean = false,
    val feedbackMessage: String? = null
)

private data class HealthSourceData(
    val metrics: List<DailyHealthMetricEntity>,
    val checkIns: List<MealCheckInEntity>,
    val sessions: List<WorkoutSessionEntity>,
    val weights: List<BodyWeightEntity>,
    val todayHydrationEntries: List<HydrationEntryEntity>
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HealthViewModel internal constructor(
    healthMetricRepository: HealthMetricRepository,
    mealPlanRepository: MealPlanRepository,
    sessionRepository: SessionRepository,
    bodyWeightRepository: BodyWeightRepository,
    private val preferencesRepository: PreferencesRepository,
    private val healthConnectGateway: HealthConnectGateway,
    private val healthSyncManager: HealthSyncManager,
    private val currentDateProvider: CurrentDateProvider,
    private val usageTelemetry: UsageTelemetry = NoOpUsageTelemetry,
    private val hydrationEntryRepository: HydrationEntryRepository? = null,
    private val currentTimeProvider: CurrentTimeProvider? = null,
    private val samsungHealthImportManager: SamsungHealthImportManager? = null,
    private val appContext: Context? = null
) : ViewModel() {

    @Inject
    constructor(
        @ApplicationContext appContext: Context,
        healthMetricRepository: HealthMetricRepository,
        mealPlanRepository: MealPlanRepository,
        sessionRepository: SessionRepository,
        bodyWeightRepository: BodyWeightRepository,
        preferencesRepository: PreferencesRepository,
        healthConnectGateway: HealthConnectGateway,
        healthSyncManager: HealthSyncManager,
        currentDateProvider: CurrentDateProvider,
        usageTelemetry: UsageTelemetry = NoOpUsageTelemetry,
        hydrationEntryRepository: HydrationEntryRepository? = null,
        currentTimeProvider: CurrentTimeProvider? = null,
        samsungHealthImportManager: SamsungHealthImportManager? = null
    ) : this(
        healthMetricRepository = healthMetricRepository,
        mealPlanRepository = mealPlanRepository,
        sessionRepository = sessionRepository,
        bodyWeightRepository = bodyWeightRepository,
        preferencesRepository = preferencesRepository,
        healthConnectGateway = healthConnectGateway,
        healthSyncManager = healthSyncManager,
        currentDateProvider = currentDateProvider,
        usageTelemetry = usageTelemetry,
        hydrationEntryRepository = hydrationEntryRepository,
        currentTimeProvider = currentTimeProvider,
        samsungHealthImportManager = samsungHealthImportManager,
        appContext = appContext as Context?
    )

    private fun localizedContext(): Context? = appContext?.let(AppLocaleHelper::localizedContext)

    private fun activeLocale(): Locale =
        if (appContext != null) AppLocaleHelper.activeLocale(appContext) else AppLocaleHelper.PT_BR

    private fun string(@StringRes resId: Int, fallback: String, vararg args: Any): String {
        val ctx = localizedContext()
        return if (ctx != null) ctx.getString(resId, *args) else fallback
    }

    private val zoneId: ZoneId = ZoneId.systemDefault()
    private val todayFlow = MutableStateFlow<LocalDate>(currentDateProvider.today())
    private val selectedWindowFlow = MutableStateFlow(HealthWindowOption.DAYS_7)
    private val availabilityFlow = MutableStateFlow(HealthConnectAvailability.NOT_SUPPORTED)
    private val permissionsFlow = MutableStateFlow(HealthPermissionsState())
    private val isSyncingFlow = MutableStateFlow(false)
    private val feedbackFlow = MutableStateFlow<String?>(null)
    private val pendingSamsungImportFlow = MutableStateFlow<SamsungHealthImportPreview?>(null)
    private val isImportingSamsungFlow = MutableStateFlow(false)

    private val todayHydrationEntriesFlow = todayFlow.flatMapLatest { today ->
        hydrationEntryRepository?.observeByDate(today.toEpochDay()) ?: flowOf(emptyList())
    }

    private val sourceDataFlow = combine(
        healthMetricRepository.observeAll(),
        mealPlanRepository.observeAllMealCheckIns(),
        sessionRepository.observeCompletedSessions(),
        bodyWeightRepository.observeWeights(),
        todayHydrationEntriesFlow
    ) { metrics, checkIns, sessions, weights, todayEntries ->
        HealthSourceData(metrics, checkIns, sessions, weights, todayEntries)
    }

    private val connectionMetaFlow = combine(
        availabilityFlow,
        permissionsFlow,
        preferencesRepository.healthConnectLastSyncEpochMs,
        isSyncingFlow,
        feedbackFlow
    ) { availability, permissions, lastSync, isSyncing, feedback ->
        HealthConnectionMeta(availability, permissions, lastSync, isSyncing, feedback)
    }

    val uiState: StateFlow<HealthUiState> = combine(
        sourceDataFlow,
        connectionMetaFlow,
        selectedWindowFlow,
        todayFlow,
        combine(pendingSamsungImportFlow, isImportingSamsungFlow) { p, loading -> p to loading }
    ) { source, meta, window, today, samsung ->
        val insights = if (source.metrics.isNotEmpty()) {
            HealthInsightsCalculator.calculate(
                metrics = source.metrics,
                mealCheckIns = source.checkIns,
                workoutSessions = source.sessions,
                bodyWeights = source.weights,
                today = today,
                zoneId = zoneId,
                locale = activeLocale()
            )
        } else {
            null
        }
        val todayMetric = source.metrics.firstOrNull { it.dateEpochDay == today.toEpochDay() }
        val resolvedTodayHydration = HydrationAggregationResolver.resolve(
            entries = source.todayHydrationEntries,
            fallbackHealthConnectMl = todayMetric?.hydrationMl
        )
        val nowInstant = currentTimeProvider?.nowInstant()
            ?: today.atTime(12, 0).atZone(zoneId).toInstant()
        HealthUiState(
            isLoading = false,
            selectedWindow = window,
            availability = meta.availability,
            permissions = meta.permissions,
            lastSyncEpochMs = meta.lastSyncEpochMs,
            isSyncing = meta.isSyncing,
            feedbackMessage = meta.feedbackMessage,
            insights = insights,
            hasAnyMetrics = source.metrics.isNotEmpty(),
            zoneId = zoneId,
            todayHydrationEntries = source.todayHydrationEntries,
            todayHydrationSource = resolvedTodayHydration.dominantSource,
            todayHydrationTotalMl = resolvedTodayHydration.volumeMl,
            todayEpochDay = today.toEpochDay(),
            defaultTimeText = HealthFormatters.formatTime(nowInstant.toEpochMilli(), zoneId),
            pendingSamsungImport = samsung.first,
            isImportingSamsungHealth = samsung.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HealthUiState(isLoading = true, zoneId = zoneId)
    )

    init {
        refreshStatus()
    }

    fun selectWindow(option: HealthWindowOption) {
        if (selectedWindowFlow.value != option) {
            selectedWindowFlow.value = option
            viewModelScope.launch {
                usageTelemetry.record(UsageEventType.HEALTH_WINDOW_CHANGED)
            }
        }
    }

    fun refreshDate() {
        val latest = currentDateProvider.today()
        if (todayFlow.value != latest) {
            todayFlow.value = latest
        }
    }

    fun refreshStatus() {
        viewModelScope.launch {
            availabilityFlow.value = healthConnectGateway.getAvailability()
            permissionsFlow.value = if (availabilityFlow.value == HealthConnectAvailability.AVAILABLE) {
                healthConnectGateway.getGrantedPermissions()
            } else {
                HealthPermissionsState()
            }
        }
    }

    fun syncIfConnectedOnResume() {
        if (isSyncingFlow.value) return
        viewModelScope.launch {
            val availability = healthConnectGateway.getAvailability()
            availabilityFlow.value = availability
            if (availability != HealthConnectAvailability.AVAILABLE) {
                permissionsFlow.value = HealthPermissionsState()
                return@launch
            }
            val permissions = healthConnectGateway.getGrantedPermissions()
            permissionsFlow.value = permissions
            if (!permissions.hasAnyDataPermission) return@launch

            isSyncingFlow.value = true
            try {
                when (val result = healthSyncManager.syncIfNeeded(force = false)) {
                    is HealthSyncResult.Success,
                    is HealthSyncResult.PartialSuccess -> {
                        usageTelemetry.record(UsageEventType.HEALTH_SYNC_COMPLETED)
                    }
                    HealthSyncResult.MissingPermissions,
                    is HealthSyncResult.Unavailable -> refreshStatus()
                    is HealthSyncResult.Empty,
                    is HealthSyncResult.SkippedThrottled,
                    is HealthSyncResult.Error -> Unit
                }
            } finally {
                isSyncingFlow.value = false
            }
        }
    }

    fun syncNow() {
        if (isSyncingFlow.value) return
        viewModelScope.launch {
            isSyncingFlow.value = true
            try {
                val result = healthSyncManager.syncIfNeeded(force = true)
                if (result is HealthSyncResult.Success || result is HealthSyncResult.PartialSuccess) {
                    usageTelemetry.record(UsageEventType.HEALTH_SYNC_COMPLETED)
                }
                val ctx = localizedContext()
                feedbackFlow.value = if (ctx != null) {
                    HealthSyncFeedbackFormatter.format(ctx, result).first
                } else {
                    HealthSyncFeedbackFormatter.format(result, activeLocale()).first
                }
                refreshStatus()
            } finally {
                isSyncingFlow.value = false
            }
        }
    }

    fun addQuickHydration(volumeMl: Int) {
        val repo = hydrationEntryRepository ?: return
        if (volumeMl !in HydrationEntrySource.MIN_VOLUME_ML..HydrationEntrySource.MAX_VOLUME_ML) {
            feedbackFlow.value = string(
                R.string.health_hydration_volume_range_feedback,
                "Informe um volume entre 1 e 30.000 mL."
            )
            return
        }
        viewModelScope.launch {
            val today = currentDateProvider.today()
            val nowMs = currentEpochMsFor(today)
            try {
                repo.addManualLog(
                    dateEpochDay = today.toEpochDay(),
                    volumeMl = volumeMl,
                    recordedAtEpochMs = nowMs,
                    createdAtEpochMs = nowMs
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: IllegalArgumentException) {
                feedbackFlow.value = string(
                    R.string.health_hydration_volume_range_feedback,
                    "Informe um volume entre 1 e 30.000 mL."
                )
                return@launch
            }
            usageTelemetry.record(UsageEventType.HYDRATION_QUICK_ADDED)
            val formatted = HealthFormatters.formatHydrationMl(volumeMl, activeLocale())
            feedbackFlow.value = string(
                R.string.health_hydration_added_plus,
                "+$formatted registrados.",
                formatted
            )
        }
    }

    fun addCustomHydration(volumeMl: Int, timeText: String?) {
        val repo = hydrationEntryRepository ?: return
        if (volumeMl !in HydrationEntrySource.MIN_VOLUME_ML..HydrationEntrySource.MAX_VOLUME_ML) {
            feedbackFlow.value = string(
                R.string.health_hydration_volume_range_feedback,
                "Informe um volume entre 1 e 30.000 mL."
            )
            return
        }
        val today = currentDateProvider.today()
        val nowMs = currentEpochMsFor(today)
        val recordedAtMs = timeText?.trim()?.takeIf { it.isNotEmpty() }?.let { raw ->
            val parsedTime = runCatching { LocalTime.parse(raw) }.getOrNull()
            if (parsedTime == null) {
                feedbackFlow.value = string(
                    R.string.health_hydration_invalid_time_feedback,
                    "Horário inválido. Use o formato HH:mm." // i18n-ignore: JVM test fallback when appContext is null
                )
                return
            }
            today.atTime(parsedTime).atZone(zoneId).toInstant().toEpochMilli()
        }
        viewModelScope.launch {
            repo.addManualLog(
                dateEpochDay = today.toEpochDay(),
                volumeMl = volumeMl,
                recordedAtEpochMs = recordedAtMs,
                createdAtEpochMs = nowMs
            )
            usageTelemetry.record(UsageEventType.HYDRATION_CUSTOM_ADDED)
            val formatted = HealthFormatters.formatHydrationMl(volumeMl, activeLocale())
            feedbackFlow.value = string(
                R.string.health_hydration_added,
                "$formatted registrados.",
                formatted
            )
        }
    }

    fun setDailyTotalHydration(volumeMl: Int) {
        val repo = hydrationEntryRepository ?: return
        if (volumeMl !in HydrationEntrySource.MIN_VOLUME_ML..HydrationEntrySource.MAX_VOLUME_ML) {
            feedbackFlow.value = string(
                R.string.health_hydration_total_range_feedback,
                "Informe um total entre 1 e 30.000 mL."
            )
            return
        }
        viewModelScope.launch {
            val today = currentDateProvider.today()
            val nowMs = currentEpochMsFor(today)
            repo.setManualDailyTotal(
                dateEpochDay = today.toEpochDay(),
                volumeMl = volumeMl,
                createdAtEpochMs = nowMs
            )
            usageTelemetry.record(UsageEventType.HYDRATION_DAILY_SET)
            val formatted = HealthFormatters.formatHydrationMl(volumeMl, activeLocale())
            feedbackFlow.value = string(
                R.string.health_hydration_total_saved,
                "Total do dia fechado em $formatted.",
                formatted
            )
        }
    }

    fun deleteHydrationEntry(entryId: Long) {
        val repo = hydrationEntryRepository ?: return
        viewModelScope.launch {
            val nowMs = currentEpochMsFor(currentDateProvider.today())
            val removed = repo.deleteManualEntry(entryId, nowMs)
            feedbackFlow.value = if (removed) {
                string(R.string.health_hydration_deleted, "Registro de hidratação removido.") // i18n-ignore: JVM test fallback when appContext is null
            } else {
                string(
                    R.string.health_hydration_delete_imported_error,
                    "Registros importados não podem ser excluídos manualmente." // i18n-ignore: JVM test fallback when appContext is null
                )
            }
        }
    }

    private fun currentEpochMsFor(today: LocalDate): Long =
        currentTimeProvider?.nowEpochMs()
            ?: today.atTime(12, 0).atZone(zoneId).toInstant().toEpochMilli()

    fun openHealthConnect() {
        val opened = healthConnectGateway.openHealthConnectSettingsOrStore()
        if (!opened) {
            feedbackFlow.value = string(
                R.string.health_open_hc_error,
                "Não foi possível abrir o Health Connect neste aparelho." // i18n-ignore: JVM test fallback when appContext is null
            )
        }
    }

    fun clearFeedback() {
        feedbackFlow.value = null
    }

    fun prepareSamsungHealthDocument(context: Context, uri: Uri) {
        val importer = samsungHealthImportManager ?: return
        if (isImportingSamsungFlow.value) return
        viewModelScope.launch {
            isImportingSamsungFlow.value = true
            try {
                val preview = importer.prepareFromDocumentUri(context, uri)
                if (preview.parsedData.isEmpty) {
                    feedbackFlow.value = string(
                        R.string.samsung_import_file_empty,
                        "Nenhum dado compatível do Samsung Health foi encontrado neste arquivo." // i18n-ignore: JVM test fallback when appContext is null
                    )
                } else {
                    pendingSamsungImportFlow.value = preview
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                feedbackFlow.value = e.message ?: string(
                    R.string.samsung_import_read_file_error,
                    "Erro ao ler export do Samsung Health."
                )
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
                feedbackFlow.value = formatSamsungHealthImportSummary(localizedContext(), result)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                val err = e.message ?: string(R.string.settings_short_error, "erro")
                feedbackFlow.value = string(
                    R.string.samsung_import_commit_error,
                    "Erro ao importar Samsung Health: $err",
                    err
                )
            } finally {
                isImportingSamsungFlow.value = false
            }
        }
    }

    fun dismissSamsungHealthImport() {
        pendingSamsungImportFlow.value = null
    }
}

internal fun formatSamsungHealthImportSummary(
    context: Context?,
    result: SamsungHealthImportResult
): String {
    if (context == null) return result.formatSummaryPtBr()
    val res = context.resources
    val parts = buildList {
        if (result.hydrationDaysImported > 0) {
            add(
                context.getString(
                    R.string.samsung_import_summary_hydration,
                    result.hydrationDaysImported,
                    result.hydrationEntriesImported
                )
            )
        }
        if (result.sleepDaysImported > 0) {
            add(context.getString(R.string.samsung_import_summary_sleep, result.sleepDaysImported))
        }
        if (result.sleepQualityDaysImported > 0) {
            add(
                context.getString(
                    R.string.samsung_import_summary_sleep_quality,
                    result.sleepQualityDaysImported
                )
            )
        }
        if (result.stepsDaysImported > 0) {
            add(context.getString(R.string.samsung_import_summary_steps, result.stepsDaysImported))
        }
        if (result.activityDaysImported > 0) {
            add(
                context.getString(
                    R.string.samsung_import_summary_activity,
                    result.activityDaysImported
                )
            )
        }
        if (result.heartRateDaysImported > 0) {
            add(
                context.getString(
                    R.string.samsung_import_summary_heart_rate,
                    result.heartRateDaysImported
                )
            )
        }
    }
    return buildString {
        if (parts.isEmpty()) {
            append(context.getString(R.string.samsung_import_summary_empty))
        } else {
            append(context.getString(R.string.samsung_import_summary_prefix, parts.joinToString(", ")))
        }
        if (result.manualHydrationDaysReplaced > 0) {
            append(
                res.getQuantityString(
                    R.plurals.samsung_import_summary_replaced,
                    result.manualHydrationDaysReplaced,
                    result.manualHydrationDaysReplaced
                )
            )
        }
        if (result.skippedRows > 0) {
            append(
                res.getQuantityString(
                    R.plurals.samsung_import_summary_skipped,
                    result.skippedRows,
                    result.skippedRows
                )
            )
        }
    }
}
