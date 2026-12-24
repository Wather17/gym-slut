package com.gymslut.app.debugtools

import com.gymslut.app.core.health.AndroidHealthConnectGateway
import com.gymslut.app.core.health.HealthConnectAvailability
import com.gymslut.app.core.health.HealthConnectGateway
import com.gymslut.app.core.health.HealthPermissionsState
import com.gymslut.app.core.health.RawSleepSession
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Wrapper exclusivo da variante Debug sobre [AndroidHealthConnectGateway] que permite
 * simular estados de permissão negada (`NO_PERMISSION`) e indisponibilidade (`UNAVAILABLE`)
 * sem alterar a variante `release`.
 */
@Singleton
class DebugHealthConnectGateway @Inject constructor(
    private val realGateway: AndroidHealthConnectGateway,
    private val overrideStore: DebugHealthOverrideStore
) : HealthConnectGateway {

    override fun getAvailability(): HealthConnectAvailability = when (overrideStore.mode.value) {
        DebugHealthSimulationMode.NO_PERMISSION -> HealthConnectAvailability.AVAILABLE
        DebugHealthSimulationMode.UNAVAILABLE -> HealthConnectAvailability.NOT_INSTALLED
        DebugHealthSimulationMode.REAL,
        DebugHealthSimulationMode.STALE -> realGateway.getAvailability()
    }

    override fun isHistoryFeatureAvailable(): Boolean = when (overrideStore.mode.value) {
        DebugHealthSimulationMode.UNAVAILABLE -> false
        DebugHealthSimulationMode.REAL,
        DebugHealthSimulationMode.NO_PERMISSION,
        DebugHealthSimulationMode.STALE -> realGateway.isHistoryFeatureAvailable()
    }

    override suspend fun getGrantedPermissions(): HealthPermissionsState = when (overrideStore.mode.value) {
        DebugHealthSimulationMode.NO_PERMISSION,
        DebugHealthSimulationMode.UNAVAILABLE -> HealthPermissionsState()
        DebugHealthSimulationMode.REAL,
        DebugHealthSimulationMode.STALE -> realGateway.getGrantedPermissions()
    }

    override suspend fun getRequiredPermissions(includeHistoryIfAvailable: Boolean): Set<String> =
        realGateway.getRequiredPermissions(includeHistoryIfAvailable)

    override suspend fun readSleepSessions(startInstant: Instant, endInstant: Instant): List<RawSleepSession> =
        when (overrideStore.mode.value) {
            DebugHealthSimulationMode.NO_PERMISSION,
            DebugHealthSimulationMode.UNAVAILABLE -> emptyList()
            DebugHealthSimulationMode.REAL,
            DebugHealthSimulationMode.STALE -> realGateway.readSleepSessions(startInstant, endInstant)
        }

    override suspend fun readDailySteps(
        startDate: LocalDate,
        endDateInclusive: LocalDate,
        zoneId: ZoneId
    ): Map<Long, Int> = when (overrideStore.mode.value) {
        DebugHealthSimulationMode.NO_PERMISSION,
        DebugHealthSimulationMode.UNAVAILABLE -> emptyMap()
        DebugHealthSimulationMode.REAL,
        DebugHealthSimulationMode.STALE -> realGateway.readDailySteps(startDate, endDateInclusive, zoneId)
    }

    override suspend fun readDailyHydrationMl(
        startDate: LocalDate,
        endDateInclusive: LocalDate,
        zoneId: ZoneId
    ): Map<Long, Int> = when (overrideStore.mode.value) {
        DebugHealthSimulationMode.NO_PERMISSION,
        DebugHealthSimulationMode.UNAVAILABLE -> emptyMap()
        DebugHealthSimulationMode.REAL,
        DebugHealthSimulationMode.STALE -> realGateway.readDailyHydrationMl(startDate, endDateInclusive, zoneId)
    }

    override fun openHealthConnectSettingsOrStore(): Boolean =
        realGateway.openHealthConnectSettingsOrStore()
}
