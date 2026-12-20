package com.gymslut.app.core.health

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Contrato abstrato para acesso somente leitura ao Android Health Connect.
 */
interface HealthConnectGateway {
    fun getAvailability(): HealthConnectAvailability
    fun isHistoryFeatureAvailable(): Boolean
    suspend fun getGrantedPermissions(): HealthPermissionsState
    suspend fun getRequiredPermissions(includeHistoryIfAvailable: Boolean = true): Set<String>
    suspend fun readSleepSessions(startInstant: Instant, endInstant: Instant): List<RawSleepSession>
    suspend fun readDailySteps(
        startDate: LocalDate,
        endDateInclusive: LocalDate,
        zoneId: ZoneId
    ): Map<Long, Int>

    suspend fun readDailyHydrationMl(
        startDate: LocalDate,
        endDateInclusive: LocalDate,
        zoneId: ZoneId
    ): Map<Long, Int>

    fun openHealthConnectSettingsOrStore(): Boolean
}
