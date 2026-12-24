package com.gymslut.app.debugtools

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.health.CorrelationResult
import com.gymslut.app.core.health.HealthConnectAvailability
import com.gymslut.app.core.health.HealthInsightsCalculator
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.MealCheckInEntity
import com.gymslut.app.data.local.entity.MealCheckInStatus
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.local.entity.MealSlotEntity
import com.gymslut.app.data.local.entity.MealType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.repository.RoomBackupRepository
import com.gymslut.app.data.repository.RoomHealthMetricRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.concurrent.Executor

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DebugHealthSimulatorTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: GymSlutDatabase
    private lateinit var healthRepo: RoomHealthMetricRepository
    private lateinit var backupRepo: RoomBackupRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val directExecutor = Executor { it.run() }
        db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(directExecutor)
            .setTransactionExecutor(directExecutor)
            .build()
        healthRepo = RoomHealthMetricRepository(db.healthMetricDao())
        backupRepo = RoomBackupRepository(db.backupDao())
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun twentyEightDayScenario_satisfiesCriteriaPassesBackupValidationAndClearsIsolated() =
        runTest(testDispatcher) {
            val today = LocalDate.of(2026, 12, 20)
            val nowInstant = today.atTime(10, 0).toInstant(ZoneOffset.UTC)
            val dateOverrideStore = DebugDateOverrideStore.inMemory { today }
            val currentDateProvider = DebugCurrentDateProvider(dateOverrideStore)
            val currentTimeProvider = object : CurrentTimeProvider {
                override fun nowInstant(): Instant = nowInstant
            }
            val prefs = InMemoryPrefs()
            val simulator = DebugHealthSimulator(
                healthMetricRepository = healthRepo,
                preferencesRepository = prefs,
                currentDateProvider = currentDateProvider,
                currentTimeProvider = currentTimeProvider,
                zoneId = ZoneOffset.UTC
            )

            // Dados pré-existentes de catálogo, treino e dieta que devem ser preservados na limpeza isolada
            val equipmentId = db.equipmentDao().insert(
                EquipmentEntity(name = "Barra", category = EquipmentCategory.FREE_WEIGHT)
            )
            db.exerciseDao().insert(
                ExerciseEntity(
                    name = "Supino",
                    primaryMuscle = MuscleGroup.CHEST,
                    equipmentId = equipmentId
                )
            )
            val planId = db.planDao().insertPlan(
                TrainingPlanEntity(name = "ABC", isActive = true, createdAtEpochMs = nowInstant.toEpochMilli())
            )
            val templateId = db.planDao().insertTemplate(
                WorkoutTemplateEntity(planId = planId, name = "Treino A", orderIndex = 0)
            )
            db.sessionDao().insertSession(
                WorkoutSessionEntity(
                    planId = planId,
                    workoutTemplateId = templateId,
                    workoutNameSnapshot = "Treino A",
                    startedAtEpochMs = nowInstant.minusSeconds(3600).toEpochMilli(),
                    finishedAtEpochMs = nowInstant.toEpochMilli()
                )
            )
            val mealPlanId = db.mealPlanDao().insertPlan(
                MealPlanEntity(name = "Dieta Base", isActive = true, createdAtEpochMs = nowInstant.toEpochMilli())
            )
            val mealSlotId = db.mealPlanDao().insertSlot(
                MealSlotEntity(
                    mealPlanId = mealPlanId,
                    mealType = MealType.LUNCH,
                    label = "Almoço",
                    orderIndex = 0
                )
            )
            db.mealPlanDao().upsertMealCheckIn(
                MealCheckInEntity(
                    dateEpochDay = today.toEpochDay(),
                    mealPlanId = mealPlanId,
                    mealSlotId = mealSlotId,
                    status = MealCheckInStatus.FOLLOWED_PLAN,
                    followedOptionId = null,
                    updatedAtEpochMs = nowInstant.toEpochMilli()
                )
            )

            // Popula cenário determinístico de 28 dias
            val insertedDays = simulator.loadTwentyEightDayScenario()
            assertEquals(28, insertedDays)
            assertEquals(nowInstant.toEpochMilli(), prefs.healthConnectLastSyncEpochMs.first())
            assertTrue(prefs.healthConnectInitialBackfillCompleted.first())

            val metrics = healthRepo.getAll()
            assertEquals(28, metrics.size)
            assertEquals(today.minusDays(27).toEpochDay(), metrics.first().dateEpochDay)
            assertEquals(today.toEpochDay(), metrics.last().dateEpochDay)

            // Noites adequadas (7h20-8h15) e >= 5 noites curtas (4h50-5h40) atravessando meia-noite
            val shortNights = metrics.filter { (it.sleepDurationMinutes ?: 0) in 290..340 }
            val adequateNights = metrics.filter { (it.sleepDurationMinutes ?: 0) in 440..495 }
            assertTrue("Esperado >= 5 noites curtas, obtido ${shortNights.size}", shortNights.size >= 5)
            assertTrue(adequateNights.isNotEmpty())
            assertTrue(
                metrics.all { entry ->
                    val startDate = Instant.ofEpochMilli(entry.sleepStartEpochMs!!).atZone(ZoneOffset.UTC).toLocalDate()
                    val endDate = Instant.ofEpochMilli(entry.sleepEndEpochMs!!).atZone(ZoneOffset.UTC).toLocalDate()
                    startDate == endDate.minusDays(1)
                }
            )

            // Pelo menos 1 dia sem estágios de sono e 1 dia parcial (sem água registrada)
            val withoutStages = metrics.filter {
                it.sleepDeepMinutes == null &&
                    it.sleepRemMinutes == null &&
                    it.sleepLightMinutes == null &&
                    it.sleepAwakeMinutes == null
            }
            assertTrue("Esperado ao menos 1 dia sem estágios", withoutStages.isNotEmpty())
            val withoutHydration = metrics.filter { it.hydrationMl == null }
            assertTrue("Esperado ao menos 1 dia parcial sem água", withoutHydration.isNotEmpty())

            // Valida queda de NEAT > 20% e notas educativas no HealthInsightsCalculator
            val insights = HealthInsightsCalculator.calculate(
                metrics = metrics,
                mealCheckIns = emptyList(),
                workoutSessions = emptyList(),
                bodyWeights = emptyList(),
                today = today,
                zoneId = ZoneOffset.UTC
            )
            assertEquals(8_500.0, insights.last14Days.previousWeekStepsAverage!!, 0.1)
            assertEquals(4_500.0, insights.last14Days.recentWeekStepsAverage!!, 0.1)
            assertTrue(insights.last14Days.stepsWeeklyDeltaPercent!! <= -20.0)
            assertTrue(insights.correlations.stepsVsWeight is CorrelationResult.Available)

            val notes = HealthInsightsCalculator.buildDietContextNotes(
                metrics = metrics,
                bodyWeights = emptyList(),
                today = today,
                zoneId = ZoneOffset.UTC
            )
            assertTrue(notes.any { it.contains("NEAT", ignoreCase = true) })
            assertTrue(notes.any { it.contains("sono abaixo de 6h", ignoreCase = true) })
            assertTrue(notes.any { it.contains("Hidratação média baixa", ignoreCase = true) })

            // Valida round-trip via BackupManager.validateJson
            val json = backupRepo.exportToJson(exportedAtEpochMs = nowInstant.toEpochMilli())
            val validated = backupRepo.validateJson(json)
            assertEquals(28, validated.dailyHealthMetrics.size)
            assertNotNull(validated.dailyHealthMetrics.first().sleepStartEpochMs)

            // Limpeza isolada remove apenas Saúde e preserva catálogo, treinos e dieta
            simulator.clearHealthDataOnly()
            assertTrue(healthRepo.getAll().isEmpty())
            assertNull(prefs.healthConnectLastSyncEpochMs.first())
            assertFalse(prefs.healthConnectInitialBackfillCompleted.first())
            assertEquals(1, db.backupDao().getAllEquipment().size)
            assertEquals(1, db.backupDao().getAllSessions().size)
            assertEquals(1, db.backupDao().getAllMealCheckIns().size)
        }

    @Test
    fun debugToolsScreen_displaysHealthSimulatorCardAndTriggersCallbacks() {
        var populateCalled = false
        var clearCalled = false

        composeRule.setContent {
            GymSlutTheme(themeMode = ThemeMode.DARK) {
                DebugToolsScreenContent(
                    state = DebugToolsUiState(
                        effectiveDate = LocalDate.of(2026, 12, 20),
                        diagnostics = DebugDiagnosticsSnapshot(
                            health = DebugHealthDiagnostics(
                                availability = HealthConnectAvailability.AVAILABLE,
                                totalDays = 28,
                                latestSleepMinutes = 310,
                                todaySteps = 4_300,
                                todayHydrationMl = 1_300,
                                lastSyncFormatted = "20/12/2026 10:00"
                            )
                        )
                    ),
                    onRefreshDiagnostics = {},
                    onCopyDiagnostics = {},
                    onSelectDayOfWeek = {},
                    onShiftDateDays = {},
                    onClearDateOverride = {},
                    onSelectTimerOverride = {},
                    onStartTestTimer5s = {},
                    onTriggerAlertNow = {},
                    onCancelActiveTimer = {},
                    onInsertQuickWeight = {},
                    onLoadEightDayWeightScenario = {},
                    onClearSimulatedWeights = {},
                    onLoadHealthScenario = { populateCalled = true },
                    onClearHealthDataOnly = { clearCalled = true },
                    onApplyPreset = {},
                    onClearHistoryOnly = {},
                    onResetPreferences = {},
                    onFactoryReset = {},
                    onOpenUiShowcase = {},
                    onClearFeedback = {}
                )
            }
        }

        composeRule.onNodeWithText("Saúde (Sono, Passos & Hidratação)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("28 DIAS").assertIsDisplayed()
        composeRule.onNodeWithText("Popular cenário Saúde — 28 dias").performScrollTo().performClick()
        assertTrue(populateCalled)

        composeRule.onNodeWithText("Limpar dados de Saúde").performScrollTo().performClick()
        composeRule.onNodeWithText("Limpar Saúde").performClick()
        assertTrue(clearCalled)
    }

    @Test
    fun healthSimulationModes_loadStaleScenarioClearResetsOverrideAndBannerFormats() =
        runTest(testDispatcher) {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val prefsStore = context.getSharedPreferences("test_health_override", Context.MODE_PRIVATE)
            prefsStore.edit().clear().commit()
            val overrideStore = DebugHealthOverrideStore(prefsStore)
            val today = LocalDate.of(2026, 12, 20)
            val nowInstant = today.atTime(10, 0).toInstant(ZoneOffset.UTC)
            val dateOverrideStore = DebugDateOverrideStore.inMemory { today }
            val currentDateProvider = DebugCurrentDateProvider(dateOverrideStore)
            val currentTimeProvider = object : CurrentTimeProvider {
                override fun nowInstant(): Instant = nowInstant
            }
            val prefs = InMemoryPrefs()
            val simulator = DebugHealthSimulator(
                healthMetricRepository = healthRepo,
                preferencesRepository = prefs,
                currentDateProvider = currentDateProvider,
                currentTimeProvider = currentTimeProvider,
                zoneId = ZoneOffset.UTC,
                overrideStore = overrideStore
            )

            simulator.setSimulationMode(DebugHealthSimulationMode.NO_PERMISSION)
            assertEquals(DebugHealthSimulationMode.NO_PERMISSION, overrideStore.mode.value)
            assertEquals(
                "DEBUG • Saúde: SEM PERM",
                formatActiveOverridesBanner(null, null, DebugCloudBackupMode.REAL, overrideStore.mode.value)
            )

            val loaded = simulator.loadStaleHealthScenario()
            assertEquals(28, loaded)
            assertEquals(DebugHealthSimulationMode.STALE, overrideStore.mode.value)
            val latestEpochDay = healthRepo.observeAll().first().maxOf { it.dateEpochDay }
            assertEquals(today.minusDays(DebugHealthSimulator.STALE_DAYS_BACK).toEpochDay(), latestEpochDay)
            val freshness = HealthInsightsCalculator.calculateHydrationFreshness(
                metrics = healthRepo.observeAll().first(),
                today = today
            )
            assertTrue(freshness.isStale)

            simulator.clearHealthDataOnly()
            assertEquals(DebugHealthSimulationMode.REAL, overrideStore.mode.value)
            assertNull(formatActiveOverridesBanner(null, null, DebugCloudBackupMode.REAL, overrideStore.mode.value))
        }

    private class InMemoryPrefs : PreferencesRepository {
        private val theme = MutableStateFlow(ThemeMode.DARK)
        private val workout = MutableStateFlow(WorkoutPreferences())
        private val healthSync = MutableStateFlow<Long?>(null)
        private val backfillCompleted = MutableStateFlow(false)
        override val themeMode: Flow<ThemeMode> = theme
        override val workoutPreferences: Flow<WorkoutPreferences> = workout
        override val healthConnectLastSyncEpochMs: Flow<Long?> = healthSync
        override val healthConnectInitialBackfillCompleted: Flow<Boolean> = backfillCompleted
        override suspend fun setThemeMode(mode: ThemeMode) { theme.value = mode }
        override suspend fun setKeepScreenOn(enabled: Boolean) { workout.value = workout.value.copy(keepScreenOn = enabled) }
        override suspend fun setHapticFeedbackEnabled(enabled: Boolean) { workout.value = workout.value.copy(hapticFeedbackEnabled = enabled) }
        override suspend fun setAutoStartRestTimer(enabled: Boolean) { workout.value = workout.value.copy(autoStartRestTimer = enabled) }
        override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) { workout.value = workout.value.copy(restTimerVibrationEnabled = enabled) }
        override suspend fun setHealthConnectLastSyncEpochMs(epochMs: Long?) { healthSync.value = epochMs }
        override suspend fun setHealthConnectInitialBackfillCompleted(completed: Boolean) { backfillCompleted.value = completed }
    }
}
