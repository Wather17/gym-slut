package com.gymslut.app

import android.graphics.Color
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.gymslut.app.core.debug.DebugToolsEntry
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.navigation.GymSlutAppShell
import com.gymslut.app.core.navigation.resolveTopBarGamificationLevel
import com.gymslut.app.core.notification.ActiveWorkoutNotificationController
import com.gymslut.app.core.notification.WorkoutNotificationIntentContract
import com.gymslut.app.core.notification.AlarmManagerReminderScheduler
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.telemetry.ForegroundSessionTracker
import com.gymslut.app.core.telemetry.UsageTelemetry
import com.gymslut.app.feature.gamification.GamificationViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Activity única do aplicativo Gym Slut.
 */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var preferencesRepository: PreferencesRepository

    @Inject
    lateinit var debugToolsEntry: DebugToolsEntry

    @Inject
    lateinit var workoutNotificationController: ActiveWorkoutNotificationController

    @Inject
    lateinit var usageTelemetry: UsageTelemetry

    @Inject
    lateinit var foregroundSessionTracker: ForegroundSessionTracker

    private var notificationSessionId by mutableStateOf<Long?>(null)
    private var reminderRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        val initialSessionId = intent.getLongExtra(
            WorkoutNotificationIntentContract.EXTRA_OPEN_ACTIVE_WORKOUT_SESSION_ID,
            -1L
        ).takeIf { it > 0L }
        notificationSessionId = initialSessionId
        reminderRoute = intent.getStringExtra(AlarmManagerReminderScheduler.EXTRA_DEEP_LINK_ROUTE)
            ?.takeIf { com.gymslut.app.core.navigation.isAllowedReminderDeepLinkRoute(it) }
        enableEdgeToEdge()
        setContent {
            val themeMode by preferencesRepository.themeMode.collectAsStateWithLifecycle(
                initialValue = ThemeMode.DEFAULT
            )
            val useDarkTheme = when (themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            DisposableEffect(useDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
                onDispose {}
            }
            val gamificationViewModel: GamificationViewModel = hiltViewModel()
            val gamificationState by gamificationViewModel.uiState.collectAsStateWithLifecycle()
            LifecycleResumeEffect(gamificationViewModel) {
                gamificationViewModel.refreshDate()
                onPauseOrDispose {}
            }
            val topBarGamificationLevel = resolveTopBarGamificationLevel(
                isLoading = gamificationState.isLoading,
                isEnabled = gamificationState.isEnabled,
                level = gamificationState.snapshot?.levelProgress?.level
            )
            GymSlutTheme(themeMode = themeMode) {
                GymSlutAppShell(
                    debugToolsEntry = debugToolsEntry,
                    usageTelemetry = usageTelemetry,
                    gamificationLevel = topBarGamificationLevel,
                    openActiveWorkoutSessionId = notificationSessionId,
                    onActiveWorkoutNavigationConsumed = ::consumeNotificationNavigation,
                    openReminderRoute = reminderRoute,
                    onReminderNavigationConsumed = ::consumeReminderNavigation
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        workoutNotificationController.ensureActiveNotification()
        lifecycleScope.launch(Dispatchers.IO) {
            foregroundSessionTracker.onAppForegrounded()
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val newSessionId = intent.getLongExtra(
            WorkoutNotificationIntentContract.EXTRA_OPEN_ACTIVE_WORKOUT_SESSION_ID,
            -1L
        ).takeIf { it > 0L }
        if (newSessionId != null) {
            notificationSessionId = newSessionId
        }
        val newReminderRoute = intent.getStringExtra(AlarmManagerReminderScheduler.EXTRA_DEEP_LINK_ROUTE)
            ?.takeIf { com.gymslut.app.core.navigation.isAllowedReminderDeepLinkRoute(it) }
        if (newReminderRoute != null) {
            reminderRoute = newReminderRoute
        }
    }

    private fun consumeNotificationNavigation(sessionId: Long) {
        if (notificationSessionId == sessionId) {
            notificationSessionId = null
            intent?.removeExtra(WorkoutNotificationIntentContract.EXTRA_OPEN_ACTIVE_WORKOUT_SESSION_ID)
        }
    }

    private fun consumeReminderNavigation(route: String) {
        if (reminderRoute == route) {
            reminderRoute = null
            intent?.removeExtra(AlarmManagerReminderScheduler.EXTRA_DEEP_LINK_ROUTE)
        }
    }
}
