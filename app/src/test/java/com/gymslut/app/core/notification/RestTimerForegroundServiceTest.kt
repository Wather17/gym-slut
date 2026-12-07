package com.gymslut.app.core.notification

import android.app.Application
import android.app.Service
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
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
        assertEquals(Service.START_NOT_STICKY, startResult)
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
