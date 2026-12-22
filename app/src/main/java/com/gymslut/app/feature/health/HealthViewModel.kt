package com.gymslut.app.feature.health

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.core.health.HealthConnectAvailability
import com.gymslut.app.core.health.HealthConnectGateway
import com.gymslut.app.core.health.HealthInsightsCalculator
import com.gymslut.app.core.health.HealthInsightsSnapshot
import com.gymslut.app.core.health.HealthPermissionsState
import com.gymslut.app.core.health.HealthSyncManager
import com.gymslut.app.core.health.HealthSyncResult
import com.gymslut.app.core.health.HealthWindowSummary
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.telemetry.NoOpUsageTelemetry
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.core.telemetry.UsageTelemetry
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import com.gymslut.app.data.local.entity.MealCheckInEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.repository.BodyWeightRepository
import com.gymslut.app.data.repository.HealthMetricRepository
import com.gymslut.app.data.repository.MealPlanRepository
import com.gymslut.app.data.repository.SessionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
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
    val zoneId: ZoneId = ZoneId.systemDefault()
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
    val weights: List<BodyWeightEntity>
)

@HiltViewModel
class HealthViewModel @Inject constructor(
    healthMetricRepository: HealthMetricRepository,
    mealPlanRepository: MealPlanRepository,
    sessionRepository: SessionRepository,
    bodyWeightRepository: BodyWeightRepository,
    private val preferencesRepository: PreferencesRepository,
    private val healthConnectGateway: HealthConnectGateway,
    private val healthSyncManager: HealthSyncManager,
    private val currentDateProvider: CurrentDateProvider,
    private val usageTelemetry: UsageTelemetry = NoOpUsageTelemetry
) : ViewModel() {

    private val zoneId: ZoneId = ZoneId.systemDefault()
    private val todayFlow = MutableStateFlow<LocalDate>(currentDateProvider.today())
    private val selectedWindowFlow = MutableStateFlow(HealthWindowOption.DAYS_7)
    private val availabilityFlow = MutableStateFlow(HealthConnectAvailability.NOT_SUPPORTED)
    private val permissionsFlow = MutableStateFlow(HealthPermissionsState())
    private val isSyncingFlow = MutableStateFlow(false)
    private val feedbackFlow = MutableStateFlow<String?>(null)

    private val sourceDataFlow = combine(
        healthMetricRepository.observeAll(),
        mealPlanRepository.observeAllMealCheckIns(),
        sessionRepository.observeCompletedSessions(),
        bodyWeightRepository.observeWeights()
    ) { metrics, checkIns, sessions, weights ->
        HealthSourceData(metrics, checkIns, sessions, weights)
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
        todayFlow
    ) { source, meta, window, today ->
        val insights = if (source.metrics.isNotEmpty()) {
            HealthInsightsCalculator.calculate(
                metrics = source.metrics,
                mealCheckIns = source.checkIns,
                workoutSessions = source.sessions,
                bodyWeights = source.weights,
                today = today,
                zoneId = zoneId
            )
        } else {
            null
        }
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
            zoneId = zoneId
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
        selectedWindowFlow.value = option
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

    fun syncNow() {
        if (isSyncingFlow.value) return
        viewModelScope.launch {
            isSyncingFlow.value = true
            try {
                when (val result = healthSyncManager.syncIfNeeded(force = true)) {
                    is HealthSyncResult.Success -> {
                        usageTelemetry.record(UsageEventType.HEALTH_SYNC_COMPLETED)
                        feedbackFlow.value = if (result.syncedDaysCount > 0) {
                            "Sincronizado (${result.syncedDaysCount} dias atualizados)."
                        } else {
                            "Sincronização concluída — sem novos registros."
                        }
                    }
                    is HealthSyncResult.PartialSuccess -> {
                        usageTelemetry.record(UsageEventType.HEALTH_SYNC_COMPLETED)
                        feedbackFlow.value =
                            "Sincronização parcial (${result.syncedDaysCount} dias atualizados; " +
                                "falha em ${result.failedDomains.size} domínio(s))."
                    }
                    is HealthSyncResult.Empty -> {
                        feedbackFlow.value =
                            "Health Connect consultado — nenhum registro encontrado nos últimos ${result.windowDays} dias."
                    }
                    is HealthSyncResult.SkippedThrottled -> {
                        feedbackFlow.value = "Aguarde alguns minutos antes de sincronizar novamente."
                    }
                    HealthSyncResult.MissingPermissions -> {
                        feedbackFlow.value = "Autorize ao menos uma permissão no Health Connect."
                    }
                    is HealthSyncResult.Unavailable -> {
                        feedbackFlow.value = when (result.availability) {
                            HealthConnectAvailability.NOT_INSTALLED ->
                                "Health Connect não está instalado neste dispositivo."
                            else -> "Health Connect não está suportado neste dispositivo."
                        }
                    }
                    is HealthSyncResult.Error -> {
                        feedbackFlow.value = "Erro ao sincronizar: ${result.message}"
                    }
                }
                refreshStatus()
            } finally {
                isSyncingFlow.value = false
            }
        }
    }

    fun openHealthConnect() {
        val opened = healthConnectGateway.openHealthConnectSettingsOrStore()
        if (!opened) {
            feedbackFlow.value = "Não foi possível abrir o Health Connect neste aparelho."
        }
    }

    fun clearFeedback() {
        feedbackFlow.value = null
    }
}
