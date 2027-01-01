package com.gymslut.app.debugtools

import com.gymslut.app.core.notification.RestAlertNotifier
import com.gymslut.app.core.notification.RestTimerServiceController
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.data.local.dao.BackupDao
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import com.gymslut.app.data.local.entity.WorkoutExerciseEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.repository.BodyWeightRepository
import com.gymslut.app.data.repository.WaistMeasurementRepository
import com.gymslut.app.feature.workout.ElapsedTimeProvider
import com.gymslut.app.feature.workout.RestTimerSessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class DebugDataManagerTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun applyPresetAndResetsUpdateStoreCancelTimerAndRefreshViewModel() = runTest(testDispatcher) {
        val dao = InMemoryBackupDao()
        val prefs = InMemoryPreferencesRepository(
            initialTheme = ThemeMode.LIGHT,
            initialWorkout = WorkoutPreferences(keepScreenOn = false)
        )
        var serviceReconcileRequests = 0
        val notifier = object : RestAlertNotifier {
            override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) = Unit
            override fun cancelNotification() = Unit
        }
        val timerManager = RestTimerSessionManager(
            elapsedTimeProvider = ElapsedTimeProvider { 1_000L },
            preferencesRepository = prefs,
            restAlertNotifier = notifier,
            serviceController = object : RestTimerServiceController {
                override fun start() { serviceReconcileRequests++ }
                override fun stop() = Unit
            },
            scope = TestScope(testDispatcher)
        )

        val simulatedWeightStore = DebugSimulatedWeightStore.inMemory()
        val simulatedWaistStore = DebugSimulatedWaistStore.inMemory()
        val weightRepo = NoOpBodyWeightRepository()
        val waistRepo = NoOpWaistMeasurementRepository()
        val dateProvider = CurrentDateProvider { LocalDate.of(2026, 11, 29) }
        val weightSimulator = DebugWeightSimulator(
            bodyWeightRepository = weightRepo,
            currentDateProvider = dateProvider,
            simulatedWeightStore = simulatedWeightStore
        )
        val waistSimulator = DebugWaistSimulator(
            waistMeasurementRepository = waistRepo,
            currentDateProvider = dateProvider,
            simulatedWaistStore = simulatedWaistStore
        )
        var schedulerCancelled = 0
        var schedulerNextResult = true
        var cloudPrefsResetCount = 0
        val fakeScheduler = object : com.gymslut.app.core.cloud.CloudBackupScheduler {
            override suspend fun schedulePostWorkoutBackup(): Boolean = schedulerNextResult
            override suspend fun syncPeriodicSchedule() = Unit
            override fun cancelAll() { schedulerCancelled++ }
        }
        val fakeCloudPrefs = object : com.gymslut.app.core.cloud.CloudBackupPreferencesStore {
            private val s = MutableStateFlow(com.gymslut.app.core.cloud.CloudBackupSettings())
            private val st = MutableStateFlow(com.gymslut.app.core.cloud.CloudBackupStatus())
            override val settings: Flow<com.gymslut.app.core.cloud.CloudBackupSettings> = s
            override val status: Flow<com.gymslut.app.core.cloud.CloudBackupStatus> = st
            override suspend fun getSettings() = s.value
            override suspend fun setAutoBackupEnabled(enabled: Boolean) { s.value = s.value.copy(autoBackupEnabled = enabled) }
            override suspend fun setWifiOnly(wifiOnly: Boolean) { s.value = s.value.copy(wifiOnly = wifiOnly) }
            override suspend fun setRetentionCount(count: Int) { s.value = s.value.copy(retentionCount = count) }
            override suspend fun updateStatus(status: com.gymslut.app.core.cloud.CloudBackupStatus) { st.value = status }
            override suspend fun clearStatus() { st.value = com.gymslut.app.core.cloud.CloudBackupStatus() }
            override suspend fun resetToDefaults() {
                cloudPrefsResetCount++
                s.value = com.gymslut.app.core.cloud.CloudBackupSettings()
                st.value = com.gymslut.app.core.cloud.CloudBackupStatus()
            }
        }
        val credentialsStore = com.gymslut.app.core.cloud.R2CredentialsStore(
            com.gymslut.app.core.cloud.InMemorySharedPreferences(),
            com.gymslut.app.core.cloud.PassThroughCipher()
        )
        val cloudOverrideStore = DebugCloudBackupOverrideStore(com.gymslut.app.core.cloud.InMemorySharedPreferences())
        val debugCloudClient = DebugCloudBackupClient(
            cacheRootDir = java.nio.file.Files.createTempDirectory("debug-r2-test").toFile(),
            realClient = com.gymslut.app.core.cloud.R2S3Client(),
            overrideStore = cloudOverrideStore,
            ioDispatcher = testDispatcher
        )
        val cloudBackupManager = com.gymslut.app.core.cloud.CloudBackupManager(
            cacheRootDir = java.nio.file.Files.createTempDirectory("debug-backup-cache").toFile(),
            credentialsStore = credentialsStore,
            cloudClient = debugCloudClient,
            backupRepository = com.gymslut.app.core.cloud.FakeBackupRepository(),
            preferencesStore = fakeCloudPrefs,
            clockEpochMs = { 1_796_558_400_000L }
        )
        val manager = DebugDataManager(
            backupDao = dao,
            preferencesRepository = prefs,
            currentDateProvider = dateProvider,
            restTimerSessionManager = timerManager,
            datasetGenerator = DebugMockDatasetGenerator(),
            simulatedWeightStore = simulatedWeightStore,
            simulatedWaistStore = simulatedWaistStore,
            debugCloudBackupClient = debugCloudClient,
            r2CredentialsStore = credentialsStore,
            cloudBackupPreferencesStore = fakeCloudPrefs,
            cloudBackupScheduler = fakeScheduler,
            ioDispatcher = testDispatcher
        )
        val viewModel = DebugToolsViewModel(
            diagnosticsRepository = DebugDiagnosticsRepository(
                backupDao = dao,
                preferencesRepository = prefs,
                restTimerSessionManager = timerManager,
                r2CredentialsStore = credentialsStore,
                cloudPreferencesStore = fakeCloudPrefs,
                cloudOverrideStore = cloudOverrideStore,
                debugCloudClient = debugCloudClient,
                ioDispatcher = testDispatcher
            ),
            debugDataManager = manager,
            dateOverrideStore = DebugDateOverrideStore.inMemory { LocalDate.of(2026, 11, 29) },
            timerOverrideStore = DebugTimerOverrideStore.inMemory(),
            weightSimulator = weightSimulator,
            waistSimulator = waistSimulator,
            restTimerSessionManager = timerManager,
            restAlertNotifier = notifier,
            preferencesRepository = prefs,
            cloudOverrideStore = cloudOverrideStore,
            debugCloudClient = debugCloudClient,
            r2CredentialsStore = credentialsStore,
            cloudBackupManager = cloudBackupManager,
            cloudBackupScheduler = fakeScheduler,
            ioDispatcher = testDispatcher
        )
        advanceUntilIdle()

        // Aplicar preset 3 meses
        timerManager.start("Supino", 60)
        viewModel.applyPreset(DebugMockPreset.THREE_MONTHS_HISTORY)
        advanceUntilIdle()

        assertFalse(timerManager.state.value.isActive)
        assertTrue(serviceReconcileRequests >= 2)
        assertEquals(36, viewModel.uiState.value.diagnostics.tableCounts.workoutSessions)
        assertEquals(3, viewModel.uiState.value.diagnostics.tableCounts.trainingPlans)
        assertTrue(viewModel.uiState.value.feedbackMessage!!.contains("3 Meses de Uso"))

        // Limpar apenas histórico
        viewModel.clearHistoryOnly()
        advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.diagnostics.tableCounts.workoutSessions)
        assertEquals(0, viewModel.uiState.value.diagnostics.tableCounts.sessionSets)
        assertEquals(3, viewModel.uiState.value.diagnostics.tableCounts.trainingPlans)

        // Resetar preferências
        viewModel.resetPreferences()
        advanceUntilIdle()
        assertEquals(ThemeMode.DARK, prefs.themeMode.first())
        assertEquals(WorkoutPreferences(), prefs.workoutPreferences.first())

        // Factory reset
        prefs.setThemeMode(ThemeMode.LIGHT)
        prefs.setGamificationEnabled(false)
        viewModel.factoryReset()
        advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.diagnostics.tableCounts.trainingPlans)
        assertEquals(ThemeMode.DARK, prefs.themeMode.first())
        assertEquals(true, prefs.gamificationEnabled.first())
        assertEquals("Reset de fábrica concluído.", viewModel.uiState.value.feedbackMessage)

        // Controles de data, timer, alerta e peso simulado no ViewModel
        viewModel.selectDayOfWeek(3)
        assertTrue(viewModel.uiState.value.feedbackMessage!!.contains("Data simulada:"))
        viewModel.shiftDateDays(2)
        viewModel.clearDateOverride()
        assertEquals("Usando data real do aparelho.", viewModel.uiState.value.feedbackMessage)

        viewModel.setTimerOverride(15)
        advanceUntilIdle()
        assertEquals(15, viewModel.uiState.value.timerOverrideSeconds)
        viewModel.setTimerOverride(null)
        advanceUntilIdle()
        assertEquals(null, viewModel.uiState.value.timerOverrideSeconds)

        viewModel.startTestTimer5s()
        assertTrue(timerManager.state.value.isActive)
        viewModel.cancelActiveTimer()
        assertFalse(timerManager.state.value.isActive)
        viewModel.triggerAlertNow()
        advanceUntilIdle()

        viewModel.insertQuickWeight("abc")
        viewModel.insertQuickWeight("78.5")
        advanceUntilIdle()
        viewModel.loadEightDayWeightScenario()
        advanceUntilIdle()
        viewModel.clearSimulatedWeights()
        advanceUntilIdle()

        viewModel.insertQuickWaist("abc")
        viewModel.insertQuickWaist("82.5")
        advanceUntilIdle()
        viewModel.loadEightDayWaistScenario()
        advanceUntilIdle()
        viewModel.clearSimulatedWaistMeasurements()
        advanceUntilIdle()

        viewModel.setCloudBackupMode(DebugCloudBackupMode.MOCK_SUCCESS)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.feedbackMessage!!.contains("Modo R2 Debug:"))

        viewModel.enqueueCloudBackupWorker()
        advanceUntilIdle()
        schedulerNextResult = false
        viewModel.enqueueCloudBackupWorker()
        advanceUntilIdle()
        assertTrue(schedulerCancelled >= 1)
        assertTrue(cloudPrefsResetCount >= 1)

        viewModel.applyMockCloudCredentials()
        advanceUntilIdle()
        assertTrue(credentialsStore.getConfig() != null)
        assertEquals(DebugCloudBackupMode.MOCK_SUCCESS, viewModel.uiState.value.cloudBackupMode)

        viewModel.runCloudBackupDirect()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.feedbackMessage!!.contains("Backup R2 concluído:"))

        viewModel.clearFakeCloudBucket()
        advanceUntilIdle()
        assertEquals("Bucket simulado R2 limpo.", viewModel.uiState.value.feedbackMessage)

        val r2Cfg = credentialsStore.getConfig()!!
        val tmpDownload = java.io.File.createTempFile("debug-dl-", ".zip")
        try {
            cloudOverrideStore.setMode(DebugCloudBackupMode.MOCK_SUCCESS)
            val missingDl = runCatching { debugCloudClient.downloadObject(r2Cfg, "missing.zip", tmpDownload) }
            assertTrue(missingDl.isFailure)

            for (mode in listOf(DebugCloudBackupMode.MOCK_NETWORK_ERROR, DebugCloudBackupMode.MOCK_AUTH_ERROR)) {
                cloudOverrideStore.setMode(mode)
                assertTrue(runCatching { debugCloudClient.listObjects(r2Cfg, "gymslut-debug/") }.isFailure)
                assertTrue(runCatching { debugCloudClient.downloadObject(r2Cfg, "k.zip", tmpDownload) }.isFailure)
                assertTrue(runCatching { debugCloudClient.deleteObject(r2Cfg, "k.zip") }.isFailure)
            }
        } finally {
            tmpDownload.delete()
        }

        viewModel.factoryReset()
        advanceUntilIdle()
        assertTrue(credentialsStore.getConfig() == null)

        assertFalse(com.gymslut.app.core.cloud.NoOpCloudBackupScheduler.schedulePostWorkoutBackup())
        com.gymslut.app.core.cloud.NoOpCloudBackupScheduler.syncPeriodicSchedule()
        com.gymslut.app.core.cloud.NoOpCloudBackupScheduler.cancelAll()

        assertTrue(viewModel.buildClipboardReport().isNotBlank())
        viewModel.reportCopiedToClipboard()
        assertEquals("Resumo de diagnóstico copiado.", viewModel.uiState.value.feedbackMessage)
        viewModel.clearFeedback()
        assertEquals(null, viewModel.uiState.value.feedbackMessage)
    }

    @Test
    fun viewModelReportsErrorWhenPresetActionThrows() = runTest(testDispatcher) {
        val failingDao = object : InMemoryBackupDao() {
            override suspend fun clearSessionSets() {
                throw IllegalStateException("falha no disco")
            }
        }
        val prefs = InMemoryPreferencesRepository()
        val notifier = object : RestAlertNotifier {
            override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) = Unit
            override fun cancelNotification() = Unit
        }
        val timerManager = RestTimerSessionManager(
            elapsedTimeProvider = ElapsedTimeProvider { 0L },
            preferencesRepository = prefs,
            restAlertNotifier = notifier,
            serviceController = object : RestTimerServiceController {
                override fun start() = Unit
                override fun stop() = Unit
            },
            scope = TestScope(testDispatcher)
        )
        val simulatedWeightStore = DebugSimulatedWeightStore.inMemory()
        val simulatedWaistStore = DebugSimulatedWaistStore.inMemory()
        val dateProvider = CurrentDateProvider { LocalDate.of(2026, 11, 29) }
        val weightSimulator = DebugWeightSimulator(
            bodyWeightRepository = NoOpBodyWeightRepository(),
            currentDateProvider = dateProvider,
            simulatedWeightStore = simulatedWeightStore
        )
        val waistSimulator = DebugWaistSimulator(
            waistMeasurementRepository = NoOpWaistMeasurementRepository(),
            currentDateProvider = dateProvider,
            simulatedWaistStore = simulatedWaistStore
        )
        val manager = DebugDataManager(
            backupDao = failingDao,
            preferencesRepository = prefs,
            currentDateProvider = dateProvider,
            restTimerSessionManager = timerManager,
            datasetGenerator = DebugMockDatasetGenerator(),
            simulatedWeightStore = simulatedWeightStore,
            simulatedWaistStore = simulatedWaistStore,
            ioDispatcher = testDispatcher
        )
        val viewModel = DebugToolsViewModel(
            diagnosticsRepository = DebugDiagnosticsRepository(failingDao, prefs, timerManager, ioDispatcher = testDispatcher),
            debugDataManager = manager,
            dateOverrideStore = DebugDateOverrideStore.inMemory { LocalDate.of(2026, 11, 29) },
            timerOverrideStore = DebugTimerOverrideStore.inMemory(),
            weightSimulator = weightSimulator,
            waistSimulator = waistSimulator,
            restTimerSessionManager = timerManager,
            restAlertNotifier = notifier,
            preferencesRepository = prefs
        )
        advanceUntilIdle()

        viewModel.clearHistoryOnly()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isBusy)
        assertTrue(viewModel.uiState.value.feedbackMessage!!.contains("falha no disco"))
    }

    @Test
    fun refreshDiagnosticsReportsErrorWhenSnapshotLoadThrows() = runTest(testDispatcher) {
        val snapshotFailingDao = object : InMemoryBackupDao() {
            override suspend fun getAllEquipment(): List<EquipmentEntity> {
                throw IllegalStateException("erro ao ler diagnostico")
            }
        }
        val prefs = InMemoryPreferencesRepository()
        val notifier = object : RestAlertNotifier {
            override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) = Unit
            override fun cancelNotification() = Unit
        }
        val timerManager = RestTimerSessionManager(
            elapsedTimeProvider = ElapsedTimeProvider { 0L },
            preferencesRepository = prefs,
            restAlertNotifier = notifier,
            serviceController = object : RestTimerServiceController {
                override fun start() = Unit
                override fun stop() = Unit
            },
            scope = TestScope(testDispatcher)
        )
        val simulatedWeightStore = DebugSimulatedWeightStore.inMemory()
        val simulatedWaistStore = DebugSimulatedWaistStore.inMemory()
        val dateProvider = CurrentDateProvider { LocalDate.of(2026, 11, 29) }
        val manager = DebugDataManager(
            backupDao = snapshotFailingDao,
            preferencesRepository = prefs,
            currentDateProvider = dateProvider,
            restTimerSessionManager = timerManager,
            datasetGenerator = DebugMockDatasetGenerator(),
            simulatedWeightStore = simulatedWeightStore,
            simulatedWaistStore = simulatedWaistStore,
            ioDispatcher = testDispatcher
        )
        val viewModel = DebugToolsViewModel(
            diagnosticsRepository = DebugDiagnosticsRepository(snapshotFailingDao, prefs, timerManager, ioDispatcher = testDispatcher),
            debugDataManager = manager,
            dateOverrideStore = DebugDateOverrideStore.inMemory { LocalDate.of(2026, 11, 29) },
            timerOverrideStore = DebugTimerOverrideStore.inMemory(),
            weightSimulator = DebugWeightSimulator(NoOpBodyWeightRepository(), dateProvider, simulatedWeightStore),
            waistSimulator = DebugWaistSimulator(NoOpWaistMeasurementRepository(), dateProvider, simulatedWaistStore),
            restTimerSessionManager = timerManager,
            restAlertNotifier = notifier,
            preferencesRepository = prefs
        )
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.feedbackMessage!!.contains("erro ao ler diagnostico"))
    }

    @Test
    fun mealDebugActions_restoreFoodsVariantsAndDemoPlan() = runTest(testDispatcher) {
        val dao = InMemoryBackupDao()
        val prefs = InMemoryPreferencesRepository()
        val notifier = object : RestAlertNotifier {
            override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) = Unit
            override fun cancelNotification() = Unit
        }
        val timerManager = RestTimerSessionManager(
            elapsedTimeProvider = ElapsedTimeProvider { 0L },
            preferencesRepository = prefs,
            restAlertNotifier = notifier,
            serviceController = object : RestTimerServiceController {
                override fun start() = Unit
                override fun stop() = Unit
            },
            scope = backgroundScope
        )
        val dateProvider = CurrentDateProvider { LocalDate.of(2026, 11, 29) }
        val manager = DebugDataManager(
            backupDao = dao,
            preferencesRepository = prefs,
            currentDateProvider = dateProvider,
            restTimerSessionManager = timerManager,
            datasetGenerator = DebugMockDatasetGenerator(),
            simulatedWeightStore = DebugSimulatedWeightStore.inMemory(),
            simulatedWaistStore = DebugSimulatedWaistStore.inMemory(),
            ioDispatcher = testDispatcher
        )

        assertEquals(150, manager.restoreDefaultFoods())
        assertEquals(0, manager.restoreDefaultFoods())
        assertEquals(2, manager.addTestFoodVariants())
        assertEquals(152, dao.getAllFoodItems().size)

        val planId = manager.loadDemoMealPlan()
        assertTrue(planId > 0L)
        assertEquals(1, dao.getAllMealPlans().size)
        assertEquals(5, dao.getAllMealSlots().size)
        assertTrue(dao.getAllMealOptions().size >= 8)
        assertTrue(dao.getAllMealDaySchedules().size >= 35)
        val demoCheckIns = dao.getAllMealCheckIns().filter { it.mealPlanId == planId }
        assertTrue(demoCheckIns.size >= 14)
        assertEquals(
            java.time.LocalDate.of(2026, 11, 16).toEpochDay(),
            demoCheckIns.minOf { it.dateEpochDay }
        )
        assertEquals(
            java.time.LocalDate.of(2026, 11, 29).toEpochDay(),
            demoCheckIns.maxOf { it.dateEpochDay }
        )
        assertEquals(2_300.0, dao.getAllMealPlans().single().targetKcal!!, 0.001)
        assertEquals(165.0, dao.getAllMealPlans().single().targetProteinGrams!!, 0.001)
        assertEquals(
            com.gymslut.app.data.local.entity.NutritionGoal.MAINTENANCE,
            dao.getMetabolicProfile()?.goal
        )

        val priceCount = manager.populateSampleFoodPrices()
        assertEquals(10, priceCount)
        assertEquals(10, dao.getAllFoodPrices().size)
    }

    @Test
    fun academyDebugActions_populateAllStatesAndResetIsolatedWithoutTouchingOtherTables() = runTest(testDispatcher) {
        val dao = InMemoryBackupDao()
        val prefs = InMemoryPreferencesRepository()
        val notifier = object : RestAlertNotifier {
            override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) = Unit
            override fun cancelNotification() = Unit
        }
        val timerManager = RestTimerSessionManager(
            elapsedTimeProvider = ElapsedTimeProvider { 0L },
            preferencesRepository = prefs,
            restAlertNotifier = notifier,
            serviceController = object : RestTimerServiceController {
                override fun start() = Unit
                override fun stop() = Unit
            },
            scope = backgroundScope
        )
        val dateStore = DebugDateOverrideStore.inMemory { LocalDate.of(2026, 12, 19) }
        val dateProvider = DebugCurrentDateProvider(dateStore)
        val timeProvider = DebugCurrentTimeProvider(
            dateOverrideStore = dateStore,
            systemClock = java.time.Clock.fixed(
                java.time.Instant.parse("2026-12-19T12:00:00Z"),
                java.time.ZoneOffset.UTC
            )
        )
        val simulatedWeightStore = DebugSimulatedWeightStore.inMemory()
        val simulatedWaistStore = DebugSimulatedWaistStore.inMemory()
        val manager = DebugDataManager(
            backupDao = dao,
            preferencesRepository = prefs,
            currentDateProvider = dateProvider,
            restTimerSessionManager = timerManager,
            datasetGenerator = DebugMockDatasetGenerator(),
            simulatedWeightStore = simulatedWeightStore,
            simulatedWaistStore = simulatedWaistStore,
            ioDispatcher = testDispatcher,
            currentTimeProvider = timeProvider
        )
        val viewModel = DebugToolsViewModel(
            diagnosticsRepository = DebugDiagnosticsRepository(
                backupDao = dao,
                preferencesRepository = prefs,
                restTimerSessionManager = timerManager,
                ioDispatcher = testDispatcher,
                currentTimeProvider = timeProvider
            ),
            debugDataManager = manager,
            dateOverrideStore = dateStore,
            timerOverrideStore = DebugTimerOverrideStore.inMemory(),
            weightSimulator = DebugWeightSimulator(NoOpBodyWeightRepository(), dateProvider, simulatedWeightStore),
            waistSimulator = DebugWaistSimulator(NoOpWaistMeasurementRepository(), dateProvider, simulatedWaistStore),
            restTimerSessionManager = timerManager,
            restAlertNotifier = notifier,
            preferencesRepository = prefs,
            ioDispatcher = testDispatcher
        )
        advanceUntilIdle()

        // Popula dados de treino e dieta antes para garantir que a Academy é isolada
        manager.applyPreset(DebugMockPreset.THREE_MONTHS_HISTORY)
        manager.loadDemoMealPlan()
        val equipmentCountBefore = dao.getAllEquipment().size
        val exerciseCountBefore = dao.getAllExercises().size
        val planCountBefore = dao.getAllPlans().size
        val sessionCountBefore = dao.getAllSessions().size
        val mealPlanCountBefore = dao.getAllMealPlans().size
        assertTrue(equipmentCountBefore > 0)
        assertTrue(planCountBefore > 0)
        assertTrue(mealPlanCountBefore > 0)

        // Popular dataset da Gym Academy via ViewModel
        viewModel.populateAcademyDataset()
        advanceUntilIdle()

        val cards = dao.getAllAcademyCards()
        val logs = dao.getAllAcademyReviewLogs()
        val nowMs = timeProvider.nowEpochMs()
        val activeCards = cards.filter { it.status == com.gymslut.app.data.local.entity.AcademyCardStatus.ACTIVE }
        val archivedCards = cards.filter { it.status == com.gymslut.app.data.local.entity.AcademyCardStatus.ARCHIVED }
        assertTrue(activeCards.any { it.state == com.gymslut.app.core.academy.fsrs.AcademyCardState.NEW })
        assertTrue(activeCards.any {
            it.state == com.gymslut.app.core.academy.fsrs.AcademyCardState.REVIEW && it.dueEpochMs <= nowMs
        })
        assertTrue(activeCards.any {
            it.state == com.gymslut.app.core.academy.fsrs.AcademyCardState.REVIEW && it.dueEpochMs > nowMs
        })
        assertTrue(activeCards.any { it.state == com.gymslut.app.core.academy.fsrs.AcademyCardState.LEARNING })
        assertTrue(activeCards.any {
            it.state == com.gymslut.app.core.academy.fsrs.AcademyCardState.RELEARNING && it.lapses >= 1
        })
        assertEquals(1, archivedCards.size)
        assertTrue(logs.isNotEmpty())
        val cardIds = cards.map { it.id }.toSet()
        assertTrue(logs.all { it.cardId in cardIds })

        val diag = viewModel.uiState.value.diagnostics.academy
        assertEquals(activeCards.size, diag.activeCards)
        assertEquals(1, diag.archivedCards)
        assertTrue(diag.dueNowCards > 0)
        assertEquals(logs.size, diag.totalReviews)
        assertTrue(viewModel.uiState.value.feedbackMessage!!.contains("Dataset Gym Academy populado"))

        // Reset isolado da Gym Academy limpa apenas academy_cards e academy_review_logs
        viewModel.resetAcademyOnly()
        advanceUntilIdle()

        assertTrue(dao.getAllAcademyCards().isEmpty())
        assertTrue(dao.getAllAcademyReviewLogs().isEmpty())
        assertEquals(0, viewModel.uiState.value.diagnostics.academy.totalCards)
        assertEquals(0, viewModel.uiState.value.diagnostics.academy.totalReviews)
        assertEquals(equipmentCountBefore, dao.getAllEquipment().size)
        assertEquals(exerciseCountBefore, dao.getAllExercises().size)
        assertEquals(planCountBefore, dao.getAllPlans().size)
        assertEquals(sessionCountBefore, dao.getAllSessions().size)
        assertEquals(mealPlanCountBefore, dao.getAllMealPlans().size)
        assertTrue(viewModel.uiState.value.feedbackMessage!!.contains("Dados da Gym Academy limpos"))
    }

    @Test
    fun gamificationPresetPersistsDietAndAcademyAndFactoryResetClearsAll() = runTest(testDispatcher) {
        val dao = InMemoryBackupDao()
        val prefs = InMemoryPreferencesRepository()
        val notifier = object : RestAlertNotifier {
            override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) = Unit
            override fun cancelNotification() = Unit
        }
        val timerManager = RestTimerSessionManager(
            elapsedTimeProvider = ElapsedTimeProvider { 0L },
            preferencesRepository = prefs,
            restAlertNotifier = notifier,
            serviceController = object : RestTimerServiceController {
                override fun start() = Unit
                override fun stop() = Unit
            },
            scope = backgroundScope
        )
        val manager = DebugDataManager(
            backupDao = dao,
            preferencesRepository = prefs,
            currentDateProvider = CurrentDateProvider { LocalDate.of(2026, 12, 19) },
            restTimerSessionManager = timerManager,
            datasetGenerator = DebugMockDatasetGenerator(),
            simulatedWeightStore = DebugSimulatedWeightStore.inMemory(),
            simulatedWaistStore = DebugSimulatedWaistStore.inMemory(),
            ioDispatcher = testDispatcher
        )

        manager.applyPreset(DebugMockPreset.GAMIFICATION_CONSISTENCY_SHOWCASE)

        assertTrue(dao.getAllSessions().isNotEmpty())
        assertTrue(dao.getAllBodyWeights().isNotEmpty())
        assertTrue(dao.getAllWaistMeasurements().isNotEmpty())
        assertTrue(dao.getAllFoodItems().isNotEmpty())
        assertEquals(1, dao.getAllMealPlans().size)
        assertTrue(dao.getAllMealSlots().isNotEmpty())
        assertTrue(dao.getAllMealOptions().isNotEmpty())
        assertTrue(dao.getAllMealOptionItems().isNotEmpty())
        assertTrue(dao.getAllMealDaySchedules().isNotEmpty())
        assertTrue(dao.getAllMealCheckIns().isNotEmpty())
        assertTrue(dao.getAllAcademyCards().isNotEmpty())
        assertTrue(dao.getAllAcademyReviewLogs().isNotEmpty())

        prefs.setGamificationEnabled(false)
        manager.factoryReset()

        assertTrue(dao.getAllPlans().isEmpty())
        assertTrue(dao.getAllSessions().isEmpty())
        assertTrue(dao.getAllBodyWeights().isEmpty())
        assertTrue(dao.getAllWaistMeasurements().isEmpty())
        assertTrue(dao.getAllFoodItems().isEmpty())
        assertTrue(dao.getAllMealPlans().isEmpty())
        assertTrue(dao.getAllMealCheckIns().isEmpty())
        assertTrue(dao.getAllAcademyCards().isEmpty())
        assertTrue(dao.getAllAcademyReviewLogs().isEmpty())
        assertTrue(prefs.gamificationEnabled.first())
    }

    @Test
    fun factoryReset_clearsDailyHealthMetricsAndLastSyncEpochMs() = runTest(testDispatcher) {
        val dao = InMemoryBackupDao()
        val prefs = InMemoryPreferencesRepository()
        val notifier = object : RestAlertNotifier {
            override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) = Unit
            override fun cancelNotification() = Unit
        }
        val timerManager = RestTimerSessionManager(
            elapsedTimeProvider = ElapsedTimeProvider { 1_000L },
            preferencesRepository = prefs,
            restAlertNotifier = notifier,
            serviceController = object : RestTimerServiceController {
                override fun start() = Unit
                override fun stop() = Unit
            },
            scope = TestScope(testDispatcher)
        )
        val manager = DebugDataManager(
            backupDao = dao,
            preferencesRepository = prefs,
            currentDateProvider = CurrentDateProvider { LocalDate.of(2026, 12, 20) },
            restTimerSessionManager = timerManager,
            datasetGenerator = DebugMockDatasetGenerator(),
            simulatedWeightStore = DebugSimulatedWeightStore.inMemory(),
            simulatedWaistStore = DebugSimulatedWaistStore.inMemory(),
            ioDispatcher = testDispatcher
        )

        val todayEpochDay = LocalDate.of(2026, 12, 20).toEpochDay()
        dao.insertDailyHealthMetrics(
            listOf(
                com.gymslut.app.data.local.entity.DailyHealthMetricEntity(
                    dateEpochDay = todayEpochDay,
                    sleepDurationMinutes = 450,
                    stepsCount = 8_200,
                    hydrationMl = 2_600,
                    syncedAtEpochMs = 1_797_724_800_000L
                )
            )
        )
        prefs.setHealthConnectLastSyncEpochMs(1_797_724_800_000L)
        prefs.setHealthConnectInitialBackfillCompleted(true)
        assertEquals(1, dao.getAllDailyHealthMetrics().size)
        assertEquals(1_797_724_800_000L, prefs.healthConnectLastSyncEpochMs.first())
        assertTrue(prefs.healthConnectInitialBackfillCompleted.first())

        manager.factoryReset()

        assertTrue(dao.getAllDailyHealthMetrics().isEmpty())
        assertEquals(null, prefs.healthConnectLastSyncEpochMs.first())
        assertFalse(prefs.healthConnectInitialBackfillCompleted.first())
    }

    @Test
    fun factoryReset_clearsUsageEvents_andApplyPresetPreservesByDefault() = runTest(testDispatcher) {
        val dao = InMemoryBackupDao()
        val prefs = InMemoryPreferencesRepository()
        val notifier = object : RestAlertNotifier {
            override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) = Unit
            override fun cancelNotification() = Unit
        }
        val timerManager = RestTimerSessionManager(
            elapsedTimeProvider = ElapsedTimeProvider { 1_000L },
            preferencesRepository = prefs,
            restAlertNotifier = notifier,
            serviceController = object : RestTimerServiceController {
                override fun start() = Unit
                override fun stop() = Unit
            },
            scope = TestScope(testDispatcher)
        )
        val manager = DebugDataManager(
            backupDao = dao,
            preferencesRepository = prefs,
            currentDateProvider = CurrentDateProvider { LocalDate.of(2026, 12, 20) },
            restTimerSessionManager = timerManager,
            datasetGenerator = DebugMockDatasetGenerator(),
            simulatedWeightStore = DebugSimulatedWeightStore.inMemory(),
            simulatedWaistStore = DebugSimulatedWaistStore.inMemory(),
            ioDispatcher = testDispatcher
        )

        dao.insertUsageEvents(
            listOf(
                com.gymslut.app.data.local.entity.UsageEventEntity(
                    eventType = "screen.today.opened",
                    occurredAtEpochMs = 1_797_724_800_000L
                )
            )
        )
        assertEquals(1, dao.getAllUsageEvents().size)

        manager.applyPreset(DebugMockPreset.EMPTY_FRESH)
        assertEquals(1, dao.getAllUsageEvents().size)

        manager.factoryReset()
        assertTrue(dao.getAllUsageEvents().isEmpty())
    }

    @Test
    fun seedTelemetrySixMonths_andClearTelemetryOnly_onlyTouchUsageEvents() = runTest(testDispatcher) {
        val dao = InMemoryBackupDao()
        val prefs = InMemoryPreferencesRepository()
        val notifier = object : RestAlertNotifier {
            override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) = Unit
            override fun cancelNotification() = Unit
        }
        val timerManager = RestTimerSessionManager(
            elapsedTimeProvider = ElapsedTimeProvider { 1_000L },
            preferencesRepository = prefs,
            restAlertNotifier = notifier,
            serviceController = object : RestTimerServiceController {
                override fun start() = Unit
                override fun stop() = Unit
            },
            scope = TestScope(testDispatcher)
        )
        val manager = DebugDataManager(
            backupDao = dao,
            preferencesRepository = prefs,
            currentDateProvider = CurrentDateProvider { LocalDate.of(2026, 12, 20) },
            restTimerSessionManager = timerManager,
            datasetGenerator = DebugMockDatasetGenerator(),
            simulatedWeightStore = DebugSimulatedWeightStore.inMemory(),
            simulatedWaistStore = DebugSimulatedWaistStore.inMemory(),
            ioDispatcher = testDispatcher
        )

        val inserted = manager.seedTelemetrySixMonths()
        assertTrue(inserted > 100)
        assertEquals(inserted, dao.getAllUsageEvents().size)
        assertTrue(dao.getAllPlans().isEmpty())

        manager.clearTelemetryOnly()
        assertTrue(dao.getAllUsageEvents().isEmpty())
    }

    @Test
    fun factoryReset_clearsDateTimerAndCloudBackupOverrideStoresBeforeApplyingPreset() = runTest(testDispatcher) {
        val dao = InMemoryBackupDao()
        val prefs = InMemoryPreferencesRepository()
        val notifier = object : RestAlertNotifier {
            override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) = Unit
            override fun cancelNotification() = Unit
        }
        val timerManager = RestTimerSessionManager(
            elapsedTimeProvider = ElapsedTimeProvider { 1_000L },
            preferencesRepository = prefs,
            restAlertNotifier = notifier,
            serviceController = object : RestTimerServiceController {
                override fun start() = Unit
                override fun stop() = Unit
            },
            scope = TestScope(testDispatcher)
        )
        val systemToday = LocalDate.of(2026, 12, 20)
        val overrideDate = LocalDate.of(2027, 1, 15)
        val dateOverrideStore = DebugDateOverrideStore.inMemory(systemDateProvider = { systemToday })
        val timerOverrideStore = DebugTimerOverrideStore.inMemory()
        val cloudOverrideStore = DebugCloudBackupOverrideStore(
            com.gymslut.app.core.cloud.InMemorySharedPreferences()
        )
        dateOverrideStore.setDate(overrideDate)
        timerOverrideStore.setOverrideSeconds(10)
        cloudOverrideStore.setMode(DebugCloudBackupMode.MOCK_AUTH_ERROR)

        var observedDateDuringGenerate: LocalDate? = null
        val trackingDateProvider = CurrentDateProvider {
            val effective = dateOverrideStore.effectiveDate()
            observedDateDuringGenerate = effective
            effective
        }
        val manager = DebugDataManager(
            backupDao = dao,
            preferencesRepository = prefs,
            currentDateProvider = trackingDateProvider,
            restTimerSessionManager = timerManager,
            datasetGenerator = DebugMockDatasetGenerator(),
            simulatedWeightStore = DebugSimulatedWeightStore.inMemory(),
            simulatedWaistStore = DebugSimulatedWaistStore.inMemory(),
            ioDispatcher = testDispatcher,
            dateOverrideStore = dateOverrideStore,
            timerOverrideStore = timerOverrideStore,
            cloudBackupOverrideStore = cloudOverrideStore
        )

        manager.factoryReset()

        assertEquals(null, dateOverrideStore.overrideDate.value)
        assertEquals(null, timerOverrideStore.overrideSeconds.value)
        assertEquals(DebugCloudBackupMode.REAL, cloudOverrideStore.mode.value)
        assertEquals(systemToday, observedDateDuringGenerate)
    }

    private class InMemoryPreferencesRepository(
        initialTheme: ThemeMode = ThemeMode.DARK,
        initialWorkout: WorkoutPreferences = WorkoutPreferences()
    ) : PreferencesRepository {
        private val themeFlow = MutableStateFlow(initialTheme)
        private val workoutFlow = MutableStateFlow(initialWorkout)
        private val gamificationFlow = MutableStateFlow(true)
        private val healthSyncFlow = MutableStateFlow<Long?>(null)
        private val healthBackfillFlow = MutableStateFlow(false)
        override val themeMode: Flow<ThemeMode> = themeFlow
        override val workoutPreferences: Flow<WorkoutPreferences> = workoutFlow
        override val gamificationEnabled: Flow<Boolean> = gamificationFlow
        override val healthConnectLastSyncEpochMs: Flow<Long?> = healthSyncFlow
        override val healthConnectInitialBackfillCompleted: Flow<Boolean> = healthBackfillFlow
        override suspend fun setThemeMode(mode: ThemeMode) { themeFlow.value = mode }
        override suspend fun setKeepScreenOn(enabled: Boolean) { workoutFlow.value = workoutFlow.value.copy(keepScreenOn = enabled) }
        override suspend fun setHapticFeedbackEnabled(enabled: Boolean) { workoutFlow.value = workoutFlow.value.copy(hapticFeedbackEnabled = enabled) }
        override suspend fun setAutoStartRestTimer(enabled: Boolean) { workoutFlow.value = workoutFlow.value.copy(autoStartRestTimer = enabled) }
        override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) { workoutFlow.value = workoutFlow.value.copy(restTimerVibrationEnabled = enabled) }
        override suspend fun setGamificationEnabled(enabled: Boolean) { gamificationFlow.value = enabled }
        override suspend fun setHealthConnectLastSyncEpochMs(epochMs: Long?) { healthSyncFlow.value = epochMs }
        override suspend fun setHealthConnectInitialBackfillCompleted(completed: Boolean) { healthBackfillFlow.value = completed }
    }

    private open class InMemoryBackupDao : BackupDao {
        private var equipment = emptyList<EquipmentEntity>()
        private var exercises = emptyList<ExerciseEntity>()
        private var plans = emptyList<TrainingPlanEntity>()
        private var templates = emptyList<WorkoutTemplateEntity>()
        private var workoutExercises = emptyList<WorkoutExerciseEntity>()
        private var schedules = emptyList<WeeklyScheduleEntity>()
        private var sessions = emptyList<WorkoutSessionEntity>()
        private var sets = emptyList<SessionSetEntity>()
        private var bodyWeights = emptyList<BodyWeightEntity>()
        private var waistMeasurements = emptyList<WaistMeasurementEntity>()
        private var foodItems = emptyList<com.gymslut.app.data.local.entity.FoodItemEntity>()
        private var mealPlans = emptyList<com.gymslut.app.data.local.entity.MealPlanEntity>()
        private var mealSlots = emptyList<com.gymslut.app.data.local.entity.MealSlotEntity>()
        private var mealOptions = emptyList<com.gymslut.app.data.local.entity.MealOptionEntity>()
        private var mealOptionItems = emptyList<com.gymslut.app.data.local.entity.MealOptionItemEntity>()
        private var mealDaySchedules = emptyList<com.gymslut.app.data.local.entity.MealDayScheduleEntity>()
        private var mealCheckIns = emptyList<com.gymslut.app.data.local.entity.MealCheckInEntity>()
        private var reminders = emptyList<com.gymslut.app.data.local.entity.ReminderEntity>()
        private var foodPrices = emptyList<com.gymslut.app.data.local.entity.FoodPriceEntity>()
        private var shoppingPrefs = emptyList<com.gymslut.app.data.local.entity.FoodShoppingPreferenceEntity>()
        private var shoppingManuals = emptyList<com.gymslut.app.data.local.entity.ShoppingManualItemEntity>()
        private var shoppingChecks = emptyList<com.gymslut.app.data.local.entity.ShoppingCheckedStateEntity>()
        private var metabolicProfile: com.gymslut.app.data.local.entity.MetabolicProfileEntity? = null
        private var academyCards = emptyList<com.gymslut.app.data.local.entity.AcademyCardEntity>()
        private var academyReviewLogs = emptyList<com.gymslut.app.data.local.entity.AcademyReviewLogEntity>()
        private var dailyHealthMetrics = emptyList<com.gymslut.app.data.local.entity.DailyHealthMetricEntity>()
        private var hydrationEntries = emptyList<com.gymslut.app.data.local.entity.HydrationEntryEntity>()
        private var usageEvents = emptyList<com.gymslut.app.data.local.entity.UsageEventEntity>()

        override suspend fun getAllEquipment() = equipment
        override suspend fun getAllExercises() = exercises
        override suspend fun getAllPlans() = plans
        override suspend fun getAllTemplates() = templates
        override suspend fun getAllWorkoutExercises() = workoutExercises
        override suspend fun getAllWeeklySchedules() = schedules
        override suspend fun getAllSessions() = sessions
        override suspend fun getAllSessionSets() = sets
        override suspend fun getAllBodyWeights() = bodyWeights
        override suspend fun getAllWaistMeasurements() = waistMeasurements
        override suspend fun getAllFoodItems() = foodItems
        override suspend fun getAllMealPlans() = mealPlans
        override suspend fun getAllMealSlots() = mealSlots
        override suspend fun getAllMealOptions() = mealOptions
        override suspend fun getAllMealDaySchedules() = mealDaySchedules
        override suspend fun getAllMealCheckIns() = mealCheckIns
        override suspend fun getAllReminders() = reminders
        override suspend fun getMetabolicProfile() = metabolicProfile
        override suspend fun clearMetabolicProfile() { metabolicProfile = null }
        override suspend fun insertMetabolicProfile(profile: com.gymslut.app.data.local.entity.MetabolicProfileEntity) {
            metabolicProfile = profile
        }
        override suspend fun getAllAcademyCards() = academyCards
        override suspend fun getAllAcademyReviewLogs() = academyReviewLogs
        override suspend fun clearAcademyReviewLogs() { academyReviewLogs = emptyList() }
        override suspend fun clearAcademyCards() { academyCards = emptyList() }
        override suspend fun insertAcademyCards(items: List<com.gymslut.app.data.local.entity.AcademyCardEntity>) { academyCards = items }
        override suspend fun insertAcademyReviewLogs(items: List<com.gymslut.app.data.local.entity.AcademyReviewLogEntity>) { academyReviewLogs = items }
        override suspend fun getAllDailyHealthMetrics() = dailyHealthMetrics
        override suspend fun getAllHydrationEntries() = hydrationEntries
        override suspend fun clearHydrationEntries() { hydrationEntries = emptyList() }
        override suspend fun insertHydrationEntries(items: List<com.gymslut.app.data.local.entity.HydrationEntryEntity>) { hydrationEntries = items }
        override suspend fun getAllUsageEvents() = usageEvents
        override suspend fun clearUsageEvents() { usageEvents = emptyList() }
        override suspend fun insertUsageEvents(items: List<com.gymslut.app.data.local.entity.UsageEventEntity>) { usageEvents = items }
        override suspend fun clearDailyHealthMetrics() { dailyHealthMetrics = emptyList() }
        override suspend fun insertDailyHealthMetrics(items: List<com.gymslut.app.data.local.entity.DailyHealthMetricEntity>) { dailyHealthMetrics = items }
        override suspend fun clearReminders() { reminders = emptyList() }
        override suspend fun insertReminders(items: List<com.gymslut.app.data.local.entity.ReminderEntity>) { reminders = items }
        override suspend fun clearMealDaySchedules() { mealDaySchedules = emptyList() }
        override suspend fun clearMealCheckIns() { mealCheckIns = emptyList() }
        override suspend fun insertMealDaySchedules(items: List<com.gymslut.app.data.local.entity.MealDayScheduleEntity>) { mealDaySchedules = items }
        override suspend fun insertMealCheckIns(items: List<com.gymslut.app.data.local.entity.MealCheckInEntity>) { mealCheckIns = items }
        override suspend fun getAllMealOptionItems() = mealOptionItems
        override suspend fun getAllFoodPrices() = foodPrices
        override suspend fun getAllFoodShoppingPreferences() = shoppingPrefs
        override suspend fun getAllShoppingManualItems() = shoppingManuals
        override suspend fun getAllShoppingCheckedStates() = shoppingChecks
        override suspend fun clearShoppingCheckedStates() { shoppingChecks = emptyList() }
        override suspend fun clearShoppingManualItems() { shoppingManuals = emptyList() }
        override suspend fun clearFoodShoppingPreferences() { shoppingPrefs = emptyList() }
        override suspend fun clearFoodPrices() { foodPrices = emptyList() }
        override suspend fun clearMealOptionItems() { mealOptionItems = emptyList() }
        override suspend fun clearMealOptions() { mealOptions = emptyList() }
        override suspend fun clearMealSlots() { mealSlots = emptyList() }
        override suspend fun clearMealPlans() { mealPlans = emptyList() }
        override suspend fun clearFoodItems() { foodItems = emptyList() }
        override suspend fun clearWaistMeasurements() { waistMeasurements = emptyList() }
        override suspend fun clearBodyWeights() { bodyWeights = emptyList() }
        override suspend fun clearSessionSets() { sets = emptyList() }
        override suspend fun clearSessions() { sessions = emptyList() }
        override suspend fun clearWeeklySchedule() { schedules = emptyList() }
        override suspend fun clearWorkoutExercises() { workoutExercises = emptyList() }
        override suspend fun clearTemplates() { templates = emptyList() }
        override suspend fun clearPlans() { plans = emptyList() }
        override suspend fun clearExercises() { exercises = emptyList() }
        override suspend fun clearEquipment() { equipment = emptyList() }
        override suspend fun insertEquipment(items: List<EquipmentEntity>) { equipment = items }
        override suspend fun insertExercises(items: List<ExerciseEntity>) { exercises = items }
        override suspend fun insertPlans(items: List<TrainingPlanEntity>) { plans = items }
        override suspend fun insertTemplates(items: List<WorkoutTemplateEntity>) { templates = items }
        override suspend fun insertWorkoutExercises(items: List<WorkoutExerciseEntity>) { workoutExercises = items }
        override suspend fun insertWeeklySchedule(items: List<WeeklyScheduleEntity>) { schedules = items }
        override suspend fun insertSessions(items: List<WorkoutSessionEntity>) { sessions = items }
        override suspend fun insertSessionSets(items: List<SessionSetEntity>) { sets = items }
        override suspend fun insertBodyWeights(items: List<BodyWeightEntity>) { bodyWeights = items }
        override suspend fun insertWaistMeasurements(items: List<WaistMeasurementEntity>) { waistMeasurements = items }
        override suspend fun insertFoodItems(items: List<com.gymslut.app.data.local.entity.FoodItemEntity>) {
            var nextId = (foodItems.maxOfOrNull { it.id } ?: 0L) + 1L
            val withIds = items.map { if (it.id == 0L) it.copy(id = nextId++) else it }
            foodItems = foodItems + withIds
        }
        override suspend fun insertMealPlans(items: List<com.gymslut.app.data.local.entity.MealPlanEntity>) { mealPlans = items }
        override suspend fun insertMealSlots(items: List<com.gymslut.app.data.local.entity.MealSlotEntity>) { mealSlots = items }
        override suspend fun insertMealOptions(items: List<com.gymslut.app.data.local.entity.MealOptionEntity>) { mealOptions = items }
        override suspend fun insertMealOptionItems(items: List<com.gymslut.app.data.local.entity.MealOptionItemEntity>) { mealOptionItems = items }
        override suspend fun insertFoodPrices(items: List<com.gymslut.app.data.local.entity.FoodPriceEntity>) { foodPrices = items }
        override suspend fun insertFoodShoppingPreferences(items: List<com.gymslut.app.data.local.entity.FoodShoppingPreferenceEntity>) { shoppingPrefs = items }
        override suspend fun insertShoppingManualItems(items: List<com.gymslut.app.data.local.entity.ShoppingManualItemEntity>) { shoppingManuals = items }
        override suspend fun insertShoppingCheckedStates(items: List<com.gymslut.app.data.local.entity.ShoppingCheckedStateEntity>) { shoppingChecks = items }
    }

    private class NoOpBodyWeightRepository : BodyWeightRepository {
        override fun observeWeights(): Flow<List<BodyWeightEntity>> = MutableStateFlow(emptyList())
        override suspend fun getWeightById(id: Long): BodyWeightEntity? = null
        override suspend fun addWeight(weightKg: Double, measuredAtEpochMs: Long) = 0L
        override suspend fun addWeights(entries: List<BodyWeightEntity>) = emptyList<Long>()
        override suspend fun updateWeight(id: Long, weightKg: Double, measuredAtEpochMs: Long) = Unit
        override suspend fun deleteWeight(id: Long) = Unit
        override suspend fun deleteWeightsByIds(ids: List<Long>) = Unit
    }

    private class NoOpWaistMeasurementRepository : WaistMeasurementRepository {
        override fun observeMeasurements(): Flow<List<WaistMeasurementEntity>> = MutableStateFlow(emptyList())
        override suspend fun getMeasurementById(id: Long): WaistMeasurementEntity? = null
        override suspend fun addMeasurement(circumferenceCm: Double, measuredAtEpochMs: Long) = 0L
        override suspend fun addMeasurements(entries: List<WaistMeasurementEntity>) = emptyList<Long>()
        override suspend fun updateMeasurement(id: Long, circumferenceCm: Double, measuredAtEpochMs: Long) = Unit
        override suspend fun deleteMeasurement(id: Long) = Unit
        override suspend fun deleteMeasurementsByIds(ids: List<Long>) = Unit
    }
}
