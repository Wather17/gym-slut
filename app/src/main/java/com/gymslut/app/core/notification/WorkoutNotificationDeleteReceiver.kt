package com.gymslut.app.core.notification

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.annotation.SuppressLint
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class WorkoutNotificationDeleteReceiver : BroadcastReceiver() {
    @Inject lateinit var controller: ActiveWorkoutNotificationController
    @Inject lateinit var repostGuard: WorkoutNotificationRepostGuard

    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                controller.awaitInitialState()
                val state = controller.renderState.value
                if (state !is WorkoutNotificationRenderState.Inactive &&
                    notificationsAllowed(context) &&
                    repostGuard.guard.allowRepost()
                ) {
                    repostNotification(context, state)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun notificationsAllowed(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED)

    @SuppressLint("MissingPermission")
    private fun repostNotification(context: Context, state: WorkoutNotificationRenderState) {
        runCatching {
            NotificationManagerCompat.from(context).notify(
                RestTimerOngoingNotificationBuilder.ONGOING_NOTIFICATION_ID,
                RestTimerOngoingNotificationBuilder.build(context, state)
            )
        }.onSuccess { controller.recordNotificationRepost() }
    }
}
