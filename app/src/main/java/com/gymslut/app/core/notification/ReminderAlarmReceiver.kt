package com.gymslut.app.core.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import javax.inject.Inject

@AndroidEntryPoint
class ReminderAlarmReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: ReminderScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(AlarmManagerReminderScheduler.EXTRA_REMINDER_ID) ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { scheduler.dispatchNow(id) } finally { pending.finish() }
        }
    }
}

@AndroidEntryPoint
class ReminderSystemEventReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: ReminderScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val request = OneTimeWorkRequestBuilder<ReminderRescheduleWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "reminders-reschedule", ExistingWorkPolicy.REPLACE, request
        )
    }
}

@AndroidEntryPoint
class ReminderActionReceiver : BroadcastReceiver() {
    @Inject lateinit var repository: com.gymslut.app.data.repository.ReminderRepository
    @Inject lateinit var scheduler: ReminderScheduler
    @Inject lateinit var currentTimeProvider: com.gymslut.app.core.time.CurrentTimeProvider

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(AlarmManagerReminderScheduler.EXTRA_REMINDER_ID) ?: return
        val minutes = intent.getIntExtra(EXTRA_SNOOZE_MINUTES, 0)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val reminder = repository.get(id) ?: return@launch
                if (minutes > 0 && reminder.snoozeEnabled) {
                    repository.upsert(reminder.copy(snoozedUntilEpochMs =
                        ReminderScheduleCalculator.snoozeUntil(currentTimeProvider.nowInstant(), minutes).toEpochMilli()
                    ))
                    (context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager)
                        .cancel(id.hashCode())
                    scheduler.schedule(repository.get(id) ?: return@launch)
                }
            } finally { pending.finish() }
        }
    }

    companion object { const val EXTRA_SNOOZE_MINUTES = "snooze_minutes" }
}
