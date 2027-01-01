package com.gymslut.app.core.health

import android.util.Log
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import com.gymslut.app.data.repository.HealthMetricRepository
import com.gymslut.app.data.repository.HydrationEntryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Orquestra a sincronização foreground (somente leitura) do Health Connect para o Room local.
 *
 * Garantias:
 * - Serialização via [Mutex].
 * - Backfill inicial (`180d` com `READ_HEALTH_DATA_HISTORY`, `30d` sem ela) controlado por
 *   `healthConnectInitialBackfillCompleted`, desacoplado do throttle de 15 minutos.
 * - Sincronizações vazias não marcam backfill como concluído e não ativam throttle quando o Room está vazio.
 * - Isolamento de falhas por domínio (Sono, Passos e Hidratação) preservando dados válidos e colunas existentes.
 * - Diagnóstico técnico em memória e logs estritamente sem PII.
 */
@Singleton
class HealthSyncManager internal constructor(
    private val gateway: HealthConnectGateway,
    private val healthMetricRepository: HealthMetricRepository,
    private val preferencesRepository: PreferencesRepository,
    private val currentDateProvider: CurrentDateProvider,
    private val currentTimeProvider: CurrentTimeProvider,
    private val zoneIdProvider: () -> ZoneId,
    private val logger: (String) -> Unit = defaultLogger,
    private val hydrationEntryRepository: HydrationEntryRepository? = null
) {

    @Inject
    constructor(
        gateway: HealthConnectGateway,
        healthMetricRepository: HealthMetricRepository,
        preferencesRepository: PreferencesRepository,
        currentDateProvider: CurrentDateProvider,
        currentTimeProvider: CurrentTimeProvider,
        hydrationEntryRepository: HydrationEntryRepository
    ) : this(
        gateway = gateway,
        healthMetricRepository = healthMetricRepository,
        preferencesRepository = preferencesRepository,
        currentDateProvider = currentDateProvider,
        currentTimeProvider = currentTimeProvider,
        zoneIdProvider = { ZoneId.systemDefault() },
        logger = defaultLogger,
        hydrationEntryRepository = hydrationEntryRepository
    )

    private val syncMutex = Mutex()
    private val _lastSyncDiagnostics = MutableStateFlow<HealthSyncDiagnostics?>(null)
    val lastSyncDiagnostics: StateFlow<HealthSyncDiagnostics?> = _lastSyncDiagnostics.asStateFlow()

    fun clearDiagnostics() {
        _lastSyncDiagnostics.value = null
    }

    suspend fun syncIfNeeded(
        force: Boolean = false,
        forceFullBackfill: Boolean = false
    ): HealthSyncResult = syncMutex.withLock {
        val nowInstant = currentTimeProvider.nowInstant()
        val nowEpochMs = nowInstant.toEpochMilli()

        val availability = gateway.getAvailability()
        if (availability != HealthConnectAvailability.AVAILABLE) {
            recordDiagnostics(
                HealthSyncDiagnostics(timestampEpochMs = nowEpochMs, outcome = OUTCOME_UNAVAILABLE)
            )
            logSafe("sync outcome=$OUTCOME_UNAVAILABLE availability=$availability")
            return@withLock HealthSyncResult.Unavailable(availability)
        }

        val permissions = gateway.getGrantedPermissions()
        if (!permissions.hasAnyDataPermission) {
            recordDiagnostics(
                HealthSyncDiagnostics(timestampEpochMs = nowEpochMs, outcome = OUTCOME_MISSING_PERMISSIONS)
            )
            logSafe("sync outcome=$OUTCOME_MISSING_PERMISSIONS")
            return@withLock HealthSyncResult.MissingPermissions
        }

        val lastSyncEpochMs = preferencesRepository.healthConnectLastSyncEpochMs.first()
        val initialBackfillCompleted = preferencesRepository.healthConnectInitialBackfillCompleted.first()
        val hasLocalMetrics = healthMetricRepository.observeLatest().first() != null

        if (!force && lastSyncEpochMs != null && hasLocalMetrics) {
            val elapsedMs = nowEpochMs - lastSyncEpochMs
            if (elapsedMs in 0L until THROTTLE_WINDOW_MS) {
                recordDiagnostics(
                    HealthSyncDiagnostics(timestampEpochMs = nowEpochMs, outcome = OUTCOME_SKIPPED_THROTTLED)
                )
                logSafe("sync outcome=$OUTCOME_SKIPPED_THROTTLED elapsedMs=$elapsedMs")
                return@withLock HealthSyncResult.SkippedThrottled(
                    lastSyncEpochMs = lastSyncEpochMs,
                    nextAllowedSyncEpochMs = lastSyncEpochMs + THROTTLE_WINDOW_MS
                )
            }
        }

        val zoneId = zoneIdProvider()
        val today = currentDateProvider.today()
        val canReadHistory = permissions.historyGranted && gateway.isHistoryFeatureAvailable()
        val isFullBackfill = forceFullBackfill || !initialBackfillCompleted

        val windowDays = when {
            isFullBackfill && canReadHistory -> FULL_HISTORY_WINDOW_DAYS
            isFullBackfill -> DEFAULT_WINDOW_DAYS
            else -> INCREMENTAL_WINDOW_DAYS
        }

        val startDate = today.minusDays((windowDays - 1).toLong())
        val endDateInclusive = today
        val dayRange = startDate.toEpochDay()..endDateInclusive.toEpochDay()

        val failedDomains = mutableListOf<HealthSyncDomainError>()
        var firstCause: Throwable? = null

        val sleepByDay: Map<Long, NormalizedSleepDay> = if (permissions.sleepGranted) {
            try {
                // Inclui margem de 1 dia antes de startDate para capturar noites que cruzaram a meia-noite,
                // mas respeita estritamente o limite de 30 dias do Health Connect quando não há permissão histórica.
                val requestedStartInstant = startDate.minusDays(1).atStartOfDay(zoneId).toInstant()
                val thirtyDayFloor = nowInstant.minusSeconds(MAX_NO_HISTORY_SECONDS)
                val sleepStartInstant = if (canReadHistory || !requestedStartInstant.isBefore(thirtyDayFloor)) {
                    requestedStartInstant
                } else {
                    thirtyDayFloor
                }
                val endInstant = maxOf(
                    nowInstant,
                    endDateInclusive.plusDays(1).atStartOfDay(zoneId).toInstant()
                )
                val sessions = gateway.readSleepSessions(sleepStartInstant, endInstant)
                HealthSleepNormalizer.normalize(sessions, zoneId)
                    .filterKeys { day -> day in dayRange }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                if (firstCause == null) firstCause = t
                failedDomains += HealthSyncDomainError(
                    domain = HealthPermissionType.SLEEP,
                    errorClass = t::class.java.simpleName.ifBlank { "Throwable" },
                    message = t.message
                )
                emptyMap()
            }
        } else {
            emptyMap()
        }

        val stepsByDay: Map<Long, Int> = if (permissions.stepsGranted) {
            try {
                gateway.readDailySteps(startDate, endDateInclusive, zoneId)
                    .filterKeys { day -> day in dayRange }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                if (firstCause == null) firstCause = t
                failedDomains += HealthSyncDomainError(
                    domain = HealthPermissionType.STEPS,
                    errorClass = t::class.java.simpleName.ifBlank { "Throwable" },
                    message = t.message
                )
                emptyMap()
            }
        } else {
            emptyMap()
        }

        val hydrationByDay: Map<Long, Int> = if (permissions.hydrationGranted) {
            try {
                gateway.readDailyHydrationMl(startDate, endDateInclusive, zoneId)
                    .filterKeys { day -> day in dayRange }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                if (firstCause == null) firstCause = t
                failedDomains += HealthSyncDomainError(
                    domain = HealthPermissionType.HYDRATION,
                    errorClass = t::class.java.simpleName.ifBlank { "Throwable" },
                    message = t.message
                )
                emptyMap()
            }
        } else {
            emptyMap()
        }

        val domainCounts = HealthSyncDomainCounts(
            sleepDays = sleepByDay.size,
            stepsDays = stepsByDay.size,
            hydrationDays = hydrationByDay.size
        )

        val grantedCount = permissions.grantedDataPermissions.size
        if (failedDomains.size >= grantedCount) {
            val message = failedDomains.firstOrNull()?.message
                ?: "Falha ao sincronizar com o Health Connect."
            recordDiagnostics(
                HealthSyncDiagnostics(
                    timestampEpochMs = nowEpochMs,
                    outcome = OUTCOME_ERROR,
                    windowDays = windowDays,
                    isFullBackfill = isFullBackfill,
                    syncedDaysCount = 0,
                    domainCounts = domainCounts,
                    failedDomains = failedDomains
                )
            )
            logSafe(
                "sync outcome=$OUTCOME_ERROR windowDays=$windowDays fullBackfill=$isFullBackfill " +
                    "failures=${formatFailuresForLog(failedDomains)}"
            )
            return@withLock HealthSyncResult.Error(
                message = message,
                cause = firstCause,
                failedDomains = failedDomains
            )
        }

        val failedDomainTypes = failedDomains.map { it.domain }.toSet()
        val sleepSucceeded = permissions.sleepGranted && HealthPermissionType.SLEEP !in failedDomainTypes
        val stepsSucceeded = permissions.stepsGranted && HealthPermissionType.STEPS !in failedDomainTypes
        val hydrationSucceeded = permissions.hydrationGranted && HealthPermissionType.HYDRATION !in failedDomainTypes

        val existingByDay = healthMetricRepository
            .getRange(startDate.toEpochDay(), endDateInclusive.toEpochDay())
            .associateBy { it.dateEpochDay }

        val touchedDays = buildSet {
            if (sleepSucceeded) addAll(sleepByDay.keys)
            if (stepsSucceeded) addAll(stepsByDay.keys)
            if (hydrationSucceeded) addAll(hydrationByDay.keys)
        }

        var hydrationLookupFailed = false
        val hydrationEntriesByDay = if (hydrationSucceeded && hydrationByDay.isNotEmpty() && hydrationEntryRepository != null) {
            try {
                hydrationEntryRepository.getByDates(hydrationByDay.keys.toList())
                    .groupBy { it.dateEpochDay }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                hydrationLookupFailed = true
                emptyMap()
            }
        } else {
            emptyMap()
        }

        val mergedEntities = touchedDays
            .sorted()
            .map { day ->
                val existing = existingByDay[day]
                val sleep = if (sleepSucceeded) sleepByDay[day] else null
                val steps = if (stepsSucceeded) stepsByDay[day] else null
                val hydration = if (hydrationSucceeded && !hydrationLookupFailed) hydrationByDay[day] else null
                val hasHigherPriorityHydration = hydrationEntriesByDay[day]
                    ?.let { HydrationAggregationResolver.hasHigherPrioritySourceThanHealthConnect(it) } == true
                val sleepChanged = sleepSucceeded && sleep != null && (
                    sleep.sleepStartEpochMs != existing?.sleepStartEpochMs ||
                        sleep.sleepEndEpochMs != existing?.sleepEndEpochMs ||
                        sleep.sleepDurationMinutes != existing?.sleepDurationMinutes
                    )

                DailyHealthMetricEntity(
                    dateEpochDay = day,
                    sleepDurationMinutes = if (sleepSucceeded && sleep != null) {
                        sleep.sleepDurationMinutes
                    } else {
                        existing?.sleepDurationMinutes
                    },
                    sleepStartEpochMs = if (sleepSucceeded && sleep != null) {
                        sleep.sleepStartEpochMs
                    } else {
                        existing?.sleepStartEpochMs
                    },
                    sleepEndEpochMs = if (sleepSucceeded && sleep != null) {
                        sleep.sleepEndEpochMs
                    } else {
                        existing?.sleepEndEpochMs
                    },
                    sleepDeepMinutes = if (sleepSucceeded && sleep != null) {
                        sleep.sleepDeepMinutes
                    } else {
                        existing?.sleepDeepMinutes
                    },
                    sleepRemMinutes = if (sleepSucceeded && sleep != null) {
                        sleep.sleepRemMinutes
                    } else {
                        existing?.sleepRemMinutes
                    },
                    sleepLightMinutes = if (sleepSucceeded && sleep != null) {
                        sleep.sleepLightMinutes
                    } else {
                        existing?.sleepLightMinutes
                    },
                    sleepAwakeMinutes = if (sleepSucceeded && sleep != null) {
                        sleep.sleepAwakeMinutes
                    } else {
                        existing?.sleepAwakeMinutes
                    },
                    stepsCount = if (stepsSucceeded && steps != null) {
                        steps
                    } else {
                        existing?.stepsCount
                    },
                    hydrationMl = if (hydrationSucceeded && !hydrationLookupFailed && hydration != null && !hasHigherPriorityHydration) {
                        hydration
                    } else {
                        existing?.hydrationMl
                    },
                    syncedAtEpochMs = nowEpochMs,
                    sleepScore = if (sleepChanged) null else existing?.sleepScore,
                    sleepEfficiencyPercent = if (sleepChanged) null else existing?.sleepEfficiencyPercent,
                    activeCaloriesKcal = existing?.activeCaloriesKcal,
                    restCaloriesKcal = existing?.restCaloriesKcal,
                    exerciseCaloriesKcal = existing?.exerciseCaloriesKcal,
                    activeTimeMinutes = existing?.activeTimeMinutes,
                    exerciseTimeMinutes = existing?.exerciseTimeMinutes,
                    dynamicActiveTimeMinutes = existing?.dynamicActiveTimeMinutes,
                    floorsClimbed = existing?.floorsClimbed,
                    minHeartRateBpm = existing?.minHeartRateBpm,
                    avgHeartRateBpm = existing?.avgHeartRateBpm
                )
            }

        if (mergedEntities.isNotEmpty()) {
            try {
                healthMetricRepository.upsertAll(mergedEntities)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                recordDiagnostics(
                    HealthSyncDiagnostics(
                        timestampEpochMs = nowEpochMs,
                        outcome = OUTCOME_ERROR,
                        windowDays = windowDays,
                        isFullBackfill = isFullBackfill,
                        syncedDaysCount = 0,
                        domainCounts = domainCounts,
                        failedDomains = failedDomains
                    )
                )
                logSafe("sync outcome=$OUTCOME_ERROR persistError=${t::class.java.simpleName}")
                return@withLock HealthSyncResult.Error(
                    message = t.message ?: "Falha ao salvar métricas de saúde.",
                    cause = t,
                    failedDomains = failedDomains
                )
            }
        }

        if (failedDomains.isNotEmpty()) {
            if (mergedEntities.isNotEmpty()) {
                preferencesRepository.setHealthConnectLastSyncEpochMs(nowEpochMs)
            }
            recordDiagnostics(
                HealthSyncDiagnostics(
                    timestampEpochMs = nowEpochMs,
                    outcome = OUTCOME_PARTIAL_SUCCESS,
                    windowDays = windowDays,
                    isFullBackfill = isFullBackfill,
                    syncedDaysCount = mergedEntities.size,
                    domainCounts = domainCounts,
                    failedDomains = failedDomains
                )
            )
            logSafe(
                "sync outcome=$OUTCOME_PARTIAL_SUCCESS windowDays=$windowDays fullBackfill=$isFullBackfill " +
                    "days=${mergedEntities.size} sleep=${domainCounts.sleepDays} steps=${domainCounts.stepsDays} " +
                    "hydration=${domainCounts.hydrationDays} failures=${formatFailuresForLog(failedDomains)}"
            )
            return@withLock HealthSyncResult.PartialSuccess(
                syncedDaysCount = mergedEntities.size,
                windowDays = windowDays,
                syncedAtEpochMs = nowEpochMs,
                permissions = permissions,
                domainCounts = domainCounts,
                failedDomains = failedDomains
            )
        }

        if (mergedEntities.isEmpty()) {
            if (hasLocalMetrics) {
                preferencesRepository.setHealthConnectLastSyncEpochMs(nowEpochMs)
            }
            recordDiagnostics(
                HealthSyncDiagnostics(
                    timestampEpochMs = nowEpochMs,
                    outcome = OUTCOME_EMPTY,
                    windowDays = windowDays,
                    isFullBackfill = isFullBackfill,
                    syncedDaysCount = 0,
                    domainCounts = domainCounts
                )
            )
            logSafe(
                "sync outcome=$OUTCOME_EMPTY windowDays=$windowDays fullBackfill=$isFullBackfill " +
                    "hasLocalMetrics=$hasLocalMetrics"
            )
            return@withLock HealthSyncResult.Empty(
                windowDays = windowDays,
                checkedAtEpochMs = nowEpochMs,
                permissions = permissions
            )
        }

        preferencesRepository.setHealthConnectLastSyncEpochMs(nowEpochMs)
        preferencesRepository.setHealthConnectInitialBackfillCompleted(true)
        recordDiagnostics(
            HealthSyncDiagnostics(
                timestampEpochMs = nowEpochMs,
                outcome = OUTCOME_SUCCESS,
                windowDays = windowDays,
                isFullBackfill = isFullBackfill,
                syncedDaysCount = mergedEntities.size,
                domainCounts = domainCounts
            )
        )
        logSafe(
            "sync outcome=$OUTCOME_SUCCESS windowDays=$windowDays fullBackfill=$isFullBackfill " +
                "days=${mergedEntities.size} sleep=${domainCounts.sleepDays} steps=${domainCounts.stepsDays} " +
                "hydration=${domainCounts.hydrationDays}"
        )
        return@withLock HealthSyncResult.Success(
            syncedDaysCount = mergedEntities.size,
            windowDays = windowDays,
            syncedAtEpochMs = nowEpochMs,
            permissions = permissions,
            domainCounts = domainCounts
        )
    }

    private fun recordDiagnostics(diagnostics: HealthSyncDiagnostics) {
        _lastSyncDiagnostics.value = diagnostics
    }

    private fun logSafe(message: String) {
        runCatching { logger(message) }
    }

    private fun formatFailuresForLog(failedDomains: List<HealthSyncDomainError>): String =
        failedDomains.joinToString(",") { "${it.domain.name}:${it.errorClass}" }

    companion object {
        const val THROTTLE_WINDOW_MS: Long = 15 * 60_000L
        const val FULL_HISTORY_WINDOW_DAYS: Int = 180
        const val DEFAULT_WINDOW_DAYS: Int = 30
        const val INCREMENTAL_WINDOW_DAYS: Int = 14
        const val OUTCOME_SUCCESS = "SUCCESS"
        const val OUTCOME_PARTIAL_SUCCESS = "PARTIAL_SUCCESS"
        const val OUTCOME_EMPTY = "EMPTY"
        const val OUTCOME_SKIPPED_THROTTLED = "SKIPPED_THROTTLED"
        const val OUTCOME_MISSING_PERMISSIONS = "MISSING_PERMISSIONS"
        const val OUTCOME_UNAVAILABLE = "UNAVAILABLE"
        const val OUTCOME_ERROR = "ERROR"
        private const val LOG_TAG = "HealthSyncManager"
        private const val MAX_NO_HISTORY_SECONDS: Long = 30L * 24L * 60L * 60L - 60L
        private val defaultLogger: (String) -> Unit = { msg ->
            runCatching { Log.d(LOG_TAG, msg) }
        }
    }
}
