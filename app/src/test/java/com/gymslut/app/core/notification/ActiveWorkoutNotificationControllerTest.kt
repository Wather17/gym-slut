package com.gymslut.app.core.notification

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.workout.DefaultRestTimerDurationResolver
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.WorkoutExerciseEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.repository.RoomSessionRepository
import com.gymslut.app.feature.workout.ElapsedTimeProvider
import com.gymslut.app.feature.workout.RestTimerSessionManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.awaitAll
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ActiveWorkoutNotificationControllerTest {

    private lateinit var db: GymSlutDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun completionHandlerSerializesDuplicateActionsAppliesMetricsAndStartsRest() = runTest {
        val fixture = fixture(backgroundScope, WorkoutPreferences(autoStartRestTimer = true))
        val set = fixture.sets.first()

        val results = listOf(
            async { fixture.completionHandler.complete(fixture.sessionId, set.id, WorkoutSetMetrics(weightKg = 82.5, reps = 8)) },
            async { fixture.completionHandler.complete(fixture.sessionId, set.id, WorkoutSetMetrics(weightKg = 90.0, reps = 6)) }
        ).awaitAll()

        assertEquals(1, results.count { it })
        assertEquals(1, results.count { !it })
        val saved = fixture.sessionRepository.observeSetsForSession(fixture.sessionId).first().first()
        assertTrue(saved.completed)
        assertEquals(82.5, saved.weightKg, 0.001)
        assertEquals(8, saved.reps)
        assertEquals(1234L, saved.completedAtEpochMs)
        assertTrue(fixture.timerManager.state.value.isActive)
        assertEquals(fixture.sessionId, fixture.timerManager.state.value.ownerSessionId)
    }

    @Test
    fun completionHandlerRejectsClosedSessionAndHonorsDisabledAutoStart() = runTest {
        val fixture = fixture(backgroundScope, WorkoutPreferences(autoStartRestTimer = false))
        val set = fixture.sets.first()

        assertTrue(fixture.completionHandler.complete(fixture.sessionId, set.id))
        assertFalse(fixture.timerManager.state.value.isActive)

        fixture.sessionRepository.finishSession(fixture.sessionId, finishedAtEpochMs = 2000L)
        val anotherSet = fixture.sessionRepository.observeSetsForSession(fixture.sessionId).first()
            .first { !it.completed }
        assertFalse(fixture.completionHandler.complete(fixture.sessionId, anotherSet.id))
        assertFalse(anotherSet.completed)
    }

    @Test
    fun controllerValidatesQuickReplyAdvancesFocusAndCyclesPendingExercises() = runTest {
        val fixture = fixture(
            scope = backgroundScope,
            preferences = WorkoutPreferences(autoStartRestTimer = false),
            exerciseCount = 2
        )
        fixture.controller.awaitInitialState()
        fixture.controller.start()
        advanceUntilIdle()

        val firstState = fixture.controller.renderState.first { it is WorkoutNotificationRenderState.PendingSet }
            as WorkoutNotificationRenderState.PendingSet
        assertEquals(0, firstState.set.exerciseOrderIndex)
        assertFalse(fixture.controller.submitQuickReply(fixture.sessionId, firstState.set.id, "abc"))
        val invalidState = fixture.controller.renderState.first {
            (it as? WorkoutNotificationRenderState.PendingSet)?.lastInputError != null
        } as WorkoutNotificationRenderState.PendingSet
        assertTrue(invalidState.lastInputError!!.contains("Formato inválido"))
        assertFalse(fixture.sessionRepository.observeSetsForSession(fixture.sessionId).first().first().completed)

        assertTrue(fixture.controller.submitQuickReply(fixture.sessionId, firstState.set.id, "82,5x8"))
        val nextSet = fixture.controller.renderState.first {
            (it as? WorkoutNotificationRenderState.PendingSet)?.set?.id != firstState.set.id
        } as WorkoutNotificationRenderState.PendingSet
        assertEquals(0, nextSet.set.exerciseOrderIndex)
        assertEquals(2, nextSet.set.setNumber)
        assertNull(nextSet.lastInputError)

        assertTrue(fixture.controller.nextExercise(fixture.sessionId))
        val secondExercise = fixture.controller.renderState.first {
            (it as? WorkoutNotificationRenderState.PendingSet)?.set?.exerciseOrderIndex == 1
        } as WorkoutNotificationRenderState.PendingSet
        assertEquals(1, secondExercise.set.exerciseOrderIndex)

        assertTrue(fixture.controller.nextExercise(fixture.sessionId))
        val cycled = fixture.controller.renderState.first {
            (it as? WorkoutNotificationRenderState.PendingSet)?.set?.exerciseOrderIndex == 0
        } as WorkoutNotificationRenderState.PendingSet
        assertEquals(0, cycled.set.exerciseOrderIndex)
        assertFalse(fixture.controller.completeFocusedSet(fixture.sessionId, firstState.set.id))
        assertFalse(fixture.controller.nextExercise(fixture.sessionId + 1))
    }

    @Test
    fun controllerCompletesFromUiAndKeepsErrorOnItsOwnSetDuringRestActions() = runTest {
        val fixture = fixture(backgroundScope, WorkoutPreferences(autoStartRestTimer = true))
        fixture.controller.start()
        advanceUntilIdle()

        val focused = fixture.controller.renderState.first { it is WorkoutNotificationRenderState.PendingSet }
            as WorkoutNotificationRenderState.PendingSet
        assertFalse(fixture.controller.submitQuickReply(fixture.sessionId, focused.set.id, "abc"))
        fixture.controller.renderState.first {
            (it as? WorkoutNotificationRenderState.PendingSet)?.lastInputError != null
        }

        assertTrue(fixture.controller.completeFocusedSet(fixture.sessionId, focused.set.id))
        val restState = fixture.controller.renderState.first { it is WorkoutNotificationRenderState.RestTimer }
            as WorkoutNotificationRenderState.RestTimer
        assertEquals(45, restState.timer.remainingSeconds)
        fixture.controller.addRestSeconds(15)
        assertEquals(60, fixture.timerManager.state.value.remainingSeconds)

        fixture.controller.skipRest()
        val nextSet = fixture.controller.renderState.first {
            val pending = it as? WorkoutNotificationRenderState.PendingSet
            pending != null && pending.set.id != focused.set.id
        } as WorkoutNotificationRenderState.PendingSet
        assertNull(nextSet.lastInputError)
    }

    @Test
    fun controllerAdvancesAutomaticallyAfterFocusedExerciseAndStopsAfterSessionCloses() = runTest {
        val fixture = fixture(
            scope = backgroundScope,
            preferences = WorkoutPreferences(autoStartRestTimer = false),
            exerciseCount = 2
        )
        fixture.controller.awaitInitialState()
        fixture.controller.start()
        fixture.controller.start()

        val firstSet = fixture.controller.renderState.first { it is WorkoutNotificationRenderState.PendingSet }
            as WorkoutNotificationRenderState.PendingSet
        assertTrue(fixture.controller.completeFocusedSet(fixture.sessionId, firstSet.set.id))
        val secondSet = fixture.controller.renderState.first {
            val pending = it as? WorkoutNotificationRenderState.PendingSet
            pending != null && pending.set.exerciseOrderIndex == 0 && pending.set.id != firstSet.set.id
        } as WorkoutNotificationRenderState.PendingSet
        assertTrue(fixture.controller.completeFocusedSet(fixture.sessionId, secondSet.set.id))
        val nextExercise = fixture.controller.renderState.first {
            (it as? WorkoutNotificationRenderState.PendingSet)?.set?.exerciseOrderIndex == 1
        } as WorkoutNotificationRenderState.PendingSet
        assertEquals(1, nextExercise.set.exerciseOrderIndex)

        fixture.sessionRepository.finishSession(fixture.sessionId, finishedAtEpochMs = 2000L)
        assertEquals(
            WorkoutNotificationRenderState.Inactive,
            fixture.controller.renderState.first { it is WorkoutNotificationRenderState.Inactive }
        )
        advanceUntilIdle()
        assertTrue(fixture.serviceController.startCalls >= 1)
        assertTrue(fixture.serviceController.stopCalls >= 1)
    }

    @Test
    fun controllerRetriesTransientForegroundServiceStartFailure() = runTest {
        val fixture = fixture(
            backgroundScope,
            WorkoutPreferences(
                autoStartRestTimer = false,
                workoutNotificationControlEnabled = true
            )
        )
        fixture.serviceController.failuresRemaining = 1
        fixture.controller.awaitInitialState()
        assertTrue(fixture.controller.renderState.value is WorkoutNotificationRenderState.PendingSet)
        fixture.controller.ensureActiveNotification()
        runCurrent()
        advanceTimeBy(1_500L)
        runCurrent()

        assertEquals(2, fixture.serviceController.startCalls)
        assertEquals(1, fixture.controller.serviceDiagnostics.value.startFailures)
    }

    @Test
    fun controllerStopsRetryImmediatelyWhenSessionBecomesInactive() = runTest {
        val fixture = fixture(
            backgroundScope,
            WorkoutPreferences(
                autoStartRestTimer = false,
                workoutNotificationControlEnabled = true
            ),
            syncSessionFlow = true
        )
        fixture.serviceController.failuresRemaining = 3
        fixture.controller.awaitInitialState()
        fixture.controller.start()
        runCurrent()
        assertEquals(1, fixture.serviceController.startCalls)

        fixture.sessionRepository.finishSession(fixture.sessionId, finishedAtEpochMs = 2000L)
        runCurrent()
        assertTrue(fixture.controller.renderState.value is WorkoutNotificationRenderState.Inactive)
        advanceTimeBy(3_000L)
        runCurrent()

        assertEquals(
            "expected no extra start retries after Inactive (state=${fixture.controller.renderState.value}, diag=${fixture.controller.serviceDiagnostics.value}, stops=${fixture.serviceController.stopCalls})",
            1,
            fixture.serviceController.startCalls
        )
        assertTrue(fixture.serviceController.stopCalls >= 1)
        assertFalse(fixture.controller.serviceDiagnostics.value.isServiceRunning)
    }

    private suspend fun TestScope.fixture(
        scope: kotlinx.coroutines.CoroutineScope,
        preferences: WorkoutPreferences,
        exerciseCount: Int = 1,
        syncSessionFlow: Boolean = false
    ): Fixture {
        val prefs = FakePreferencesRepository(preferences)
        val equipmentId = db.equipmentDao().insert(
            EquipmentEntity(name = "Barra", category = EquipmentCategory.FREE_WEIGHT)
        )
        val planId = db.planDao().createPlanWithDefaultSchedule("Plano", createdAtEpochMs = 1L)
        val templateId = db.planDao().insertTemplate(
            WorkoutTemplateEntity(planId = planId, name = "Treino", orderIndex = 0)
        )
        repeat(exerciseCount) { index ->
            val exerciseId = db.exerciseDao().insert(
                ExerciseEntity(
                    name = if (index == 0) "Supino" else "Remada",
                    primaryMuscle = if (index == 0) MuscleGroup.CHEST else MuscleGroup.BACK,
                    equipmentId = equipmentId
                )
            )
            db.planDao().insertWorkoutExercise(
                WorkoutExerciseEntity(
                    workoutTemplateId = templateId,
                    exerciseId = exerciseId,
                    orderIndex = index,
                    targetSets = 2,
                    targetReps = 10,
                    restSeconds = 45
                )
            )
        }

        val roomSessionRepository = RoomSessionRepository(db.sessionDao(), db.planDao())
        val sessionId = roomSessionRepository.startWorkoutSession(templateId, startedAtEpochMs = 1000L)
        val sessionRepository: com.gymslut.app.data.repository.SessionRepository = if (syncSessionFlow) {
            val activeSession = MutableStateFlow(roomSessionRepository.observeInProgressSession().first())
            object : com.gymslut.app.data.repository.SessionRepository by roomSessionRepository {
                override fun observeInProgressSession() = activeSession
                override suspend fun finishSession(sessionId: Long, finishedAtEpochMs: Long) {
                    roomSessionRepository.finishSession(sessionId, finishedAtEpochMs)
                    activeSession.value = null
                }
            }
        } else {
            roomSessionRepository
        }
        val serviceController = RecordingRestTimerServiceController()
        val timerManager = RestTimerSessionManager(
            elapsedTimeProvider = ElapsedTimeProvider { 5000L },
            preferencesRepository = prefs,
            restAlertNotifier = NoOpRestAlertNotifier,
            serviceController = serviceController,
            scope = scope
        )
        val completionHandler = WorkoutSetCompletionHandler(
            sessionRepository = sessionRepository,
            preferencesRepository = prefs,
            restTimerSessionManager = timerManager,
            restTimerDurationResolver = DefaultRestTimerDurationResolver(),
            currentTimeMs = { 1234L }
        )
        val controller = ActiveWorkoutNotificationController(
            sessionRepository = sessionRepository,
            preferencesRepository = prefs,
            restTimerSessionManager = timerManager,
            completionHandler = completionHandler,
            serviceController = serviceController,
            scope = scope
        )
        return Fixture(
            sessionRepository = sessionRepository,
            sessionId = sessionId,
            sets = sessionRepository.observeSetsForSession(sessionId).first(),
            timerManager = timerManager,
            completionHandler = completionHandler,
            controller = controller,
            serviceController = serviceController
        )
    }

    private data class Fixture(
        val sessionRepository: com.gymslut.app.data.repository.SessionRepository,
        val sessionId: Long,
        val sets: List<com.gymslut.app.data.local.entity.SessionSetEntity>,
        val timerManager: RestTimerSessionManager,
        val completionHandler: WorkoutSetCompletionHandler,
        val controller: ActiveWorkoutNotificationController,
        val serviceController: RecordingRestTimerServiceController
    )

    private class FakePreferencesRepository(
        initialPreferences: WorkoutPreferences
    ) : PreferencesRepository {
        private val preferences = MutableStateFlow(initialPreferences)
        override val themeMode: Flow<ThemeMode> = MutableStateFlow(ThemeMode.DARK)
        override val workoutPreferences: Flow<WorkoutPreferences> = preferences
        override suspend fun setThemeMode(mode: ThemeMode) = Unit
        override suspend fun setKeepScreenOn(enabled: Boolean) = Unit
        override suspend fun setHapticFeedbackEnabled(enabled: Boolean) = Unit
        override suspend fun setAutoStartRestTimer(enabled: Boolean) = Unit
        override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) = Unit
        override suspend fun setWorkoutNotificationControlEnabled(enabled: Boolean) = Unit
    }

    private object NoOpRestAlertNotifier : RestAlertNotifier {
        override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) = Unit
        override fun cancelNotification() = Unit
    }

    private class RecordingRestTimerServiceController : RestTimerServiceController {
        var startCalls = 0
        var stopCalls = 0
        var failuresRemaining = 0
        override fun start() {
            startCalls++
        }
        override fun tryStart(): Boolean {
            startCalls++
            if (failuresRemaining > 0) {
                failuresRemaining--
                return false
            }
            return true
        }
        override fun stop() {
            stopCalls++
        }
    }
}
