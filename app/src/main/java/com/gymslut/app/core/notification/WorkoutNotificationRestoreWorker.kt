package com.gymslut.app.core.notification

import android.annotation.SuppressLint
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.data.repository.SessionRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

@HiltWorker
class WorkoutNotificationRestoreWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val sessionRepository: SessionRepository,
    private val preferencesRepository: PreferencesRepository,
    private val controller: ActiveWorkoutNotificationController
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val session = sessionRepository.observeInProgressSession().first()
        val preferences = preferencesRepository.workoutPreferences.first()
        if (session == null || !preferences.workoutNotificationControlEnabled) return Result.success()

        controller.start()
        controller.awaitInitialState()
        val state = controller.renderState.value
        if (state is WorkoutNotificationRenderState.Inactive || !notificationsAllowed()) return Result.success()

        if (!controller.ensureActiveNotificationNow()) {
            publishFallback(state)
        }
        return Result.success()
    }

    @SuppressLint("MissingPermission")
    private fun publishFallback(state: WorkoutNotificationRenderState) {
        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(
                RestTimerOngoingNotificationBuilder.ONGOING_NOTIFICATION_ID,
                RestTimerOngoingNotificationBuilder.build(applicationContext, state)
            )
        }
    }

    private fun notificationsAllowed(): Boolean =
        NotificationManagerCompat.from(applicationContext).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    applicationContext,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED)

    companion object {
        const val UNIQUE_WORK_NAME = "restore-active-workout-notification"
    }
}
