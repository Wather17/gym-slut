package com.gymslut.app.core.notification

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.feature.workout.ElapsedTimeProvider
import com.gymslut.app.feature.workout.RestTimerSessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RestTimerForegroundServiceTest {

    private lateinit var scope: CoroutineScope
    private lateinit var sessionManager: RestTimerSessionManager

    @Before
    fun setup() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        sessionManager = RestTimerSessionManager(
            elapsedTimeProvider = ElapsedTimeProvider { 1_000L },
            preferencesRepository = SimplePrefsRepo(),
            restAlertNotifier = NoOpNotifier,
            serviceController = NoOpServiceController,
            scope = scope
        )
    }

    @After
    fun teardown() {
        scope.cancel()
    }

    @Test
    fun onStartCommand_whenInactive_callsStartForegroundBeforeStoppingSelf() {
        val service = Robolectric.buildService(RestTimerForegroundService::class.java).get()
        service.sessionManager = sessionManager

        val result = service.onStartCommand(Intent(service, RestTimerForegroundService::class.java), 0, 1)

        assertEquals(Service.START_NOT_STICKY, result)
        val shadowService = shadowOf(service)
        assertNotNull(shadowService.lastForegroundNotification)
        assertTrue(shadowService.isForegroundStopped)
        assertTrue(shadowService.isStoppedBySelf)
        service.onDestroy()
    }

    @Test
    fun onStartCommand_withActionSkip_callsStartForegroundBeforeStoppingSelf() {
        sessionManager.start("Supino Reto", 45)
        val service = Robolectric.buildService(RestTimerForegroundService::class.java).get()
        service.sessionManager = sessionManager

        val skipIntent = Intent(service, RestTimerForegroundService::class.java)
            .setAction(RestTimerOngoingNotificationBuilder.ACTION_SKIP)
        val result = service.onStartCommand(skipIntent, 0, 1)

        assertEquals(Service.START_NOT_STICKY, result)
        assertFalse(sessionManager.state.value.isActive)
        val shadowService = shadowOf(service)
        assertNotNull(shadowService.lastForegroundNotification)
        assertTrue(shadowService.isForegroundStopped)
        assertTrue(shadowService.isStoppedBySelf)
        service.onDestroy()
    }

    @Test
    fun onStartCommand_whenActive_andActionAdd15s_updatesNotificationAndStopsWhenSkipped() {
        sessionManager.start("Agachamento", 30)
        val service = Robolectric.buildService(RestTimerForegroundService::class.java).get()
        service.sessionManager = sessionManager

        val startResult = service.onStartCommand(
            Intent(service, RestTimerForegroundService::class.java),
            0,
            1
        )
        assertEquals(Service.START_STICKY, startResult)
        val shadowService = shadowOf(service)
        assertNotNull(shadowService.lastForegroundNotification)
        assertFalse(shadowService.isStoppedBySelf)

        val addIntent = Intent(service, RestTimerForegroundService::class.java)
            .setAction(RestTimerOngoingNotificationBuilder.ACTION_ADD_15S)
        service.onStartCommand(addIntent, 0, 2)
        assertEquals(45, sessionManager.state.value.remainingSeconds)

        sessionManager.skip()
        assertTrue(shadowService.isForegroundStopped)
        assertTrue(shadowService.isStoppedBySelf)
        service.onDestroy()
    }

    @Test
    fun notificationBuilderCreatesPublicOngoingWorkoutWithMutableExplicitQuickReply() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val notification = RestTimerOngoingNotificationBuilder.build(
            context,
            WorkoutNotificationRenderState.PendingSet(
                sessionId = 42L,
                workoutName = "Treino A",
                set = SessionSetEntity(
                    id = 17L,
                    sessionId = 42L,
                    exerciseNameSnapshot = "Supino Reto",
                    equipmentNameSnapshot = "Barra",
                    exerciseOrderIndex = 0,
                    setNumber = 2,
                    weightKg = 80.0,
                    reps = 10,
                    trackingTypeSnapshot = ExerciseTrackingType.WEIGHT_REPS
                ),
                exerciseSetCount = 4,
                pendingExerciseOrderIndexes = listOf(0, 1),
                completedSetsCount = 3,
                totalSetsCount = 12,
                metricsSummary = "80 kg × 10",
                lastInputError = null
            )
        )

        assertEquals(Notification.CATEGORY_WORKOUT, notification.category)
        assertEquals(Notification.VISIBILITY_PUBLIC, notification.visibility)
        assertTrue(notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertNotNull(notification.deleteIntent)
        assertEquals(
            WorkoutNotificationDeleteReceiver::class.java.name,
            shadowOf(notification.deleteIntent).savedIntent.component?.className
        )
        assertEquals(3, notification.actions.size)
        assertEquals("Concluir", notification.actions[0].title.toString())
        assertEquals("Editar", notification.actions[1].title.toString())
        assertEquals(1, notification.actions[1].remoteInputs.size)
        assertEquals("Próx. exerc.", notification.actions[2].title.toString())
        assertTrue(notification.actions.all { !it.isAuthenticationRequired })

        val quickReplyPendingIntent = shadowOf(notification.actions[1].actionIntent)
        assertFalse(quickReplyPendingIntent.isImmutable)
        assertEquals(
            RestTimerForegroundService::class.java.name,
            quickReplyPendingIntent.savedIntent.component?.className
        )
        assertEquals(
            42L,
            shadowOf(notification.contentIntent).savedIntent.getLongExtra(
                WorkoutNotificationIntentContract.EXTRA_OPEN_ACTIVE_WORKOUT_SESSION_ID,
                -1L
            )
        )

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = manager.getNotificationChannel(RestTimerOngoingNotificationBuilder.ONGOING_CHANNEL_ID)
        assertEquals(NotificationManager.IMPORTANCE_LOW, channel.importance)
        assertEquals(Notification.VISIBILITY_PUBLIC, channel.lockscreenVisibility)
        assertFalse(channel.canShowBadge())
    }

    @Test
    fun notificationBuilderHandlesAllRenderStatesAndTrackingHints() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val inactive = RestTimerOngoingNotificationBuilder.build(context, WorkoutNotificationRenderState.Inactive)
        assertNotNull(inactive)

        val completed = RestTimerOngoingNotificationBuilder.build(
            context,
            WorkoutNotificationRenderState.AllSetsCompleted(
                sessionId = 42L,
                workoutName = "Treino B",
                completedSetsCount = 6,
                totalSetsCount = 6
            )
        )
        assertTrue(completed.actions.isNullOrEmpty())

        val pausedTimer = RestTimerOngoingNotificationBuilder.build(
            context,
            WorkoutNotificationRenderState.RestTimer(
                timer = com.gymslut.app.feature.workout.RestTimerState(
                    isActive = true,
                    isPaused = true,
                    remainingSeconds = 25,
                    exerciseName = "Agachamento",
                    ownerSessionId = 42L,
                    ownerExerciseOrderIndex = 0
                ),
                sessionId = 42L,
                nextSetId = 2L,
                nextSetNumber = 2,
                exerciseSetCount = 4,
                nextSetSummary = "100 kg × 8",
                completedSetsCount = 1,
                totalSetsCount = 8
            )
        )
        assertEquals(2, pausedTimer.actions.size)

        listOf(
            ExerciseTrackingType.BODYWEIGHT_REPS,
            ExerciseTrackingType.DURATION,
            ExerciseTrackingType.CARDIO_TIME_DISTANCE
        ).forEach { trackingType ->
            val pending = RestTimerOngoingNotificationBuilder.build(
                context,
                WorkoutNotificationRenderState.PendingSet(
                    sessionId = 42L,
                    workoutName = "Treino C",
                    set = SessionSetEntity(
                        id = 20L,
                        sessionId = 42L,
                        exerciseNameSnapshot = "Prancha",
                        equipmentNameSnapshot = "Peso corporal",
                        exerciseOrderIndex = 0,
                        setNumber = 1,
                        weightKg = 0.0,
                        reps = 0,
                        trackingTypeSnapshot = trackingType
                    ),
                    exerciseSetCount = 3,
                    pendingExerciseOrderIndexes = listOf(0),
                    completedSetsCount = 0,
                    totalSetsCount = 3,
                    metricsSummary = "45s",
                    lastInputError = "Formato inválido"
                )
            )
            assertEquals(2, pending.actions.size)
            assertEquals(1, pending.actions[1].remoteInputs.size)
        }
    }

    private object NoOpNotifier : RestAlertNotifier {
        override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) = Unit
        override fun cancelNotification() = Unit
    }

    private object NoOpServiceController : RestTimerServiceController {
        override fun start() = Unit
        override fun stop() = Unit
    }

    private class SimplePrefsRepo : PreferencesRepository {
        override val themeMode: Flow<ThemeMode> = flowOf(ThemeMode.DEFAULT)
        override val workoutPreferences: Flow<WorkoutPreferences> = MutableStateFlow(WorkoutPreferences())
        override suspend fun setThemeMode(mode: ThemeMode) = Unit
        override suspend fun setKeepScreenOn(enabled: Boolean) = Unit
        override suspend fun setHapticFeedbackEnabled(enabled: Boolean) = Unit
        override suspend fun setAutoStartRestTimer(enabled: Boolean) = Unit
        override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) = Unit
    }
}
