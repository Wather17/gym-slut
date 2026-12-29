package com.gymslut.app.debugtools

import com.gymslut.app.core.debug.NoOpDebugToolsEntry
import com.gymslut.app.core.notification.ActiveWorkoutNotificationController
import com.gymslut.app.core.notification.RestAlertNotifier
import com.gymslut.app.core.notification.RestTimerServiceController
import com.gymslut.app.core.notification.WorkoutNotificationMode
import com.gymslut.app.core.notification.WorkoutNotificationRenderState
import com.gymslut.app.core.notification.WorkoutSetCompletionHandler
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.workout.DefaultRestTimerDurationResolver
import com.gymslut.app.data.local.dao.BackupDao
import com.gymslut.app.data.local.dao.DatabaseBackupSnapshot
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.ActivityLevel
import com.gymslut.app.data.local.entity.BiologicalSex
import com.gymslut.app.data.local.entity.MetabolicProfileEntity
import com.gymslut.app.data.local.entity.NutritionGoal
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import com.gymslut.app.data.local.entity.WorkoutExerciseEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.model.ExerciseHistoryRow
import com.gymslut.app.data.model.SessionWithSets
import com.gymslut.app.data.repository.BodyWeightRepository
import com.gymslut.app.data.repository.SessionRepository
import com.gymslut.app.data.repository.WaistMeasurementRepository
import com.gymslut.app.feature.workout.ElapsedTimeProvider
import com.gymslut.app.feature.workout.RestTimerSessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class DebugDiagnosticsTest {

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
    fun noOpEntryAndDefaultResolverPreserveReleaseDefaults() {
        assertFalse(NoOpDebugToolsEntry.isAvailable)
        val resolver = DefaultRestTimerDurationResolver()
        assertEquals(90, resolver.resolve(90))
        assertEquals(0, resolver.resolve(0))
        assertTrue(
            DebugToolsEntryImpl(
                DebugDateOverrideStore.inMemory(),
                DebugTimerOverrideStore.inMemory()
            ).isAvailable
        )
    }

    @Test
    fun repositoryLoadsCountsPreferencesAndFormatsReport() = runTest(testDispatcher) {
        val prefs = FakePreferencesRepository(
            initialTheme = ThemeMode.LIGHT,
            initialWorkoutPrefs = WorkoutPreferences(keepScreenOn = false, autoStartRestTimer = true)
        )
        prefs.cooldownFlow.value = mapOf(1L to 1L)
        val timerManager = RestTimerSessionManager(
            elapsedTimeProvider = ElapsedTimeProvider { 1_000L },
            preferencesRepository = prefs,
            restAlertNotifier = object : RestAlertNotifier {
                override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) = Unit
                override fun cancelNotification() = Unit
            },
            serviceController = object : RestTimerServiceController {
                override fun start() = Unit
                override fun stop() = Unit
            },
            scope = TestScope(testDispatcher)
        )
        val repository = DebugDiagnosticsRepository(
            backupDao = FakeBackupDao(),
            preferencesRepository = prefs,
            restTimerSessionManager = timerManager
        )

        val snapshot = repository.loadSnapshot()
        assertEquals(ThemeMode.LIGHT, snapshot.themeMode)
        assertFalse(snapshot.workoutPreferences.keepScreenOn)
        assertEquals(WorkoutNotificationMode.INACTIVE, snapshot.workoutNotification.mode)
        assertEquals(1, snapshot.tableCounts.equipment)
        assertEquals(1, snapshot.tableCounts.exercises)
        assertEquals(1, snapshot.tableCounts.trainingPlans)
        assertEquals(1, snapshot.tableCounts.workoutTemplates)
        assertEquals(1, snapshot.tableCounts.workoutExercises)
        assertEquals(1, snapshot.tableCounts.weeklySchedule)
        assertEquals(1, snapshot.tableCounts.workoutSessions)
        assertEquals(1, snapshot.tableCounts.sessionSets)
        assertEquals(1, snapshot.tableCounts.bodyWeights)
        assertEquals(1, snapshot.tableCounts.waistMeasurements)
        assertEquals(1, snapshot.tableCounts.metabolicProfile)
        assertEquals(1, snapshot.tableCounts.mealCheckIns)
        assertEquals("ABC", snapshot.progression.activePlanName)
        assertEquals(1, snapshot.progression.activeCooldownCount)
        assertEquals("Supino", snapshot.progression.exercises.single().exerciseName)

        val report = snapshot.formatAsClipboardReport()
        assertTrue(report.contains("Gym Slut — Diagnóstico Debug"))
        assertTrue(report.contains("Tema: LIGHT (Claro)"))
        assertTrue(report.contains("workout_sessions=1"))
        assertTrue(report.contains("body_weights=1"))
        assertTrue(report.contains("waist_measurements=1"))
        assertTrue(report.contains("metabolic_profile=1"))
        assertTrue(report.contains("meal_check_ins=1"))
        assertTrue(report.contains("Timer: active=false"))
        assertTrue(report.contains("workoutNotificationControl=true"))
        assertTrue(report.contains("Notificação de treino: mode=INACTIVE"))
        assertTrue(report.contains("active_plan=ABC, cooldowns=1"))
        assertEquals(35, snapshot.gamification.totalAchievements)
        assertTrue(report.contains("Gamificação:"))
        assertTrue(report.contains("level=${snapshot.gamification.level}"))
        assertTrue(report.contains("rank=${snapshot.gamification.rankTierLabel}"))
        assertTrue(report.contains("streak=${snapshot.gamification.currentStreakDays}/${snapshot.gamification.bestStreakDays}d"))
        assertTrue(report.contains("achievements=${snapshot.gamification.unlockedAchievements}/35"))
    }

    @Test
    fun viewModelRefreshesBuildsReportAndManagesFeedback() = runTest(testDispatcher) {
        val prefs = FakePreferencesRepository()
        var alertCalls = 0
        var lastVibrate = false
        val alertNotifier = object : RestAlertNotifier {
            override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) {
                alertCalls++
                lastVibrate = vibrate
            }

            override fun cancelNotification() = Unit
        }
        val timerManager = RestTimerSessionManager(
            elapsedTimeProvider = ElapsedTimeProvider { 0L },
            preferencesRepository = prefs,
            restAlertNotifier = alertNotifier,
            serviceController = object : RestTimerServiceController {
                override fun start() = Unit
                override fun stop() = Unit
            },
            scope = TestScope(testDispatcher)
        )
        val fakeDao = FakeBackupDao()
        val repository = DebugDiagnosticsRepository(
            backupDao = fakeDao,
            preferencesRepository = prefs,
            restTimerSessionManager = timerManager,
            ioDispatcher = testDispatcher
        )
        val simulatedWeightStore = DebugSimulatedWeightStore.inMemory()
        val simulatedWaistStore = DebugSimulatedWaistStore.inMemory()
        val dateProvider = CurrentDateProvider { LocalDate.of(2026, 11, 29) }
        val weightSimulator = DebugWeightSimulator(
            bodyWeightRepository = StubBodyWeightRepository(),
            currentDateProvider = dateProvider,
            simulatedWeightStore = simulatedWeightStore
        )
        val waistSimulator = DebugWaistSimulator(
            waistMeasurementRepository = StubWaistMeasurementRepository(),
            currentDateProvider = dateProvider,
            simulatedWaistStore = simulatedWaistStore
        )
        val dataManager = DebugDataManager(
            backupDao = fakeDao,
            preferencesRepository = prefs,
            currentDateProvider = dateProvider,
            restTimerSessionManager = timerManager,
            datasetGenerator = DebugMockDatasetGenerator(),
            simulatedWeightStore = simulatedWeightStore,
            simulatedWaistStore = simulatedWaistStore
        )
        val viewModel = DebugToolsViewModel(
            diagnosticsRepository = repository,
            debugDataManager = dataManager,
            dateOverrideStore = DebugDateOverrideStore.inMemory { LocalDate.of(2026, 11, 29) },
            timerOverrideStore = DebugTimerOverrideStore.inMemory(),
            weightSimulator = weightSimulator,
            waistSimulator = waistSimulator,
            restTimerSessionManager = timerManager,
            restAlertNotifier = alertNotifier,
            preferencesRepository = prefs
        )
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(1, viewModel.uiState.value.diagnostics.tableCounts.trainingPlans)
        assertTrue(viewModel.buildClipboardReport().contains("training_plans=1"))

        viewModel.reportCopiedToClipboard()
        assertEquals("Resumo de diagnóstico copiado.", viewModel.uiState.value.feedbackMessage)
        viewModel.clearFeedback()
        assertNull(viewModel.uiState.value.feedbackMessage)

        viewModel.selectDayOfWeek(1)
        advanceUntilIdle()
        assertEquals(LocalDate.of(2026, 11, 23), viewModel.uiState.value.simulatedDate)
        assertEquals(LocalDate.of(2026, 11, 23), viewModel.uiState.value.effectiveDate)

        viewModel.shiftDateDays(1L)
        advanceUntilIdle()
        assertEquals(LocalDate.of(2026, 11, 24), viewModel.uiState.value.simulatedDate)

        viewModel.clearDateOverride()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.simulatedDate)
        assertEquals(LocalDate.of(2026, 11, 29), viewModel.uiState.value.effectiveDate)

        // Override e gatilhos de timer de descanso
        viewModel.setTimerOverride(5)
        advanceUntilIdle()
        assertEquals(5, viewModel.uiState.value.timerOverrideSeconds)

        viewModel.setTimerOverride(null)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.timerOverrideSeconds)

        viewModel.startTestTimer5s()
        runCurrent()
        assertTrue(viewModel.uiState.value.activeTimerState.isActive)
        assertEquals(5, viewModel.uiState.value.activeTimerState.remainingSeconds)

        viewModel.cancelActiveTimer()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.activeTimerState.isActive)

        prefs.setRestTimerVibrationEnabled(false)
        viewModel.triggerAlertNow()
        advanceUntilIdle()
        assertEquals(1, alertCalls)
        assertFalse(lastVibrate)
    }

    @Test
    fun viewModelReportsErrorWhenDiagnosticsLoadFails() = runTest(testDispatcher) {
        val prefs = FakePreferencesRepository()
        val alertNotifier = object : RestAlertNotifier {
            override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) = Unit
            override fun cancelNotification() = Unit
        }
        val timerManager = RestTimerSessionManager(
            elapsedTimeProvider = ElapsedTimeProvider { 0L },
            preferencesRepository = prefs,
            restAlertNotifier = alertNotifier,
            serviceController = object : RestTimerServiceController {
                override fun start() = Unit
                override fun stop() = Unit
            },
            scope = TestScope(testDispatcher)
        )
        val failingDao = object : FakeBackupDao() {
            override suspend fun readFullSnapshot(): DatabaseBackupSnapshot {
                throw IllegalStateException("erro simulado")
            }
        }
        val simulatedWeightStore = DebugSimulatedWeightStore.inMemory()
        val simulatedWaistStore = DebugSimulatedWaistStore.inMemory()
        val dateProvider = CurrentDateProvider { LocalDate.of(2026, 11, 29) }
        val weightSimulator = DebugWeightSimulator(
            bodyWeightRepository = StubBodyWeightRepository(),
            currentDateProvider = dateProvider,
            simulatedWeightStore = simulatedWeightStore
        )
        val waistSimulator = DebugWaistSimulator(
            waistMeasurementRepository = StubWaistMeasurementRepository(),
            currentDateProvider = dateProvider,
            simulatedWaistStore = simulatedWaistStore
        )
        val dataManager = DebugDataManager(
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
            debugDataManager = dataManager,
            dateOverrideStore = DebugDateOverrideStore.inMemory { LocalDate.of(2026, 11, 29) },
            timerOverrideStore = DebugTimerOverrideStore.inMemory(),
            weightSimulator = weightSimulator,
            waistSimulator = waistSimulator,
            restTimerSessionManager = timerManager,
            restAlertNotifier = alertNotifier,
            preferencesRepository = prefs
        )
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.feedbackMessage!!.contains("erro simulado"))
    }

    @Test
    fun repositoryAndViewModelSimulateWorkoutNotificationModesAndActions() = runTest(testDispatcher) {
        val prefs = FakePreferencesRepository(
            initialWorkoutPrefs = WorkoutPreferences(autoStartRestTimer = true, workoutNotificationControlEnabled = true)
        )
        val alertNotifier = object : RestAlertNotifier {
            override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) = Unit
            override fun cancelNotification() = Unit
        }
        val serviceController = object : RestTimerServiceController {
            override fun start() = Unit
            override fun stop() = Unit
        }
        val controllerScope = backgroundScope
        var elapsedMs = 0L
        val timerManager = RestTimerSessionManager(
            elapsedTimeProvider = ElapsedTimeProvider { elapsedMs },
            preferencesRepository = prefs,
            restAlertNotifier = alertNotifier,
            serviceController = serviceController,
            scope = controllerScope
        )
        val session = WorkoutSessionEntity(10L, 1L, 1L, "Treino Push", 1000L, null)
        val sessionRepo = StubSessionRepository(
            initialSession = session,
            initialSets = listOf(
                SessionSetEntity(
                    id = 101L,
                    sessionId = 10L,
                    exerciseNameSnapshot = "Supino",
                    equipmentNameSnapshot = "Barra",
                    exerciseOrderIndex = 0,
                    setNumber = 1,
                    weightKg = 80.0,
                    reps = 10,
                    restSeconds = 0,
                    trackingTypeSnapshot = ExerciseTrackingType.WEIGHT_REPS
                ),
                SessionSetEntity(
                    id = 102L,
                    sessionId = 10L,
                    exerciseNameSnapshot = "Remada",
                    equipmentNameSnapshot = "Polia",
                    exerciseOrderIndex = 1,
                    setNumber = 1,
                    weightKg = 60.0,
                    reps = 12,
                    restSeconds = 0,
                    trackingTypeSnapshot = ExerciseTrackingType.WEIGHT_REPS
                )
            )
        )
        val completionHandler = WorkoutSetCompletionHandler(
            sessionRepository = sessionRepo,
            preferencesRepository = prefs,
            restTimerSessionManager = timerManager,
            restTimerDurationResolver = DefaultRestTimerDurationResolver(),
            currentTimeMs = { 2000L }
        )
        val controller = ActiveWorkoutNotificationController(
            sessionRepository = sessionRepo,
            preferencesRepository = prefs,
            restTimerSessionManager = timerManager,
            completionHandler = completionHandler,
            serviceController = serviceController,
            scope = controllerScope
        )
        val fakeDao = FakeBackupDao()
        val repository = DebugDiagnosticsRepository(
            backupDao = fakeDao,
            preferencesRepository = prefs,
            restTimerSessionManager = timerManager,
            ioDispatcher = testDispatcher,
            notificationController = controller
        )
        val simulatedWeightStore = DebugSimulatedWeightStore.inMemory()
        val simulatedWaistStore = DebugSimulatedWaistStore.inMemory()
        val dateProvider = CurrentDateProvider { LocalDate.of(2026, 11, 29) }
        val dataManager = DebugDataManager(
            backupDao = fakeDao,
            preferencesRepository = prefs,
            currentDateProvider = dateProvider,
            restTimerSessionManager = timerManager,
            datasetGenerator = DebugMockDatasetGenerator(),
            simulatedWeightStore = simulatedWeightStore,
            simulatedWaistStore = simulatedWaistStore,
            ioDispatcher = testDispatcher
        )
        val viewModel = DebugToolsViewModel(
            diagnosticsRepository = repository,
            debugDataManager = dataManager,
            dateOverrideStore = DebugDateOverrideStore.inMemory { dateProvider.today() },
            timerOverrideStore = DebugTimerOverrideStore.inMemory(),
            weightSimulator = DebugWeightSimulator(StubBodyWeightRepository(), dateProvider, simulatedWeightStore),
            waistSimulator = DebugWaistSimulator(StubWaistMeasurementRepository(), dateProvider, simulatedWaistStore),
            restTimerSessionManager = timerManager,
            restAlertNotifier = alertNotifier,
            preferencesRepository = prefs,
            workoutNotificationController = controller
        )
        advanceUntilIdle()
        controller.awaitInitialState()
        assertTrue(
            "Expected PendingSet but got ${controller.renderState.value}",
            controller.renderState.value is WorkoutNotificationRenderState.PendingSet
        )

        val pendingSnap = repository.loadSnapshot()
        assertEquals(WorkoutNotificationMode.WORKOUT_SET, pendingSnap.workoutNotification.mode)
        assertEquals("Supino", pendingSnap.workoutNotification.exerciseName)
        assertEquals(1, pendingSnap.workoutNotification.setNumber)

        viewModel.simulateNotificationNextExercise()
        advanceUntilIdle()
        assertEquals("Foco avançado para o próximo exercício.", viewModel.uiState.value.feedbackMessage)

        viewModel.updateNotificationQuickReplyInput("abc")
        viewModel.simulateNotificationQuickReply()
        advanceUntilIdle()
        assertEquals("Resposta inválida ou série desatualizada.", viewModel.uiState.value.feedbackMessage)
        assertEquals("", viewModel.uiState.value.notificationQuickReplyInput)

        viewModel.updateNotificationQuickReplyInput("70x10")
        viewModel.simulateNotificationQuickReply()
        advanceUntilIdle()
        assertEquals("Resposta rápida aplicada e série concluída.", viewModel.uiState.value.feedbackMessage)

        viewModel.simulateNotificationCompleteSet()
        advanceUntilIdle()
        assertEquals("Série concluída pela notificação.", viewModel.uiState.value.feedbackMessage)

        val completedSnap = repository.loadSnapshot()
        assertEquals(WorkoutNotificationMode.ALL_COMPLETED, completedSnap.workoutNotification.mode)
        assertEquals("Treino Push", completedSnap.workoutNotification.exerciseName)

        timerManager.start("Supino", 30, ownerSessionId = 10L, ownerExerciseOrderIndex = 0)
        runCurrent()
        val restSnap = repository.loadSnapshot()
        assertEquals(WorkoutNotificationMode.REST_TIMER, restSnap.workoutNotification.mode)
        assertEquals("Supino", restSnap.workoutNotification.exerciseName)
        timerManager.cancel()
        advanceUntilIdle()
    }

    @Test
    fun academyDiagnosticsReportsActiveArchivedDueReviewsAndReactsToTimeTravel() = runTest(testDispatcher) {
        val baseNow = java.time.Instant.parse("2026-12-19T12:00:00Z")
        val baseNowMs = baseNow.toEpochMilli()
        val dayMs = 86_400_000L
        val cards = listOf(
            com.gymslut.app.data.local.entity.AcademyCardEntity(
                id = 1L,
                stableKey = "equipment:1:equipment",
                sourceType = com.gymslut.app.data.local.entity.AcademyCardSourceType.EQUIPMENT,
                sourceId = 1L,
                category = com.gymslut.app.data.local.entity.AcademyCardCategory.EQUIPMENT,
                status = com.gymslut.app.data.local.entity.AcademyCardStatus.ACTIVE,
                state = com.gymslut.app.core.academy.fsrs.AcademyCardState.NEW,
                dueEpochMs = baseNowMs,
                createdAtEpochMs = baseNowMs,
                updatedAtEpochMs = baseNowMs
            ),
            com.gymslut.app.data.local.entity.AcademyCardEntity(
                id = 2L,
                stableKey = "exercise:1:exercise",
                sourceType = com.gymslut.app.data.local.entity.AcademyCardSourceType.EXERCISE,
                sourceId = 1L,
                category = com.gymslut.app.data.local.entity.AcademyCardCategory.EXERCISE,
                status = com.gymslut.app.data.local.entity.AcademyCardStatus.ACTIVE,
                state = com.gymslut.app.core.academy.fsrs.AcademyCardState.REVIEW,
                dueEpochMs = baseNowMs - dayMs,
                createdAtEpochMs = baseNowMs - 10 * dayMs,
                updatedAtEpochMs = baseNowMs - 5 * dayMs
            ),
            com.gymslut.app.data.local.entity.AcademyCardEntity(
                id = 3L,
                stableKey = "muscle_group:1:muscle_group",
                sourceType = com.gymslut.app.data.local.entity.AcademyCardSourceType.MUSCLE_GROUP,
                sourceId = 1L,
                category = com.gymslut.app.data.local.entity.AcademyCardCategory.MUSCLE_GROUP,
                status = com.gymslut.app.data.local.entity.AcademyCardStatus.ACTIVE,
                state = com.gymslut.app.core.academy.fsrs.AcademyCardState.REVIEW,
                dueEpochMs = baseNowMs + 5 * dayMs,
                createdAtEpochMs = baseNowMs - 10 * dayMs,
                updatedAtEpochMs = baseNowMs - dayMs
            ),
            com.gymslut.app.data.local.entity.AcademyCardEntity(
                id = 4L,
                stableKey = "equipment:999:equipment",
                sourceType = com.gymslut.app.data.local.entity.AcademyCardSourceType.EQUIPMENT,
                sourceId = null,
                category = com.gymslut.app.data.local.entity.AcademyCardCategory.EQUIPMENT,
                status = com.gymslut.app.data.local.entity.AcademyCardStatus.ARCHIVED,
                state = com.gymslut.app.core.academy.fsrs.AcademyCardState.RELEARNING,
                dueEpochMs = baseNowMs - dayMs,
                createdAtEpochMs = baseNowMs - 20 * dayMs,
                updatedAtEpochMs = baseNowMs - 2 * dayMs
            )
        )
        val logs = listOf(
            com.gymslut.app.data.local.entity.AcademyReviewLogEntity(
                id = 1L,
                cardId = 2L,
                requestKey = "diag-log-1",
                rating = com.gymslut.app.core.academy.fsrs.AcademyRating.GOOD,
                reviewedAtEpochMs = baseNowMs - 5 * dayMs,
                previousState = com.gymslut.app.core.academy.fsrs.AcademyCardState.NEW,
                nextState = com.gymslut.app.core.academy.fsrs.AcademyCardState.REVIEW,
                previousIntervalDays = 0.0,
                nextIntervalDays = 4.0,
                stabilityBefore = 0.0,
                stabilityAfter = 4.0,
                difficultyBefore = 0.0,
                difficultyAfter = 5.0,
                elapsedDays = 0.0,
                scheduledDays = 4.0,
                desiredRetention = 0.90
            ),
            com.gymslut.app.data.local.entity.AcademyReviewLogEntity(
                id = 2L,
                cardId = 3L,
                requestKey = "diag-log-2",
                rating = com.gymslut.app.core.academy.fsrs.AcademyRating.EASY,
                reviewedAtEpochMs = baseNowMs - dayMs,
                previousState = com.gymslut.app.core.academy.fsrs.AcademyCardState.NEW,
                nextState = com.gymslut.app.core.academy.fsrs.AcademyCardState.REVIEW,
                previousIntervalDays = 0.0,
                nextIntervalDays = 6.0,
                stabilityBefore = 0.0,
                stabilityAfter = 6.0,
                difficultyBefore = 0.0,
                difficultyAfter = 4.0,
                elapsedDays = 0.0,
                scheduledDays = 6.0,
                desiredRetention = 0.90
            )
        )
        val academyDao = object : FakeBackupDao() {
            override suspend fun getAllAcademyCards() = cards
            override suspend fun getAllAcademyReviewLogs() = logs
        }
        val prefs = FakePreferencesRepository()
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
        val timeProvider = DebugCurrentTimeProvider(
            dateOverrideStore = dateStore,
            systemClock = java.time.Clock.fixed(baseNow, java.time.ZoneOffset.UTC)
        )
        val repository = DebugDiagnosticsRepository(
            backupDao = academyDao,
            preferencesRepository = prefs,
            restTimerSessionManager = timerManager,
            ioDispatcher = testDispatcher,
            currentTimeProvider = timeProvider
        )

        val initial = repository.loadSnapshot()
        assertEquals(4, initial.tableCounts.academyCards)
        assertEquals(2, initial.tableCounts.academyReviewLogs)
        assertEquals(3, initial.academy.activeCards)
        assertEquals(1, initial.academy.archivedCards)
        assertEquals(1, initial.academy.dueNowCards)
        assertEquals(1, initial.academy.newCards)
        assertEquals(2, initial.academy.learnedCards)
        assertEquals(2, initial.academy.totalReviews)
        val report = initial.formatAsClipboardReport()
        assertTrue(report.contains("academy_cards=4"))
        assertTrue(report.contains("academy_review_logs=2"))
        assertTrue(report.contains("Gym Academy:"))
        assertTrue(report.contains("active=3, archived=1, due_now=1"))

        // Avançando 7 dias via Time Travel torna o cartão futuro (+5d) devido agora
        dateStore.shiftDays(7L)
        val shifted = repository.loadSnapshot()
        assertEquals(2, shifted.academy.dueNowCards)
    }

    @Test
    fun repositoryLoadsHealthDiagnosticsAndIncludesClipboardSection() = runTest(testDispatcher) {
        val baseDate = LocalDate.of(2026, 12, 20)
        val baseNow = baseDate.atTime(10, 0).atZone(java.time.ZoneId.systemDefault()).toInstant()
        val syncEpochMs = baseNow.minusSeconds(1800).toEpochMilli()
        val prefs = FakePreferencesRepository().apply {
            setHealthConnectLastSyncEpochMs(syncEpochMs)
        }
        val healthDao = object : FakeBackupDao() {
            override suspend fun getAllDailyHealthMetrics() = listOf(
                com.gymslut.app.data.local.entity.DailyHealthMetricEntity(
                    dateEpochDay = baseDate.minusDays(1).toEpochDay(),
                    sleepDurationMinutes = 460,
                    stepsCount = 8_500,
                    hydrationMl = 2_800,
                    syncedAtEpochMs = syncEpochMs
                ),
                com.gymslut.app.data.local.entity.DailyHealthMetricEntity(
                    dateEpochDay = baseDate.toEpochDay(),
                    sleepDurationMinutes = 315,
                    stepsCount = 4_300,
                    hydrationMl = 1_250,
                    syncedAtEpochMs = syncEpochMs
                )
            )
        }
        val fakeGateway = object : com.gymslut.app.core.health.HealthConnectGateway {
            override fun getAvailability() = com.gymslut.app.core.health.HealthConnectAvailability.AVAILABLE
            override fun isHistoryFeatureAvailable() = true
            override suspend fun getGrantedPermissions() = com.gymslut.app.core.health.HealthPermissionsState()
            override suspend fun getRequiredPermissions(includeHistoryIfAvailable: Boolean) = emptySet<String>()
            override suspend fun readSleepSessions(startInstant: java.time.Instant, endInstant: java.time.Instant) =
                emptyList<com.gymslut.app.core.health.RawSleepSession>()
            override suspend fun readDailySteps(startDate: LocalDate, endDateInclusive: LocalDate, zoneId: java.time.ZoneId) =
                emptyMap<Long, Int>()
            override suspend fun readDailyHydrationMl(startDate: LocalDate, endDateInclusive: LocalDate, zoneId: java.time.ZoneId) =
                emptyMap<Long, Int>()
            override fun openHealthConnectSettingsOrStore() = true
        }
        val timerManager = RestTimerSessionManager(
            elapsedTimeProvider = ElapsedTimeProvider { 1_000L },
            preferencesRepository = prefs,
            restAlertNotifier = object : RestAlertNotifier {
                override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) = Unit
                override fun cancelNotification() = Unit
            },
            serviceController = object : RestTimerServiceController {
                override fun start() = Unit
                override fun stop() = Unit
            },
            scope = backgroundScope
        )
        val repository = DebugDiagnosticsRepository(
            backupDao = healthDao,
            preferencesRepository = prefs,
            restTimerSessionManager = timerManager,
            ioDispatcher = testDispatcher,
            currentTimeProvider = object : com.gymslut.app.core.time.CurrentTimeProvider {
                override fun nowInstant() = baseNow
            },
            healthConnectGateway = fakeGateway
        )

        val snapshot = repository.loadSnapshot()
        assertEquals(2, snapshot.tableCounts.dailyHealthMetrics)
        assertEquals(com.gymslut.app.core.health.HealthConnectAvailability.AVAILABLE, snapshot.health.availability)
        assertEquals(2, snapshot.health.totalDays)
        assertEquals(315, snapshot.health.latestSleepMinutes)
        assertEquals(4_300, snapshot.health.todaySteps)
        assertEquals(1_250, snapshot.health.todayHydrationMl)
        assertTrue(snapshot.health.lastSyncFormatted != "-")

        val report = snapshot.formatAsClipboardReport()
        assertTrue(report.contains("daily_health_metrics=2"))
        assertTrue(report.contains("Saúde (Health Connect):"))
        assertTrue(report.contains("availability=AVAILABLE, days=2"))
        assertTrue(report.contains("last_sleep=5h15m, today_steps=4300, today_hydration_ml=1250"))
    }

    private class FakePreferencesRepository(
        initialTheme: ThemeMode = ThemeMode.DARK,
        initialWorkoutPrefs: WorkoutPreferences = WorkoutPreferences()
    ) : PreferencesRepository {
        private val themeFlow = MutableStateFlow(initialTheme)
        private val workoutFlow = MutableStateFlow(initialWorkoutPrefs)
        private val healthSyncFlow = MutableStateFlow<Long?>(null)
        val cooldownFlow = MutableStateFlow<Map<Long, Long>>(emptyMap())
        override val themeMode: Flow<ThemeMode> = themeFlow
        override val workoutPreferences: Flow<WorkoutPreferences> = workoutFlow
        override val healthConnectLastSyncEpochMs: Flow<Long?> = healthSyncFlow
        override fun observeProgressionCooldownSessions(): Flow<Map<Long, Long>> = cooldownFlow
        override suspend fun clearAllProgressionCooldowns() { cooldownFlow.value = emptyMap() }
        override suspend fun setThemeMode(mode: ThemeMode) { themeFlow.value = mode }
        override suspend fun setKeepScreenOn(enabled: Boolean) { workoutFlow.value = workoutFlow.value.copy(keepScreenOn = enabled) }
        override suspend fun setHapticFeedbackEnabled(enabled: Boolean) { workoutFlow.value = workoutFlow.value.copy(hapticFeedbackEnabled = enabled) }
        override suspend fun setAutoStartRestTimer(enabled: Boolean) { workoutFlow.value = workoutFlow.value.copy(autoStartRestTimer = enabled) }
        override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) { workoutFlow.value = workoutFlow.value.copy(restTimerVibrationEnabled = enabled) }
        override suspend fun setHealthConnectLastSyncEpochMs(epochMs: Long?) { healthSyncFlow.value = epochMs }
    }

    private open class FakeBackupDao : BackupDao {
        private val eq = listOf(EquipmentEntity(1L, "Barra", EquipmentCategory.FREE_WEIGHT))
        private val ex = listOf(ExerciseEntity(1L, "Supino", MuscleGroup.CHEST, null, 1L))
        private val plans = listOf(TrainingPlanEntity(1L, "ABC", true, 1000L))
        private val templates = listOf(WorkoutTemplateEntity(1L, 1L, "Treino A", 0))
        private val we = listOf(WorkoutExerciseEntity(1L, 1L, 1L, 0, 3, 10, 60))
        private val schedule = listOf(WeeklyScheduleEntity(1L, 1, 1L))
        private val sessions = listOf(WorkoutSessionEntity(1L, 1L, 1L, "Treino A", 1000L, 2000L))
        private val sets = listOf(SessionSetEntity(1L, 1L, 1L, "Supino", "Barra", 0, 1, 80.0, 10, true))
        private val bodyWeights = listOf(BodyWeightEntity(1L, 80.0, 1000L))
        private val waistMeasurements = listOf(WaistMeasurementEntity(1L, 93.0, 1000L))
        private val metabolicProfile = MetabolicProfileEntity(
            biologicalSex = BiologicalSex.MALE,
            ageYears = 30,
            heightCm = 180,
            activityLevel = ActivityLevel.MODERATE,
            goal = NutritionGoal.MAINTENANCE,
            updatedAtEpochMs = 1_000L
        )

        override suspend fun getAllEquipment() = eq
        override suspend fun getAllExercises() = ex
        override suspend fun getAllPlans() = plans
        override suspend fun getAllTemplates() = templates
        override suspend fun getAllWorkoutExercises() = we
        override suspend fun getAllWeeklySchedules() = schedule
        override suspend fun getAllSessions() = sessions
        override suspend fun getAllSessionSets() = sets
        override suspend fun getAllBodyWeights() = bodyWeights
        override suspend fun getAllWaistMeasurements() = waistMeasurements
        override suspend fun getAllFoodItems() = emptyList<com.gymslut.app.data.local.entity.FoodItemEntity>()
        override suspend fun getAllMealPlans() = emptyList<com.gymslut.app.data.local.entity.MealPlanEntity>()
        override suspend fun getAllMealSlots() = emptyList<com.gymslut.app.data.local.entity.MealSlotEntity>()
        override suspend fun getAllMealOptions() = emptyList<com.gymslut.app.data.local.entity.MealOptionEntity>()
        override suspend fun getAllMealDaySchedules() = emptyList<com.gymslut.app.data.local.entity.MealDayScheduleEntity>()
        override suspend fun getAllMealCheckIns() = listOf(
            com.gymslut.app.data.local.entity.MealCheckInEntity(
                id = 1L,
                dateEpochDay = 20_000L,
                mealPlanId = 1L,
                mealSlotId = 1L,
                status = com.gymslut.app.data.local.entity.MealCheckInStatus.FOLLOWED_PLAN,
                followedOptionId = 1L,
                updatedAtEpochMs = 1_000L
            )
        )
        override suspend fun getAllReminders() = emptyList<com.gymslut.app.data.local.entity.ReminderEntity>()
        override suspend fun getMetabolicProfile() = metabolicProfile
        override suspend fun clearMetabolicProfile() = Unit
        override suspend fun insertMetabolicProfile(profile: MetabolicProfileEntity) = Unit
        override suspend fun getAllAcademyCards() = emptyList<com.gymslut.app.data.local.entity.AcademyCardEntity>()
        override suspend fun getAllAcademyReviewLogs() = emptyList<com.gymslut.app.data.local.entity.AcademyReviewLogEntity>()
        override suspend fun clearAcademyReviewLogs() = Unit
        override suspend fun clearAcademyCards() = Unit
        override suspend fun insertAcademyCards(items: List<com.gymslut.app.data.local.entity.AcademyCardEntity>) = Unit
        override suspend fun insertAcademyReviewLogs(items: List<com.gymslut.app.data.local.entity.AcademyReviewLogEntity>) = Unit
        override suspend fun getAllDailyHealthMetrics() = emptyList<com.gymslut.app.data.local.entity.DailyHealthMetricEntity>()
        override suspend fun getAllHydrationEntries() = emptyList<com.gymslut.app.data.local.entity.HydrationEntryEntity>()
        override suspend fun clearHydrationEntries() = Unit
        override suspend fun insertHydrationEntries(items: List<com.gymslut.app.data.local.entity.HydrationEntryEntity>) = Unit
        override suspend fun getAllUsageEvents() = emptyList<com.gymslut.app.data.local.entity.UsageEventEntity>()
        override suspend fun clearUsageEvents() = Unit
        override suspend fun insertUsageEvents(items: List<com.gymslut.app.data.local.entity.UsageEventEntity>) = Unit
        override suspend fun clearDailyHealthMetrics() = Unit
        override suspend fun insertDailyHealthMetrics(items: List<com.gymslut.app.data.local.entity.DailyHealthMetricEntity>) = Unit
        override suspend fun clearReminders() = Unit
        override suspend fun insertReminders(items: List<com.gymslut.app.data.local.entity.ReminderEntity>) = Unit
        override suspend fun clearMealDaySchedules() = Unit
        override suspend fun clearMealCheckIns() = Unit
        override suspend fun insertMealDaySchedules(items: List<com.gymslut.app.data.local.entity.MealDayScheduleEntity>) = Unit
        override suspend fun insertMealCheckIns(items: List<com.gymslut.app.data.local.entity.MealCheckInEntity>) = Unit
        override suspend fun getAllMealOptionItems() = emptyList<com.gymslut.app.data.local.entity.MealOptionItemEntity>()
        override suspend fun getAllFoodPrices() = emptyList<com.gymslut.app.data.local.entity.FoodPriceEntity>()
        override suspend fun getAllFoodShoppingPreferences() = emptyList<com.gymslut.app.data.local.entity.FoodShoppingPreferenceEntity>()
        override suspend fun getAllShoppingManualItems() = emptyList<com.gymslut.app.data.local.entity.ShoppingManualItemEntity>()
        override suspend fun getAllShoppingCheckedStates() = emptyList<com.gymslut.app.data.local.entity.ShoppingCheckedStateEntity>()
        override suspend fun clearShoppingCheckedStates() = Unit
        override suspend fun clearShoppingManualItems() = Unit
        override suspend fun clearFoodShoppingPreferences() = Unit
        override suspend fun clearFoodPrices() = Unit
        override suspend fun clearMealOptionItems() = Unit
        override suspend fun clearMealOptions() = Unit
        override suspend fun clearMealSlots() = Unit
        override suspend fun clearMealPlans() = Unit
        override suspend fun clearFoodItems() = Unit
        override suspend fun clearWaistMeasurements() = Unit
        override suspend fun clearBodyWeights() = Unit
        override suspend fun clearSessionSets() = Unit
        override suspend fun clearSessions() = Unit
        override suspend fun clearWeeklySchedule() = Unit
        override suspend fun clearWorkoutExercises() = Unit
        override suspend fun clearTemplates() = Unit
        override suspend fun clearPlans() = Unit
        override suspend fun clearExercises() = Unit
        override suspend fun clearEquipment() = Unit
        override suspend fun insertEquipment(items: List<EquipmentEntity>) = Unit
        override suspend fun insertExercises(items: List<ExerciseEntity>) = Unit
        override suspend fun insertPlans(items: List<TrainingPlanEntity>) = Unit
        override suspend fun insertTemplates(items: List<WorkoutTemplateEntity>) = Unit
        override suspend fun insertWorkoutExercises(items: List<WorkoutExerciseEntity>) = Unit
        override suspend fun insertWeeklySchedule(items: List<WeeklyScheduleEntity>) = Unit
        override suspend fun insertSessions(items: List<WorkoutSessionEntity>) = Unit
        override suspend fun insertSessionSets(items: List<SessionSetEntity>) = Unit
        override suspend fun insertBodyWeights(items: List<BodyWeightEntity>) = Unit
        override suspend fun insertWaistMeasurements(items: List<WaistMeasurementEntity>) = Unit
        override suspend fun insertFoodItems(items: List<com.gymslut.app.data.local.entity.FoodItemEntity>) = Unit
        override suspend fun insertMealPlans(items: List<com.gymslut.app.data.local.entity.MealPlanEntity>) = Unit
        override suspend fun insertMealSlots(items: List<com.gymslut.app.data.local.entity.MealSlotEntity>) = Unit
        override suspend fun insertMealOptions(items: List<com.gymslut.app.data.local.entity.MealOptionEntity>) = Unit
        override suspend fun insertMealOptionItems(items: List<com.gymslut.app.data.local.entity.MealOptionItemEntity>) = Unit
        override suspend fun insertFoodPrices(items: List<com.gymslut.app.data.local.entity.FoodPriceEntity>) = Unit
        override suspend fun insertFoodShoppingPreferences(items: List<com.gymslut.app.data.local.entity.FoodShoppingPreferenceEntity>) = Unit
        override suspend fun insertShoppingManualItems(items: List<com.gymslut.app.data.local.entity.ShoppingManualItemEntity>) = Unit
        override suspend fun insertShoppingCheckedStates(items: List<com.gymslut.app.data.local.entity.ShoppingCheckedStateEntity>) = Unit
    }

    private class StubBodyWeightRepository : BodyWeightRepository {
        override fun observeWeights(): Flow<List<BodyWeightEntity>> = MutableStateFlow(emptyList())
        override suspend fun getWeightById(id: Long): BodyWeightEntity? = null
        override suspend fun addWeight(weightKg: Double, measuredAtEpochMs: Long) = 0L
        override suspend fun addWeights(entries: List<BodyWeightEntity>) = emptyList<Long>()
        override suspend fun updateWeight(id: Long, weightKg: Double, measuredAtEpochMs: Long) = Unit
        override suspend fun deleteWeight(id: Long) = Unit
        override suspend fun deleteWeightsByIds(ids: List<Long>) = Unit
    }

    private class StubWaistMeasurementRepository : WaistMeasurementRepository {
        override fun observeMeasurements(): Flow<List<WaistMeasurementEntity>> = MutableStateFlow(emptyList())
        override suspend fun getMeasurementById(id: Long): WaistMeasurementEntity? = null
        override suspend fun addMeasurement(circumferenceCm: Double, measuredAtEpochMs: Long) = 0L
        override suspend fun addMeasurements(entries: List<WaistMeasurementEntity>) = emptyList<Long>()
        override suspend fun updateMeasurement(id: Long, circumferenceCm: Double, measuredAtEpochMs: Long) = Unit
        override suspend fun deleteMeasurement(id: Long) = Unit
        override suspend fun deleteMeasurementsByIds(ids: List<Long>) = Unit
    }

    private class StubSessionRepository(
        initialSession: WorkoutSessionEntity?,
        initialSets: List<SessionSetEntity>
    ) : SessionRepository {
        private val sessionFlow = MutableStateFlow(initialSession)
        private val setsFlow = MutableStateFlow(initialSets)
        override fun observeInProgressSession(): Flow<WorkoutSessionEntity?> = sessionFlow
        override fun observeCompletedSessions(): Flow<List<WorkoutSessionEntity>> = MutableStateFlow(emptyList())
        override fun observeCompletedSessionsWithSets(): Flow<List<SessionWithSets>> = MutableStateFlow(emptyList())
        override fun observeExerciseHistory(exerciseId: Long): Flow<List<ExerciseHistoryRow>> = MutableStateFlow(emptyList())
        override fun observeSession(sessionId: Long): Flow<WorkoutSessionEntity?> = sessionFlow
        override fun observeSetsForSession(sessionId: Long): Flow<List<SessionSetEntity>> = setsFlow
        override suspend fun startWorkoutSession(workoutTemplateId: Long, startedAtEpochMs: Long) = 1L
        override suspend fun updateSet(set: SessionSetEntity) {
            setsFlow.value = setsFlow.value.map { if (it.id == set.id) set else it }
        }
        override suspend fun updateSetWeight(setId: Long, weightKg: Double) = Unit
        override suspend fun updateSetReps(setId: Long, reps: Int) = Unit
        override suspend fun updateSetDurationSeconds(setId: Long, durationSeconds: Int?) = Unit
        override suspend fun updateSetDistanceKm(setId: Long, distanceKm: Double?) = Unit
        override suspend fun updateSetCompleted(setId: Long, completed: Boolean, completedAtEpochMs: Long?) = Unit
        override suspend fun addExtraSet(sessionId: Long, exerciseOrderIndex: Int) = 1L
        override suspend fun removeSet(setId: Long) = Unit
        override suspend fun replaceSessionExercise(sessionId: Long, exerciseOrderIndex: Int, newExerciseId: Long, fallbackRestSeconds: Int, alsoUpdateTemplate: Boolean) = Unit
        override suspend fun removeSessionExercise(sessionId: Long, exerciseOrderIndex: Int, alsoUpdateTemplate: Boolean) = Unit
        override suspend fun addSessionExercise(sessionId: Long, exerciseId: Long, targetSets: Int, restSeconds: Int, alsoUpdateTemplate: Boolean) = Unit
        override suspend fun finishSession(sessionId: Long, finishedAtEpochMs: Long) {
            sessionFlow.value = sessionFlow.value?.copy(finishedAtEpochMs = finishedAtEpochMs)
        }
        override suspend fun discardSession(sessionId: Long) {
            sessionFlow.value = null
        }
    }
}
