package com.gymslut.app.core.health

import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import com.gymslut.app.data.repository.HealthMetricRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Orquestra a sincronização foreground (somente leitura) do Health Connect para o Room local.
 *
 * Garantias:
 * - Serialização via [Mutex].
 * - Throttle de 15 minutos quando `force = false`.
 * - Suporte a permissões parciais sem sobrescrever colunas não concedidas com `null`.
 * - Janela inicial de 180 dias (com `READ_HEALTH_DATA_HISTORY`) ou 30 dias (sem ela).
 * - Janela deslizante incremental de 14 dias nas sincronizações subsequentes, preservando histórico anterior.
 */
@Singleton
class HealthSyncManager internal constructor(
    private val gateway: HealthConnectGateway,
    private val healthMetricRepository: HealthMetricRepository,
    private val preferencesRepository: PreferencesRepository,
    private val currentDateProvider: CurrentDateProvider,
    private val currentTimeProvider: CurrentTimeProvider,
    private val zoneIdProvider: () -> ZoneId
) {

    @Inject
    constructor(
        gateway: HealthConnectGateway,
        healthMetricRepository: HealthMetricRepository,
        preferencesRepository: PreferencesRepository,
        currentDateProvider: CurrentDateProvider,
        currentTimeProvider: CurrentTimeProvider
    ) : this(
        gateway = gateway,
        healthMetricRepository = healthMetricRepository,
        preferencesRepository = preferencesRepository,
        currentDateProvider = currentDateProvider,
        currentTimeProvider = currentTimeProvider,
        zoneIdProvider = { ZoneId.systemDefault() }
    )

    private val syncMutex = Mutex()

    suspend fun syncIfNeeded(force: Boolean = false): HealthSyncResult = syncMutex.withLock {
        val availability = gateway.getAvailability()
        if (availability != HealthConnectAvailability.AVAILABLE) {
            return@withLock HealthSyncResult.Unavailable(availability)
        }

        val permissions = gateway.getGrantedPermissions()
        if (!permissions.hasAnyDataPermission) {
            return@withLock HealthSyncResult.MissingPermissions
        }

        val nowInstant = currentTimeProvider.nowInstant()
        val nowEpochMs = nowInstant.toEpochMilli()
        val lastSyncEpochMs = preferencesRepository.healthConnectLastSyncEpochMs.first()

        if (!force && lastSyncEpochMs != null) {
            val elapsedMs = nowEpochMs - lastSyncEpochMs
            if (elapsedMs in 0L until THROTTLE_WINDOW_MS) {
                return@withLock HealthSyncResult.SkippedThrottled(
                    lastSyncEpochMs = lastSyncEpochMs,
                    nextAllowedSyncEpochMs = lastSyncEpochMs + THROTTLE_WINDOW_MS
                )
            }
        }

        val zoneId = zoneIdProvider()
        val today = currentDateProvider.today()
        val canReadHistory = permissions.historyGranted && gateway.isHistoryFeatureAvailable()

        val windowDays = when {
            lastSyncEpochMs != null -> INCREMENTAL_WINDOW_DAYS
            canReadHistory -> FULL_HISTORY_WINDOW_DAYS
            else -> DEFAULT_WINDOW_DAYS
        }

        val startDate = today.minusDays((windowDays - 1).toLong())
        val endDateInclusive = today

        try {
            val sleepByDay: Map<Long, NormalizedSleepDay> = if (permissions.sleepGranted) {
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
                    .filterKeys { day -> day in startDate.toEpochDay()..endDateInclusive.toEpochDay() }
            } else {
                emptyMap()
            }

            val stepsByDay: Map<Long, Int> = if (permissions.stepsGranted) {
                gateway.readDailySteps(startDate, endDateInclusive, zoneId)
                    .filterKeys { day -> day in startDate.toEpochDay()..endDateInclusive.toEpochDay() }
            } else {
                emptyMap()
            }

            val hydrationByDay: Map<Long, Int> = if (permissions.hydrationGranted) {
                gateway.readDailyHydrationMl(startDate, endDateInclusive, zoneId)
                    .filterKeys { day -> day in startDate.toEpochDay()..endDateInclusive.toEpochDay() }
            } else {
                emptyMap()
            }

            val existingByDay = healthMetricRepository
                .getRange(startDate.toEpochDay(), endDateInclusive.toEpochDay())
                .associateBy { it.dateEpochDay }

            val touchedDays = buildSet {
                addAll(sleepByDay.keys)
                addAll(stepsByDay.keys)
                addAll(hydrationByDay.keys)
            }

            val mergedEntities = touchedDays
                .sorted()
                .map { day ->
                    val existing = existingByDay[day]
                    val sleep = if (permissions.sleepGranted) sleepByDay[day] else null
                    val steps = if (permissions.stepsGranted) stepsByDay[day] else null
                    val hydration = if (permissions.hydrationGranted) hydrationByDay[day] else null

                    DailyHealthMetricEntity(
                        dateEpochDay = day,
                        sleepDurationMinutes = if (permissions.sleepGranted && sleep != null) {
                            sleep.sleepDurationMinutes
                        } else {
                            existing?.sleepDurationMinutes
                        },
                        sleepStartEpochMs = if (permissions.sleepGranted && sleep != null) {
                            sleep.sleepStartEpochMs
                        } else {
                            existing?.sleepStartEpochMs
                        },
                        sleepEndEpochMs = if (permissions.sleepGranted && sleep != null) {
                            sleep.sleepEndEpochMs
                        } else {
                            existing?.sleepEndEpochMs
                        },
                        sleepDeepMinutes = if (permissions.sleepGranted && sleep != null) {
                            sleep.sleepDeepMinutes
                        } else {
                            existing?.sleepDeepMinutes
                        },
                        sleepRemMinutes = if (permissions.sleepGranted && sleep != null) {
                            sleep.sleepRemMinutes
                        } else {
                            existing?.sleepRemMinutes
                        },
                        sleepLightMinutes = if (permissions.sleepGranted && sleep != null) {
                            sleep.sleepLightMinutes
                        } else {
                            existing?.sleepLightMinutes
                        },
                        sleepAwakeMinutes = if (permissions.sleepGranted && sleep != null) {
                            sleep.sleepAwakeMinutes
                        } else {
                            existing?.sleepAwakeMinutes
                        },
                        stepsCount = if (permissions.stepsGranted && steps != null) {
                            steps
                        } else {
                            existing?.stepsCount
                        },
                        hydrationMl = if (permissions.hydrationGranted && hydration != null) {
                            hydration
                        } else {
                            existing?.hydrationMl
                        },
                        syncedAtEpochMs = nowEpochMs
                    )
                }

            if (mergedEntities.isNotEmpty()) {
                healthMetricRepository.upsertAll(mergedEntities)
            }
            preferencesRepository.setHealthConnectLastSyncEpochMs(nowEpochMs)

            return@withLock HealthSyncResult.Success(
                syncedDaysCount = mergedEntities.size,
                windowDays = windowDays,
                syncedAtEpochMs = nowEpochMs,
                permissions = permissions
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            return@withLock HealthSyncResult.Error(
                message = t.message ?: "Falha ao sincronizar com o Health Connect.",
                cause = t
            )
        }
    }

    companion object {
        const val THROTTLE_WINDOW_MS: Long = 15 * 60_000L
        const val FULL_HISTORY_WINDOW_DAYS: Int = 180
        const val DEFAULT_WINDOW_DAYS: Int = 30
        const val INCREMENTAL_WINDOW_DAYS: Int = 14
        private const val MAX_NO_HISTORY_SECONDS: Long = 30L * 24L * 60L * 60L - 60L
    }
}
