package com.gymslut.app.core.notification

import android.content.Context
import android.app.NotificationManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.WorkoutExerciseEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.repository.RoomSessionRepository
import com.gymslut.app.feature.workout.ElapsedTimeProvider
import com.gymslut.app.feature.workout.RestTimerSessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32])
class WorkoutNotificationRestoreWorkerTest {
    private lateinit var context: Context
    private lateinit var db: GymSlutDatabase
    private lateinit var controller: ActiveWorkoutNotificationController
    private lateinit var serviceController: RecordingServiceController
    private lateinit var prefs: TestPreferencesRepository
    private lateinit var scope: CoroutineScope

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        prefs = TestPreferencesRepository()
        serviceController = RecordingServiceController()
        val sessionRepository = RoomSessionRepository(db.sessionDao(), db.planDao())
        val timerManager = RestTimerSessionManager(
            elapsedTimeProvider = ElapsedTimeProvider { 1_000L },
            preferencesRepository = prefs,
            restAlertNotifier = NoOpRestAlertNotifier,
            serviceController = serviceController,
            scope = scope
        )
        val completionHandler = WorkoutSetCompletionHandler(
            sessionRepository = sessionRepository,
            preferencesRepository = prefs,
            restTimerSessionManager = timerManager,
            restTimerDurationResolver = com.gymslut.app.core.workout.DefaultRestTimerDurationResolver(),
            currentTimeProvider = com.gymslut.app.core.time.SystemCurrentTimeProvider()
        )
        controller = ActiveWorkoutNotificationController(
            sessionRepository = sessionRepository,
            preferencesRepository = prefs,
            restTimerSessionManager = timerManager,
            completionHandler = completionHandler,
            serviceController = serviceController,
            scope = scope
        )
    }

    @After
    fun teardown() {
        scope.cancel()
        db.close()
    }

    @Test
    fun doWorkDoesNothingWithoutAnActiveSession() = runBlocking {
        val worker = buildWorker()

        assertEquals(ListenableWorker.Result.success(), worker.doWork())
        assertEquals(0, serviceController.startCalls)
    }

    @Test
    fun doWorkDoesNothingWhenNotificationControlIsDisabled() = runBlocking {
        createActiveSession()
        prefs.workoutPreferences.value = WorkoutPreferences(workoutNotificationControlEnabled = false)

        assertEquals(ListenableWorker.Result.success(), buildWorker().doWork())
        assertEquals(0, serviceController.startCalls)
    }

    @Test
    fun doWorkStartsForegroundServiceForAnActiveSession() = runBlocking {
        createActiveSession()
        controller.renderState.first { it !is WorkoutNotificationRenderState.Inactive }
        serviceController.startAllowed = true

        assertEquals(ListenableWorker.Result.success(), buildWorker().doWork())
        assertTrue(serviceController.startCalls >= 1)
    }

    @Test
    fun doWorkDoesNotStartServiceWhenSystemNotificationsAreDisabled() = runBlocking {
        createActiveSession()
        controller.renderState.first { it !is WorkoutNotificationRenderState.Inactive }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        shadowOf(manager).setNotificationsEnabled(false)

        assertEquals(ListenableWorker.Result.success(), buildWorker().doWork())
        assertEquals(0, serviceController.startCalls)
    }

    @Test
    fun doWorkPublishesFallbackForAnActiveSessionWhenForegroundStartIsBlocked() = runBlocking {
        createActiveSession()
        serviceController.startAllowed = false
        controller.renderState.first { it !is WorkoutNotificationRenderState.Inactive }

        assertEquals(ListenableWorker.Result.success(), buildWorker().doWork())
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertEquals(1, shadowOf(manager).allNotifications.size)
    }

    private fun buildWorker(): WorkoutNotificationRestoreWorker {
        val factory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters
            ): ListenableWorker = WorkoutNotificationRestoreWorker(
                appContext,
                workerParameters,
                RoomSessionRepository(db.sessionDao(), db.planDao()),
                prefs,
                controller
            )
        }
        return TestListenableWorkerBuilder<WorkoutNotificationRestoreWorker>(context)
            .setWorkerFactory(factory)
            .build()
    }

    private suspend fun createActiveSession() {
        val equipmentId = db.equipmentDao().insert(
            EquipmentEntity(name = "Barra", category = EquipmentCategory.FREE_WEIGHT)
        )
        val planId = db.planDao().createPlanWithDefaultSchedule("Plano", createdAtEpochMs = 1L)
        val templateId = db.planDao().insertTemplate(
            WorkoutTemplateEntity(planId = planId, name = "Treino", orderIndex = 0)
        )
        val exerciseId = db.exerciseDao().insert(
            ExerciseEntity(name = "Supino", primaryMuscle = MuscleGroup.CHEST, equipmentId = equipmentId)
        )
        db.planDao().insertWorkoutExercise(
            WorkoutExerciseEntity(
                workoutTemplateId = templateId,
                exerciseId = exerciseId,
                orderIndex = 0,
                targetSets = 1,
                targetReps = 10,
                restSeconds = 30
            )
        )
        RoomSessionRepository(db.sessionDao(), db.planDao())
            .startWorkoutSession(templateId, startedAtEpochMs = 1_000L)
    }

    private class TestPreferencesRepository : PreferencesRepository {
        override val themeMode: Flow<ThemeMode> = flowOf(ThemeMode.DARK)
        override val workoutPreferences = MutableStateFlow(
            WorkoutPreferences(workoutNotificationControlEnabled = true)
        )
        override suspend fun setThemeMode(mode: ThemeMode) = Unit
        override suspend fun setKeepScreenOn(enabled: Boolean) = Unit
        override suspend fun setHapticFeedbackEnabled(enabled: Boolean) = Unit
        override suspend fun setAutoStartRestTimer(enabled: Boolean) = Unit
        override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) = Unit
    }

    private class RecordingServiceController : RestTimerServiceController {
        var startCalls = 0
        var startAllowed = true
        override fun start() {
            startCalls++
        }
        override fun tryStart(): Boolean {
            startCalls++
            return startAllowed
        }
        override fun stop() = Unit
    }

    private object NoOpRestAlertNotifier : RestAlertNotifier {
        override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) = Unit
        override fun cancelNotification() = Unit
    }
}
