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
        var throwOnSteps: Throwable? = null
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
            return hydrationByDay
        }

        override fun openHealthConnectSettingsOrStore() = true
    }

    private class FakeHealthMetricRepository : HealthMetricRepository {
        val state = MutableStateFlow<Map<Long, DailyHealthMetricEntity>>(emptyMap())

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
        override val themeMode: Flow<ThemeMode> = MutableStateFlow(ThemeMode.DARK)
        override val workoutPreferences = MutableStateFlow(com.gymslut.app.core.preferences.WorkoutPreferences())
        override val healthConnectLastSyncEpochMs: Flow<Long?> = lastSync
        override suspend fun setThemeMode(mode: ThemeMode) = Unit
        override suspend fun setKeepScreenOn(enabled: Boolean) = Unit
        override suspend fun setHapticFeedbackEnabled(enabled: Boolean) = Unit
        override suspend fun setAutoStartRestTimer(enabled: Boolean) = Unit
        override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) = Unit
        override suspend fun setHealthConnectLastSyncEpochMs(epochMs: Long?) {
            lastSync.value = epochMs
        }
    }

    private fun createManager(
        gateway: FakeGateway,
        repo: FakeHealthMetricRepository,
        prefs: FakePreferencesRepository
    ) = HealthSyncManager(
        gateway = gateway,
        healthMetricRepository = repo,
        preferencesRepository = prefs,
        currentDateProvider = CurrentDateProvider { today },
        currentTimeProvider = object : CurrentTimeProvider {
            override fun nowInstant(): Instant = nowInstant
        },
        zoneIdProvider = { zoneId }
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

        gateway.sdkAvailability = HealthConnectAvailability.AVAILABLE
        gateway.permissions = HealthPermissionsState()
        assertEquals(HealthSyncResult.MissingPermissions, manager.syncIfNeeded())
    }

    @Test
    fun firstSync_uses30DaysWithoutHistoryAnd180DaysWithHistory() = runTest {
        val gateway = FakeGateway()
        val repo = FakeHealthMetricRepository()
        val prefs = FakePreferencesRepository()
        val manager = createManager(gateway, repo, prefs)

        gateway.permissions = HealthPermissionsState(sleepGranted = true, stepsGranted = true, hydrationGranted = true, historyGranted = false)
        val res30 = manager.syncIfNeeded(force = true) as HealthSyncResult.Success
        assertEquals(30, res30.windowDays)
        assertEquals(today.minusDays(29) to today, gateway.lastStepsRange)
        assertEquals(today.minusDays(29) to today, gateway.lastHydrationRange)
        // Janela de sono não pode ultrapassar 30 dias quando sem permissão histórica
        val sleepStart = gateway.lastSleepRange!!.first
        assertTrue(!sleepStart.isBefore(nowInstant.minus(30, ChronoUnit.DAYS)))

        // Reset lastSync para simular primeira sync com permissão histórica
        prefs.lastSync.value = null
        gateway.permissions = gateway.permissions.copy(historyGranted = true)
        val res180 = manager.syncIfNeeded(force = true) as HealthSyncResult.Success
        assertEquals(180, res180.windowDays)
        assertEquals(today.minusDays(179) to today, gateway.lastStepsRange)
        assertEquals(today.minusDays(179) to today, gateway.lastHydrationRange)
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

        val first = manager.syncIfNeeded(force = false) as HealthSyncResult.Success
        assertEquals(30, first.windowDays)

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

        val saved = repo.state.value.getValue(day)
        assertEquals(450, saved.sleepDurationMinutes)
        assertEquals(90, saved.sleepDeepMinutes)
        assertEquals(8400, saved.stepsCount)
        assertEquals(2200, saved.hydrationMl)
        assertNull(gateway.lastSleepRange)
        assertNull(gateway.lastHydrationRange)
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

        gateway.throwOnSteps = CancellationException("cancelado")
        var rethrown = false
        try {
            manager.syncIfNeeded(force = true)
        } catch (_: CancellationException) {
            rethrown = true
        }
        assertTrue(rethrown)
    }

    @Test
    fun mutex_serializesConcurrentSyncsAndSecondSkipsByThrottle() = runTest {
        val gateway = FakeGateway()
        val repo = FakeHealthMetricRepository()
        val prefs = FakePreferencesRepository()
        val manager = createManager(gateway, repo, prefs)
        gateway.permissions = HealthPermissionsState(stepsGranted = true)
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
}
