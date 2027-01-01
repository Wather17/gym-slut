package com.gymslut.app.core.health

import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import com.gymslut.app.data.repository.HealthMetricRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class HealthSyncManagerTest {

    private val zoneId = ZoneId.of("America/Sao_Paulo")
    private val today = LocalDate.of(2026, 5, 20)
    private var nowInstant: Instant = today.atTime(10, 0).atZone(zoneId).toInstant()

    private class FakeGateway : HealthConnectGateway {
        var sdkAvailability = HealthConnectAvailability.AVAILABLE
        var historyFeatureAvailable = true
        var permissions = HealthPermissionsState(sleepGranted = true, stepsGranted = true, hydrationGranted = true)
        var sleepSessions: List<RawSleepSession> = emptyList()
        var stepsByDay: Map<Long, Int> = emptyMap()
        var hydrationByDay: Map<Long, Int> = emptyMap()
        var throwOnSleep: Throwable? = null
        var throwOnSteps: Throwable? = null
        var throwOnHydration: Throwable? = null
        var lastSleepRange: Pair<Instant, Instant>? = null
        var lastStepsRange: Pair<LocalDate, LocalDate>? = null
        var lastHydrationRange: Pair<LocalDate, LocalDate>? = null
        var stepsCallGate: CompletableDeferred<Unit>? = null
        var stepsCalls = 0

        override fun getAvailability() = sdkAvailability
        override fun isHistoryFeatureAvailable() = historyFeatureAvailable
        override suspend fun getGrantedPermissions() = permissions
        override suspend fun getRequiredPermissions(includeHistoryIfAvailable: Boolean) = emptySet<String>()

        override suspend fun readSleepSessions(startInstant: Instant, endInstant: Instant): List<RawSleepSession> {
            lastSleepRange = startInstant to endInstant
            throwOnSleep?.let { throw it }
            return sleepSessions
        }

        override suspend fun readDailySteps(
            startDate: LocalDate,
            endDateInclusive: LocalDate,
            zoneId: ZoneId
        ): Map<Long, Int> {
            stepsCalls++
            lastStepsRange = startDate to endDateInclusive
            stepsCallGate?.await()
            throwOnSteps?.let { throw it }
            return stepsByDay
        }

        override suspend fun readDailyHydrationMl(
            startDate: LocalDate,
            endDateInclusive: LocalDate,
            zoneId: ZoneId
        ): Map<Long, Int> {
            lastHydrationRange = startDate to endDateInclusive
            throwOnHydration?.let { throw it }
            return hydrationByDay
        }

        override fun openHealthConnectSettingsOrStore() = true
    }

    private class FakeHealthMetricRepository : HealthMetricRepository {
        val state = MutableStateFlow<Map<Long, DailyHealthMetricEntity>>(emptyMap())
        var throwOnUpsert: Throwable? = null

        override fun observeAll(): Flow<List<DailyHealthMetricEntity>> =
            state.map { it.values.sortedByDescending { e -> e.dateEpochDay } }

        override fun observeRange(startEpochDay: Long, endEpochDay: Long): Flow<List<DailyHealthMetricEntity>> =
            state.map { map ->
                map.values.filter { it.dateEpochDay in startEpochDay..endEpochDay }.sortedBy { it.dateEpochDay }
            }

        override fun observeLatest(): Flow<DailyHealthMetricEntity?> =
            state.map { it.values.maxByOrNull { e -> e.dateEpochDay } }

        override suspend fun getAll(): List<DailyHealthMetricEntity> =
            state.value.values.sortedBy { it.dateEpochDay }

        override suspend fun getRange(startEpochDay: Long, endEpochDay: Long): List<DailyHealthMetricEntity> =
            state.value.values.filter { it.dateEpochDay in startEpochDay..endEpochDay }.sortedBy { it.dateEpochDay }

        override suspend fun upsertAll(items: List<DailyHealthMetricEntity>) {
            throwOnUpsert?.let { throw it }
            val next = state.value.toMutableMap()
            items.forEach { next[it.dateEpochDay] = it }
            state.value = next
        }

        override suspend fun deleteAll() {
            state.value = emptyMap()
        }
    }

    private class FakePreferencesRepository : PreferencesRepository {
        val lastSync = MutableStateFlow<Long?>(null)
        val initialBackfillCompleted = MutableStateFlow(false)
        override val themeMode: Flow<ThemeMode> = MutableStateFlow(ThemeMode.DARK)
        override val workoutPreferences = MutableStateFlow(com.gymslut.app.core.preferences.WorkoutPreferences())
        override val healthConnectLastSyncEpochMs: Flow<Long?> = lastSync
        override val healthConnectInitialBackfillCompleted: Flow<Boolean> = initialBackfillCompleted
        override suspend fun setThemeMode(mode: ThemeMode) = Unit
        override suspend fun setKeepScreenOn(enabled: Boolean) = Unit
        override suspend fun setHapticFeedbackEnabled(enabled: Boolean) = Unit
        override suspend fun setAutoStartRestTimer(enabled: Boolean) = Unit
        override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) = Unit
        override suspend fun setHealthConnectLastSyncEpochMs(epochMs: Long?) {
            lastSync.value = epochMs
        }
        override suspend fun setHealthConnectInitialBackfillCompleted(completed: Boolean) {
            initialBackfillCompleted.value = completed
        }
    }

    private fun createManager(
        gateway: FakeGateway,
        repo: FakeHealthMetricRepository,
        prefs: FakePreferencesRepository,
        logs: MutableList<String> = mutableListOf()
    ) = HealthSyncManager(
        gateway = gateway,
        healthMetricRepository = repo,
        preferencesRepository = prefs,
        currentDateProvider = CurrentDateProvider { today },
        currentTimeProvider = object : CurrentTimeProvider {
            override fun nowInstant(): Instant = nowInstant
        },
        zoneIdProvider = { zoneId },
        logger = { logs += it }
    )

    @Test
    fun sync_returnsUnavailableOrMissingPermissions() = runTest {
        val gateway = FakeGateway()
        val repo = FakeHealthMetricRepository()
        val prefs = FakePreferencesRepository()
        val manager = createManager(gateway, repo, prefs)

        gateway.sdkAvailability = HealthConnectAvailability.NOT_INSTALLED
        val unavailable = manager.syncIfNeeded()
        assertEquals(HealthSyncResult.Unavailable(HealthConnectAvailability.NOT_INSTALLED), unavailable)
        assertEquals(HealthSyncManager.OUTCOME_UNAVAILABLE, manager.lastSyncDiagnostics.value?.outcome)

        gateway.sdkAvailability = HealthConnectAvailability.AVAILABLE
        gateway.permissions = HealthPermissionsState()
        assertEquals(HealthSyncResult.MissingPermissions, manager.syncIfNeeded())
        assertEquals(HealthSyncManager.OUTCOME_MISSING_PERMISSIONS, manager.lastSyncDiagnostics.value?.outcome)
    }

    @Test
    fun firstSync_uses30DaysWithoutHistoryAnd180DaysWithHistory() = runTest {
        val gateway = FakeGateway()
        val repo = FakeHealthMetricRepository()
        val prefs = FakePreferencesRepository()
        val manager = createManager(gateway, repo, prefs)

        gateway.stepsByDay = mapOf(today.toEpochDay() to 7500)
        gateway.permissions = HealthPermissionsState(sleepGranted = true, stepsGranted = true, hydrationGranted = true, historyGranted = false)
        val res30 = manager.syncIfNeeded(force = true) as HealthSyncResult.Success
        assertEquals(30, res30.windowDays)
        assertEquals(today.minusDays(29) to today, gateway.lastStepsRange)
        assertEquals(today.minusDays(29) to today, gateway.lastHydrationRange)
        assertTrue(prefs.initialBackfillCompleted.value)
        // Janela de sono não pode ultrapassar 30 dias quando sem permissão histórica
        val sleepStart = gateway.lastSleepRange!!.first
        assertTrue(!sleepStart.isBefore(nowInstant.minus(30, ChronoUnit.DAYS)))

        // Reset backfill para simular primeira sync com permissão histórica
        prefs.lastSync.value = null
        prefs.initialBackfillCompleted.value = false
        gateway.permissions = gateway.permissions.copy(historyGranted = true)
        val res180 = manager.syncIfNeeded(force = true) as HealthSyncResult.Success
        assertEquals(180, res180.windowDays)
        assertEquals(today.minusDays(179) to today, gateway.lastStepsRange)
        assertEquals(today.minusDays(179) to today, gateway.lastHydrationRange)
        assertTrue(prefs.initialBackfillCompleted.value)
    }

    @Test
    fun emptySync_withoutLocalData_doesNotThrottleOrConsumeBackfill() = runTest {
        val gateway = FakeGateway()
        val repo = FakeHealthMetricRepository()
        val prefs = FakePreferencesRepository()
        val manager = createManager(gateway, repo, prefs)
        gateway.permissions = HealthPermissionsState(
            sleepGranted = true,
            stepsGranted = true,
            hydrationGranted = true,
            historyGranted = true
        )

        val empty1 = manager.syncIfNeeded(force = false) as HealthSyncResult.Empty
        assertEquals(180, empty1.windowDays)
        assertNull(prefs.lastSync.value)
        assertFalse(prefs.initialBackfillCompleted.value)
        assertEquals(HealthSyncManager.OUTCOME_EMPTY, manager.lastSyncDiagnostics.value?.outcome)

        // 2 minutos depois (dentro da janela de throttle de 15 min): ainda consulta o Health Connect
        nowInstant = nowInstant.plusSeconds(2 * 60L)
        val empty2 = manager.syncIfNeeded(force = false)
        assertTrue(empty2 is HealthSyncResult.Empty)
        assertEquals(2, gateway.stepsCalls)

        // 5 minutos depois, Samsung Health gravou passos históricos -> ainda faz backfill completo de 180d
        nowInstant = nowInstant.plusSeconds(5 * 60L)
        val oldDay = today.minusDays(25).toEpochDay()
        gateway.stepsByDay = mapOf(oldDay to 6400, today.toEpochDay() to 4200)
        val success = manager.syncIfNeeded(force = false) as HealthSyncResult.Success
        assertEquals(180, success.windowDays)
        assertEquals(today.minusDays(179) to today, gateway.lastStepsRange)
        assertEquals(2, success.syncedDaysCount)
        assertTrue(prefs.initialBackfillCompleted.value)
        assertNotNull(prefs.lastSync.value)
        assertEquals(6400, repo.state.value[oldDay]?.stepsCount)
    }

    @Test
    fun emptySync_withLocalData_updatesThrottleButDoesNotCompleteBackfill() = runTest {
        val gateway = FakeGateway()
        val repo = FakeHealthMetricRepository()
        val prefs = FakePreferencesRepository()
        val manager = createManager(gateway, repo, prefs)

        repo.upsertAll(
            listOf(
                DailyHealthMetricEntity(
                    dateEpochDay = today.minusDays(1).toEpochDay(),
                    stepsCount = 5000,
                    syncedAtEpochMs = 1_000L
                )
            )
        )
        gateway.permissions = HealthPermissionsState(stepsGranted = true, historyGranted = true)

        val empty = manager.syncIfNeeded(force = false) as HealthSyncResult.Empty
        assertEquals(180, empty.windowDays)
        assertEquals(nowInstant.toEpochMilli(), prefs.lastSync.value)
        assertFalse(prefs.initialBackfillCompleted.value)

        nowInstant = nowInstant.plusSeconds(5 * 60L)
        val throttled = manager.syncIfNeeded(force = false)
        assertTrue(throttled is HealthSyncResult.SkippedThrottled)
    }

    @Test
    fun legacyUpgrade_withLastSyncButWithoutBackfillFlag_runsFullBackfillOnce() = runTest {
        val gateway = FakeGateway()
        val repo = FakeHealthMetricRepository()
        val prefs = FakePreferencesRepository()
        val manager = createManager(gateway, repo, prefs)

        val legacySyncTime = nowInstant.minusSeconds(20 * 60L).toEpochMilli()
        prefs.lastSync.value = legacySyncTime
        prefs.initialBackfillCompleted.value = false
        gateway.permissions = HealthPermissionsState(stepsGranted = true, historyGranted = true)
        gateway.stepsByDay = mapOf(today.minusDays(45).toEpochDay() to 8100)

        val res = manager.syncIfNeeded(force = false) as HealthSyncResult.Success
        assertEquals(180, res.windowDays)
        assertTrue(prefs.initialBackfillCompleted.value)
        assertEquals(1, res.domainCounts.stepsDays)

        // Próxima sincronização usa janela incremental de 14 dias (sem registros nos últimos 14d -> Empty)
        nowInstant = nowInstant.plusSeconds(20 * 60L)
        val next = manager.syncIfNeeded(force = false) as HealthSyncResult.Empty
        assertEquals(14, next.windowDays)
        assertEquals(today.minusDays(13) to today, gateway.lastStepsRange)
    }

    @Test
    fun forceFullBackfill_uses180DaysWithHistoryOr30WithoutEvenAfterInitialBackfill() = runTest {
        val gateway = FakeGateway()
        val repo = FakeHealthMetricRepository()
        val prefs = FakePreferencesRepository()
        val manager = createManager(gateway, repo, prefs)

        prefs.lastSync.value = nowInstant.toEpochMilli()
        prefs.initialBackfillCompleted.value = true
        gateway.stepsByDay = mapOf(today.toEpochDay() to 5500)

        gateway.permissions = HealthPermissionsState(stepsGranted = true, historyGranted = true)
        val full180 = manager.syncIfNeeded(force = true, forceFullBackfill = true) as HealthSyncResult.Success
        assertEquals(180, full180.windowDays)

        gateway.permissions = HealthPermissionsState(stepsGranted = true, historyGranted = false)
        val full30 = manager.syncIfNeeded(force = true, forceFullBackfill = true) as HealthSyncResult.Success
        assertEquals(30, full30.windowDays)
    }

    @Test
    fun subsequentSync_throttles15Min_forceBypasses_andUses14DayIncrementalWindow() = runTest {
        val gateway = FakeGateway()
        val repo = FakeHealthMetricRepository()
        val prefs = FakePreferencesRepository()
        val manager = createManager(gateway, repo, prefs)

        val oldDay = today.minusDays(60).toEpochDay()
        repo.upsertAll(
            listOf(
                DailyHealthMetricEntity(
                    dateEpochDay = oldDay,
                    sleepDurationMinutes = 420,
                    stepsCount = 9000,
                    hydrationMl = 2500,
                    syncedAtEpochMs = 1_000L
                )
            )
        )
        gateway.stepsByDay = mapOf(today.toEpochDay() to 7200)

        val first = manager.syncIfNeeded(force = false) as HealthSyncResult.Success
        assertEquals(30, first.windowDays)
        assertTrue(prefs.initialBackfillCompleted.value)

        // 5 min depois: throttled
        nowInstant = nowInstant.plusSeconds(5 * 60L)
        val throttled = manager.syncIfNeeded(force = false)
        assertTrue(throttled is HealthSyncResult.SkippedThrottled)

        // force = true ignora throttle e usa janela incremental de 14 dias preservando dia antigo
        val forced = manager.syncIfNeeded(force = true) as HealthSyncResult.Success
        assertEquals(14, forced.windowDays)
        assertEquals(today.minusDays(13) to today, gateway.lastStepsRange)
        assertNotNull(repo.state.value[oldDay])

        // 16 min depois: não throttled
        nowInstant = nowInstant.plusSeconds(16 * 60L)
        val next = manager.syncIfNeeded(force = false) as HealthSyncResult.Success
        assertEquals(14, next.windowDays)
    }

    @Test
    fun partialPermissions_preserveExistingUncheckedColumns() = runTest {
        val gateway = FakeGateway()
        val repo = FakeHealthMetricRepository()
        val prefs = FakePreferencesRepository()
        val manager = createManager(gateway, repo, prefs)

        val day = today.toEpochDay()
        repo.upsertAll(
            listOf(
                DailyHealthMetricEntity(
                    dateEpochDay = day,
                    sleepDurationMinutes = 450,
                    sleepStartEpochMs = 1_000L,
                    sleepEndEpochMs = 28_000_000L,
                    sleepDeepMinutes = 90,
                    stepsCount = 5000,
                    hydrationMl = 2200,
                    syncedAtEpochMs = 100L
                )
            )
        )

        gateway.permissions = HealthPermissionsState(
            sleepGranted = false,
            stepsGranted = true,
            hydrationGranted = false
        )
        gateway.stepsByDay = mapOf(day to 8400)
        gateway.hydrationByDay = mapOf(day to 999) // não deve ser usado

        val result = manager.syncIfNeeded(force = true) as HealthSyncResult.Success
        assertEquals(1, result.syncedDaysCount)
        assertEquals(HealthSyncDomainCounts(sleepDays = 0, stepsDays = 1, hydrationDays = 0), result.domainCounts)

        val saved = repo.state.value.getValue(day)
        assertEquals(450, saved.sleepDurationMinutes)
        assertEquals(90, saved.sleepDeepMinutes)
        assertEquals(8400, saved.stepsCount)
        assertEquals(2200, saved.hydrationMl)
        assertNull(gateway.lastSleepRange)
        assertNull(gateway.lastHydrationRange)
    }

    @Test
    fun partialDomainFailure_persistsValidDomainsPreservesFailedColumnsAndKeepsBackfillPending() = runTest {
        val gateway = FakeGateway()
        val repo = FakeHealthMetricRepository()
        val prefs = FakePreferencesRepository()
        val logs = mutableListOf<String>()
        val manager = createManager(gateway, repo, prefs, logs)

        val day = today.toEpochDay()
        repo.upsertAll(
            listOf(
                DailyHealthMetricEntity(
                    dateEpochDay = day,
                    sleepDurationMinutes = 437,
                    hydrationMl = 2735,
                    syncedAtEpochMs = 100L
                )
            )
        )

        gateway.permissions = HealthPermissionsState(
            sleepGranted = true,
            stepsGranted = true,
            hydrationGranted = true,
            historyGranted = true
        )
        gateway.throwOnSleep = IllegalStateException("sleep read failed")
        gateway.throwOnHydration = RuntimeException("hydration read failed")
        gateway.stepsByDay = mapOf(day to 8421)

        val partial = manager.syncIfNeeded(force = true) as HealthSyncResult.PartialSuccess
        assertEquals(1, partial.syncedDaysCount)
        assertEquals(180, partial.windowDays)
        assertEquals(HealthSyncDomainCounts(sleepDays = 0, stepsDays = 1, hydrationDays = 0), partial.domainCounts)
        assertEquals(
            setOf(HealthPermissionType.SLEEP, HealthPermissionType.HYDRATION),
            partial.failedDomains.map { it.domain }.toSet()
        )
        assertFalse(prefs.initialBackfillCompleted.value)
        assertNotNull(prefs.lastSync.value)

        val saved = repo.state.value.getValue(day)
        assertEquals(8421, saved.stepsCount)
        assertEquals(437, saved.sleepDurationMinutes)
        assertEquals(2735, saved.hydrationMl)

        // Nenhum valor individual (PII) pode aparecer em logs ou diagnósticos
        val joinedLogs = logs.joinToString("\n")
        assertFalse(joinedLogs.contains("8421"))
        assertFalse(joinedLogs.contains("2735"))
        assertFalse(joinedLogs.contains("437"))
        val diag = manager.lastSyncDiagnostics.value!!
        assertEquals(HealthSyncManager.OUTCOME_PARTIAL_SUCCESS, diag.outcome)
        assertEquals(2, diag.failedDomains.size)
        manager.clearDiagnostics()
        assertNull(manager.lastSyncDiagnostics.value)
    }

    @Test
    fun partialDomainFailure_withNoDataFromHealthyDomains_doesNotAdvanceSyncTimestamp() = runTest {
        val gateway = FakeGateway()
        val repo = FakeHealthMetricRepository()
        val prefs = FakePreferencesRepository()
        val manager = createManager(gateway, repo, prefs)

        gateway.permissions = HealthPermissionsState(sleepGranted = true, stepsGranted = true)
        gateway.throwOnSleep = IllegalStateException("sleep boom")

        val partial = manager.syncIfNeeded(force = false) as HealthSyncResult.PartialSuccess
        assertEquals(0, partial.syncedDaysCount)
        assertNull(prefs.lastSync.value)
        assertFalse(prefs.initialBackfillCompleted.value)
    }

    @Test
    fun errorAndCancellation_areHandledProperly() = runTest {
        val gateway = FakeGateway()
        val repo = FakeHealthMetricRepository()
        val prefs = FakePreferencesRepository()
        val manager = createManager(gateway, repo, prefs)

        gateway.permissions = HealthPermissionsState(stepsGranted = true)
        gateway.throwOnSteps = IllegalStateException("Health Connect falhou")
        val err = manager.syncIfNeeded(force = true)
        assertTrue(err is HealthSyncResult.Error)
        assertEquals("Health Connect falhou", (err as HealthSyncResult.Error).message)
        assertNull(prefs.lastSync.value)
        assertFalse(prefs.initialBackfillCompleted.value)
        assertEquals(HealthSyncManager.OUTCOME_ERROR, manager.lastSyncDiagnostics.value?.outcome)

        // CancellationException em cada domínio deve sempre ser relançada
        gateway.permissions = HealthPermissionsState(sleepGranted = true, stepsGranted = true, hydrationGranted = true)
        gateway.throwOnSteps = null
        gateway.throwOnSleep = CancellationException("cancelado sleep")
        assertTrue(runCatching { manager.syncIfNeeded(force = true) }.exceptionOrNull() is CancellationException)

        gateway.throwOnSleep = null
        gateway.throwOnSteps = CancellationException("cancelado steps")
        assertTrue(runCatching { manager.syncIfNeeded(force = true) }.exceptionOrNull() is CancellationException)

        gateway.throwOnSteps = null
        gateway.throwOnHydration = CancellationException("cancelado hydration")
        assertTrue(runCatching { manager.syncIfNeeded(force = true) }.exceptionOrNull() is CancellationException)
    }

    @Test
    fun persistFailure_returnsErrorWithoutAdvancingPrefs() = runTest {
        val gateway = FakeGateway()
        val repo = FakeHealthMetricRepository()
        val prefs = FakePreferencesRepository()
        val manager = createManager(gateway, repo, prefs)

        gateway.permissions = HealthPermissionsState(stepsGranted = true)
        gateway.stepsByDay = mapOf(today.toEpochDay() to 3000)
        repo.throwOnUpsert = IllegalStateException("disk full")

        val err = manager.syncIfNeeded(force = true) as HealthSyncResult.Error
        assertEquals("disk full", err.message)
        assertNull(prefs.lastSync.value)
        assertFalse(prefs.initialBackfillCompleted.value)
    }

    @Test
    fun mutex_serializesConcurrentSyncsAndSecondSkipsByThrottle() = runTest {
        val gateway = FakeGateway()
        val repo = FakeHealthMetricRepository()
        val prefs = FakePreferencesRepository()
        val manager = createManager(gateway, repo, prefs)
        gateway.permissions = HealthPermissionsState(stepsGranted = true)
        gateway.stepsByDay = mapOf(today.toEpochDay() to 5000)
        gateway.stepsCallGate = CompletableDeferred()

        val firstJob = async { manager.syncIfNeeded(force = false) }
        val secondJob = async { manager.syncIfNeeded(force = false) }
        gateway.stepsCallGate?.complete(Unit)

        val first = firstJob.await()
        val second = secondJob.await()
        val results = listOf(first, second)
        assertEquals(1, results.count { it is HealthSyncResult.Success })
        assertEquals(1, results.count { it is HealthSyncResult.SkippedThrottled })
        assertEquals(1, gateway.stepsCalls)
    }

    @Test
    fun healthSync_doesNotOverwriteHigherPriorityHydrationSources() = runTest {
        val gateway = FakeGateway()
        val repo = FakeHealthMetricRepository()
        val prefs = FakePreferencesRepository()
        val day = today.toEpochDay()
        val otherDay = today.minusDays(1).toEpochDay()
        repo.upsertAll(
            listOf(
                DailyHealthMetricEntity(dateEpochDay = day, hydrationMl = 3_000, syncedAtEpochMs = 100L),
                DailyHealthMetricEntity(dateEpochDay = otherDay, hydrationMl = 1_000, syncedAtEpochMs = 100L)
            )
        )
        val hydrationRepo = object : com.gymslut.app.data.repository.HydrationEntryRepository {
            private val entries = listOf(
                com.gymslut.app.data.local.entity.HydrationEntryEntity(
                    id = 1L,
                    dateEpochDay = day,
                    volumeMl = 3_000,
                    source = com.gymslut.app.data.local.entity.HydrationEntrySource.IMPORTED_SAMSUNG_HEALTH,
                    externalId = "uuid-imp",
                    createdAtEpochMs = 100L
                )
            )
            override fun observeAll() = MutableStateFlow(entries)
            override fun observeByDate(dateEpochDay: Long) = MutableStateFlow(entries.filter { it.dateEpochDay == dateEpochDay })
            override suspend fun getAll() = entries
            override suspend fun getByDate(dateEpochDay: Long) = entries.filter { it.dateEpochDay == dateEpochDay }
            override suspend fun getByDates(dates: List<Long>) = entries.filter { it.dateEpochDay in dates }
            override suspend fun addManualLog(dateEpochDay: Long, volumeMl: Int, recordedAtEpochMs: Long?, createdAtEpochMs: Long) = 0L
            override suspend fun setManualDailyTotal(dateEpochDay: Long, volumeMl: Int, createdAtEpochMs: Long) = 0L
            override suspend fun deleteManualEntry(entryId: Long, nowEpochMs: Long) = false
            override suspend fun recalculateDayMetric(dateEpochDay: Long, nowEpochMs: Long, fallbackHealthConnectMl: Int?) = Unit
            override suspend fun upsertAll(entries: List<com.gymslut.app.data.local.entity.HydrationEntryEntity>) = Unit
            override suspend fun deleteAll() = Unit
        }
        val manager = HealthSyncManager(
            gateway = gateway,
            healthMetricRepository = repo,
            preferencesRepository = prefs,
            currentDateProvider = CurrentDateProvider { today },
            currentTimeProvider = object : CurrentTimeProvider {
                override fun nowInstant(): Instant = nowInstant
            },
            zoneIdProvider = { zoneId },
            logger = {},
            hydrationEntryRepository = hydrationRepo
        )
        gateway.permissions = HealthPermissionsState(hydrationGranted = true)
        gateway.hydrationByDay = mapOf(day to 500, otherDay to 2_100)

        manager.syncIfNeeded(force = true)
        assertEquals(3_000, repo.state.value[day]?.hydrationMl)
        assertEquals(2_100, repo.state.value[otherDay]?.hydrationMl)
    }

    @Test
    fun healthSync_preservesExtraSamsungHealthColumns() = runTest {
        val gateway = FakeGateway()
        val repo = FakeHealthMetricRepository()
        val prefs = FakePreferencesRepository()
        val day = today.toEpochDay()
        repo.upsertAll(
            listOf(
                DailyHealthMetricEntity(
                    dateEpochDay = day,
                    stepsCount = 5_000,
                    syncedAtEpochMs = 100L,
                    sleepScore = 79,
                    sleepEfficiencyPercent = 87.5,
                    activeCaloriesKcal = 510.0,
                    restCaloriesKcal = 1_650.0,
                    exerciseCaloriesKcal = 240.0,
                    activeTimeMinutes = 60,
                    exerciseTimeMinutes = 30,
                    dynamicActiveTimeMinutes = 25,
                    floorsClimbed = 6,
                    minHeartRateBpm = 54,
                    avgHeartRateBpm = 71
                )
            )
        )
        val manager = createManager(gateway, repo, prefs)
        gateway.permissions = HealthPermissionsState(stepsGranted = true)
        gateway.stepsByDay = mapOf(day to 9_200)

        manager.syncIfNeeded(force = true)
        val saved = repo.state.value.getValue(day)
        assertEquals(9_200, saved.stepsCount)
        assertEquals(79, saved.sleepScore)
        assertEquals(87.5, saved.sleepEfficiencyPercent!!, 0.001)
        assertEquals(510.0, saved.activeCaloriesKcal!!, 0.001)
        assertEquals(1_650.0, saved.restCaloriesKcal!!, 0.001)
        assertEquals(54, saved.minHeartRateBpm)
        assertEquals(71, saved.avgHeartRateBpm)
    }

    @Test
    fun healthSync_doesNotOverwriteHydrationWhenLookupFails_andClearsStaleSleepQualityOnWindowChange() = runTest {
        val gateway = FakeGateway()
        val repo = FakeHealthMetricRepository()
        val prefs = FakePreferencesRepository()
        val day = today.toEpochDay()
        repo.upsertAll(
            listOf(
                DailyHealthMetricEntity(
                    dateEpochDay = day,
                    hydrationMl = 3_000,
                    sleepDurationMinutes = 400,
                    sleepStartEpochMs = 1_000L,
                    sleepEndEpochMs = 25_000L,
                    sleepScore = 88,
                    sleepEfficiencyPercent = 91.0,
                    syncedAtEpochMs = 100L
                )
            )
        )
        val failingHydrationRepo = object : com.gymslut.app.data.repository.HydrationEntryRepository {
            override fun observeAll() = MutableStateFlow(emptyList<com.gymslut.app.data.local.entity.HydrationEntryEntity>())
            override fun observeByDate(dateEpochDay: Long) = MutableStateFlow(emptyList<com.gymslut.app.data.local.entity.HydrationEntryEntity>())
            override suspend fun getAll() = emptyList<com.gymslut.app.data.local.entity.HydrationEntryEntity>()
            override suspend fun getByDate(dateEpochDay: Long) = emptyList<com.gymslut.app.data.local.entity.HydrationEntryEntity>()
            override suspend fun getByDates(dates: List<Long>): List<com.gymslut.app.data.local.entity.HydrationEntryEntity> {
                throw IllegalStateException("SQLite I/O error")
            }
            override suspend fun addManualLog(dateEpochDay: Long, volumeMl: Int, recordedAtEpochMs: Long?, createdAtEpochMs: Long) = 0L
            override suspend fun setManualDailyTotal(dateEpochDay: Long, volumeMl: Int, createdAtEpochMs: Long) = 0L
            override suspend fun deleteManualEntry(entryId: Long, nowEpochMs: Long) = false
            override suspend fun recalculateDayMetric(dateEpochDay: Long, nowEpochMs: Long, fallbackHealthConnectMl: Int?) = Unit
            override suspend fun upsertAll(entries: List<com.gymslut.app.data.local.entity.HydrationEntryEntity>) = Unit
            override suspend fun deleteAll() = Unit
        }
        val manager = HealthSyncManager(
            gateway = gateway,
            healthMetricRepository = repo,
            preferencesRepository = prefs,
            currentDateProvider = CurrentDateProvider { today },
            currentTimeProvider = object : CurrentTimeProvider {
                override fun nowInstant(): Instant = nowInstant
            },
            zoneIdProvider = { zoneId },
            logger = {},
            hydrationEntryRepository = failingHydrationRepo
        )
        gateway.permissions = HealthPermissionsState(sleepGranted = true, hydrationGranted = true)
        gateway.hydrationByDay = mapOf(day to 500)
        val wakeEpochMs = today.atTime(7, 0).atZone(zoneId).toInstant().toEpochMilli()
        gateway.sleepSessions = listOf(
            RawSleepSession(startEpochMs = wakeEpochMs - 7 * 3_600_000L, endEpochMs = wakeEpochMs)
        )

        manager.syncIfNeeded(force = true)
        val saved = repo.state.value.getValue(day)
        assertEquals(3_000, saved.hydrationMl)
        assertEquals(420, saved.sleepDurationMinutes)
        assertNull(saved.sleepScore)
        assertNull(saved.sleepEfficiencyPercent)
    }
}
