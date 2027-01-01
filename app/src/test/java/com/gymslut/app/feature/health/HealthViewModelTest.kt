package com.gymslut.app.feature.health

import com.gymslut.app.core.health.HealthConnectAvailability
import com.gymslut.app.core.health.HealthConnectGateway
import com.gymslut.app.core.health.HealthPermissionsState
import com.gymslut.app.core.health.HealthSyncManager
import com.gymslut.app.core.health.RawSleepSession
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import com.gymslut.app.data.local.entity.MealCheckInEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.repository.BodyWeightRepository
import com.gymslut.app.data.repository.HealthMetricRepository
import com.gymslut.app.data.repository.MealPlanRepository
import com.gymslut.app.data.repository.SessionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.lang.reflect.Proxy
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class HealthViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val today = LocalDate.of(2026, 6, 20)
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val nowInstant = today.atTime(10, 0).atZone(zone).toInstant()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun formatters_renderPtBrValuesAndNullPlaceholders() {
        assertEquals("—", HealthFormatters.formatDurationMinutes(null))
        assertEquals("7h 24min", HealthFormatters.formatDurationMinutes(444))
        assertEquals("6h", HealthFormatters.formatDurationMinutes(360))
        assertEquals("45min", HealthFormatters.formatDurationMinutes(45))
        assertEquals("6.420", HealthFormatters.formatSteps(6420))
        assertEquals("—", HealthFormatters.formatSteps(null))
        assertEquals("2,4 L", HealthFormatters.formatHydrationLiters(2400))
        assertEquals("2.400 mL", HealthFormatters.formatHydrationMl(2400))
        assertEquals("+12%", HealthFormatters.formatSignedPercent(12.2))
        assertEquals("-24%", HealthFormatters.formatSignedPercent(-24.4))
        assertEquals("00:00", HealthFormatters.formatMinuteOfDay(0))
        assertEquals("23:30", HealthFormatters.formatMinuteOfDay(23 * 60 + 30))
        assertEquals("Nunca sincronizado", HealthFormatters.formatLastSync(null, zone))
    }

    @Test
    fun viewModel_switchesWindowsSyncsAndHandlesMissingData() = runTest(dispatcher) {
        val metricsFlow = MutableStateFlow<List<DailyHealthMetricEntity>>(emptyList())
        val lastSyncFlow = MutableStateFlow<Long?>(null)
        val healthRepo = object : HealthMetricRepository {
            override fun observeAll() = metricsFlow
            override fun observeRange(startEpochDay: Long, endEpochDay: Long) =
                metricsFlow.map { list -> list.filter { it.dateEpochDay in startEpochDay..endEpochDay } }
            override fun observeLatest() = metricsFlow.map { it.maxByOrNull { e -> e.dateEpochDay } }
            override suspend fun getAll() = metricsFlow.value
            override suspend fun getRange(startEpochDay: Long, endEpochDay: Long) =
                metricsFlow.value.filter { it.dateEpochDay in startEpochDay..endEpochDay }
            override suspend fun upsertAll(items: List<DailyHealthMetricEntity>) {
                val map = metricsFlow.value.associateBy { it.dateEpochDay }.toMutableMap()
                items.forEach { map[it.dateEpochDay] = it }
                metricsFlow.value = map.values.sortedByDescending { it.dateEpochDay }
            }
            override suspend fun deleteAll() { metricsFlow.value = emptyList() }
        }
        val prefs = object : PreferencesRepository {
            override val themeMode: Flow<ThemeMode> = flowOf(ThemeMode.DARK)
            override val workoutPreferences: Flow<WorkoutPreferences> = flowOf(WorkoutPreferences())
            override val healthConnectLastSyncEpochMs: Flow<Long?> = lastSyncFlow
            override suspend fun setThemeMode(mode: ThemeMode) = Unit
            override suspend fun setKeepScreenOn(enabled: Boolean) = Unit
            override suspend fun setHapticFeedbackEnabled(enabled: Boolean) = Unit
            override suspend fun setAutoStartRestTimer(enabled: Boolean) = Unit
            override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) = Unit
            override suspend fun setHealthConnectLastSyncEpochMs(epochMs: Long?) { lastSyncFlow.value = epochMs }
        }
        val gateway = object : HealthConnectGateway {
            var sdkAvailability = HealthConnectAvailability.AVAILABLE
            var perms = HealthPermissionsState(sleepGranted = true, stepsGranted = true, hydrationGranted = true)
            override fun getAvailability() = sdkAvailability
            override fun isHistoryFeatureAvailable() = true
            override suspend fun getGrantedPermissions() = perms
            override suspend fun getRequiredPermissions(includeHistoryIfAvailable: Boolean) = emptySet<String>()
            override suspend fun readSleepSessions(startInstant: Instant, endInstant: Instant): List<RawSleepSession> = emptyList()
            override suspend fun readDailySteps(startDate: LocalDate, endDateInclusive: LocalDate, zoneId: ZoneId) =
                mapOf(today.toEpochDay() to 7_500)
            override suspend fun readDailyHydrationMl(startDate: LocalDate, endDateInclusive: LocalDate, zoneId: ZoneId) =
                mapOf(today.toEpochDay() to 2_600)
            override fun openHealthConnectSettingsOrStore() = true
        }
        val syncManager = HealthSyncManager(
            gateway = gateway,
            healthMetricRepository = healthRepo,
            preferencesRepository = prefs,
            currentDateProvider = CurrentDateProvider { today },
            currentTimeProvider = object : CurrentTimeProvider {
                override fun nowInstant(): Instant = nowInstant
            },
            zoneIdProvider = { zone }
        )

        val emptyMealPlanRepo = stubProxy<MealPlanRepository>("observeAllMealCheckIns" to flowOf(emptyList<MealCheckInEntity>()))
        val emptySessionRepo = stubProxy<SessionRepository>("observeCompletedSessions" to flowOf(emptyList<WorkoutSessionEntity>()))
        val emptyWeightRepo = stubProxy<BodyWeightRepository>("observeWeights" to flowOf(emptyList<BodyWeightEntity>()))

        val viewModel = HealthViewModel(
            healthMetricRepository = healthRepo,
            mealPlanRepository = emptyMealPlanRepo,
            sessionRepository = emptySessionRepo,
            bodyWeightRepository = emptyWeightRepo,
            preferencesRepository = prefs,
            healthConnectGateway = gateway,
            healthSyncManager = syncManager,
            currentDateProvider = CurrentDateProvider { today }
        )
        val collectJob = backgroundScope.launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.hasAnyMetrics)
        assertNull(viewModel.uiState.value.insights)

        viewModel.syncNow()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.hasAnyMetrics)
        assertNotNull(viewModel.uiState.value.insights)
        assertTrue(viewModel.uiState.value.feedbackMessage!!.contains("Sincronizado"))
        viewModel.clearFeedback()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.feedbackMessage)

        viewModel.selectWindow(HealthWindowOption.DAYS_28)
        advanceUntilIdle()
        assertEquals(HealthWindowOption.DAYS_28, viewModel.uiState.value.selectedWindow)
        assertEquals(28, viewModel.uiState.value.activeWindowSummary?.days)

        // Auto-sync no resume respeita throttle silenciosamente (sem snackbar de SkippedThrottled)
        viewModel.syncIfConnectedOnResume()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.feedbackMessage)

        collectJob.cancel()
    }

    @Test
    fun `addQuickHydration rejects out-of-range volumes and handles IllegalArgumentException`() = runTest {
        val today = LocalDate.of(2026, 12, 6)
        val recordedCalls = mutableListOf<Int>()
        var throwOnInsert = false
        val hydrationRepo = Proxy.newProxyInstance(
            com.gymslut.app.data.repository.HydrationEntryRepository::class.java.classLoader,
            arrayOf(com.gymslut.app.data.repository.HydrationEntryRepository::class.java)
        ) { _, method, args ->
            when (method.name) {
                "observeByDate" -> flowOf(emptyList<com.gymslut.app.data.local.entity.HydrationEntryEntity>())
                "addManualLog" -> {
                    val volume = args[1] as Int
                    if (throwOnInsert) throw IllegalArgumentException("invalid volume")
                    recordedCalls += volume
                    1L
                }
                else -> null
            }
        } as com.gymslut.app.data.repository.HydrationEntryRepository

        val healthRepo = stubProxy<HealthMetricRepository>("observeAll" to flowOf(emptyList<DailyHealthMetricEntity>()))
        val emptyMealPlanRepo = stubProxy<MealPlanRepository>("observeAllMealCheckIns" to flowOf(emptyList<MealCheckInEntity>()))
        val emptySessionRepo = stubProxy<SessionRepository>("observeCompletedSessions" to flowOf(emptyList<WorkoutSessionEntity>()))
        val emptyWeightRepo = stubProxy<BodyWeightRepository>("observeWeights" to flowOf(emptyList<BodyWeightEntity>()))
        val prefs = object : PreferencesRepository {
            override val themeMode: Flow<ThemeMode> = flowOf(ThemeMode.DARK)
            override val workoutPreferences: Flow<WorkoutPreferences> = flowOf(WorkoutPreferences())
            override val healthConnectLastSyncEpochMs: Flow<Long?> = flowOf(null)
            override suspend fun setThemeMode(mode: ThemeMode) = Unit
            override suspend fun setKeepScreenOn(enabled: Boolean) = Unit
            override suspend fun setHapticFeedbackEnabled(enabled: Boolean) = Unit
            override suspend fun setAutoStartRestTimer(enabled: Boolean) = Unit
            override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) = Unit
            override suspend fun setHealthConnectLastSyncEpochMs(epochMs: Long?) = Unit
        }
        val gateway = object : HealthConnectGateway {
            override fun getAvailability() = HealthConnectAvailability.NOT_SUPPORTED
            override fun isHistoryFeatureAvailable() = false
            override suspend fun getGrantedPermissions() = HealthPermissionsState()
            override suspend fun getRequiredPermissions(includeHistoryIfAvailable: Boolean) = emptySet<String>()
            override suspend fun readSleepSessions(startInstant: Instant, endInstant: Instant): List<RawSleepSession> = emptyList()
            override suspend fun readDailySteps(startDate: LocalDate, endDateInclusive: LocalDate, zoneId: ZoneId) = emptyMap<Long, Int>()
            override suspend fun readDailyHydrationMl(startDate: LocalDate, endDateInclusive: LocalDate, zoneId: ZoneId) = emptyMap<Long, Int>()
            override fun openHealthConnectSettingsOrStore() = false
        }
        val syncManager = HealthSyncManager(
            gateway = gateway,
            healthMetricRepository = healthRepo,
            preferencesRepository = prefs,
            currentDateProvider = CurrentDateProvider { today },
            currentTimeProvider = object : CurrentTimeProvider {
                override fun nowInstant(): Instant = Instant.parse("2026-12-06T12:00:00Z")
            },
            zoneIdProvider = { ZoneId.of("America/Sao_Paulo") }
        )

        val vm = HealthViewModel(
            healthMetricRepository = healthRepo,
            mealPlanRepository = emptyMealPlanRepo,
            sessionRepository = emptySessionRepo,
            bodyWeightRepository = emptyWeightRepo,
            preferencesRepository = prefs,
            healthConnectGateway = gateway,
            healthSyncManager = syncManager,
            currentDateProvider = CurrentDateProvider { today },
            hydrationEntryRepository = hydrationRepo
        )
        val collectJob = backgroundScope.launch { vm.uiState.collect() }
        advanceUntilIdle()

        vm.addQuickHydration(0)
        advanceUntilIdle()
        assertTrue(recordedCalls.isEmpty())
        assertTrue(vm.uiState.value.feedbackMessage!!.contains("30.000"))

        vm.clearFeedback()
        vm.addQuickHydration(30_001)
        advanceUntilIdle()
        assertTrue(recordedCalls.isEmpty())
        assertTrue(vm.uiState.value.feedbackMessage!!.contains("30.000"))

        vm.clearFeedback()
        throwOnInsert = true
        vm.addQuickHydration(250)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.feedbackMessage!!.contains("30.000"))

        vm.clearFeedback()
        throwOnInsert = false
        vm.addQuickHydration(250)
        advanceUntilIdle()
        assertEquals(listOf(250), recordedCalls)
        assertTrue(vm.uiState.value.feedbackMessage!!.contains("250"))

        collectJob.cancel()
    }

    private inline fun <reified T : Any> stubProxy(vararg returns: Pair<String, Any?>): T {
        val map = returns.toMap()
        return Proxy.newProxyInstance(
            T::class.java.classLoader,
            arrayOf(T::class.java)
        ) { _, method, _ ->
            map[method.name]
        } as T
    }
}
