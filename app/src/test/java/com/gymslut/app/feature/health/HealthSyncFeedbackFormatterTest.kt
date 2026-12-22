package com.gymslut.app.feature.health

import com.gymslut.app.core.health.HealthConnectAvailability
import com.gymslut.app.core.health.HealthPermissionType
import com.gymslut.app.core.health.HealthPermissionsState
import com.gymslut.app.core.health.HealthSyncDomainCounts
import com.gymslut.app.core.health.HealthSyncDomainError
import com.gymslut.app.core.health.HealthSyncResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthSyncFeedbackFormatterTest {

    @Test
    fun formatsSuccessFullAndPartialByMissingRecords() {
        val allGranted = HealthPermissionsState(sleepGranted = true, stepsGranted = true, hydrationGranted = true)
        val (fullMsg, fullErr) = HealthSyncFeedbackFormatter.format(
            HealthSyncResult.Success(
                syncedDaysCount = 14,
                windowDays = 14,
                syncedAtEpochMs = 1_000L,
                permissions = allGranted,
                domainCounts = HealthSyncDomainCounts(sleepDays = 10, stepsDays = 14, hydrationDays = 8)
            )
        )
        assertFalse(fullErr)
        assertEquals("Sincronizado (14 dias: Sono, Passos e Hidratação).", fullMsg)

        val (partialDataMsg, partialDataErr) = HealthSyncFeedbackFormatter.format(
            HealthSyncResult.Success(
                syncedDaysCount = 14,
                windowDays = 14,
                syncedAtEpochMs = 1_000L,
                permissions = allGranted,
                domainCounts = HealthSyncDomainCounts(sleepDays = 0, stepsDays = 14, hydrationDays = 0)
            )
        )
        assertFalse(partialDataErr)
        assertTrue(partialDataMsg.contains("Passos"))
        assertTrue(partialDataMsg.contains("sem registros de Sono e Hidratação"))
    }

    @Test
    fun formatsPartialSuccessEmptyThrottledMissingUnavailableAndError() {
        val allGranted = HealthPermissionsState(sleepGranted = true, stepsGranted = true)
        val (partialMsg, partialErr) = HealthSyncFeedbackFormatter.format(
            HealthSyncResult.PartialSuccess(
                syncedDaysCount = 7,
                windowDays = 14,
                syncedAtEpochMs = 1_000L,
                permissions = allGranted,
                domainCounts = HealthSyncDomainCounts(stepsDays = 7),
                failedDomains = listOf(HealthSyncDomainError(HealthPermissionType.SLEEP, "IllegalStateException"))
            )
        )
        assertFalse(partialErr)
        assertEquals("Sincronização parcial (7 dias: Passos; falha ao ler Sono).", partialMsg)

        val (emptyMsg, emptyErr) = HealthSyncFeedbackFormatter.format(
            HealthSyncResult.Empty(windowDays = 180, checkedAtEpochMs = 1_000L, permissions = allGranted)
        )
        assertFalse(emptyErr)
        assertTrue(emptyMsg.contains("180 dias"))
        assertTrue(emptyMsg.contains("Samsung Health"))

        val (throttledMsg, throttledErr) = HealthSyncFeedbackFormatter.format(
            HealthSyncResult.SkippedThrottled(lastSyncEpochMs = 1_000L, nextAllowedSyncEpochMs = 901_000L)
        )
        assertFalse(throttledErr)
        assertTrue(throttledMsg.contains("Aguarde"))

        assertTrue(HealthSyncFeedbackFormatter.format(HealthSyncResult.MissingPermissions).second)
        assertTrue(
            HealthSyncFeedbackFormatter.format(
                HealthSyncResult.Unavailable(HealthConnectAvailability.NOT_INSTALLED)
            ).second
        )
        val (errMsg, isErr) = HealthSyncFeedbackFormatter.format(HealthSyncResult.Error("boom"))
        assertTrue(isErr)
        assertTrue(errMsg.contains("boom"))

        assertEquals(
            "SLEEP:IllegalStateException",
            HealthSyncFeedbackFormatter.formatFailures(
                listOf(HealthSyncDomainError(HealthPermissionType.SLEEP, "IllegalStateException"))
            )
        )
        assertEquals("nenhuma", HealthSyncFeedbackFormatter.formatFailures(emptyList()))
    }
}
