package com.gymslut.app.core.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.getSystemService
import com.gymslut.app.data.repository.ReminderRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

interface ReminderScheduler {
    suspend fun schedule(reminder: ReminderConfig)
    suspend fun cancel(id: String)
    fun cancelNotification(id: String)
    suspend fun rescheduleAll()
    suspend fun dispatchNow(id: String)
}

@Singleton
class AlarmManagerReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: ReminderRepository
) : ReminderScheduler {
    private val alarmManager get() = context.getSystemService<AlarmManager>()

    override suspend fun schedule(reminder: ReminderConfig) {
        cancelAlarms(reminder.id)
        if (!reminder.enabled) return
        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        val regular = ReminderScheduleCalculator.nextOccurrence(reminder, now, zone)
        val snooze = reminder.snoozedUntilEpochMs?.let(Instant::ofEpochMilli)
        val next = listOfNotNull(regular, snooze?.takeIf { it.isAfter(now) }).minOrNull() ?: return
        alarmManager?.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            next.toEpochMilli(),
            alarmIntent(reminder.id, snooze?.let { next == it } == true)
        )
    }

    override suspend fun cancel(id: String) = cancelAlarms(id)
    override fun cancelNotification(id: String) = ReminderNotifier.cancelById(id, context)

    override suspend fun rescheduleAll() {
        repository.getEnabled().forEach { schedule(it) }
    }

    override suspend fun dispatchNow(id: String) {
        ReminderDispatchWorker.enqueue(context, id)
    }

    private fun cancelAlarms(id: String) {
        alarmManager?.cancel(alarmIntent(id, false))
        alarmManager?.cancel(alarmIntent(id, true))
    }

    private fun alarmIntent(id: String, snooze: Boolean): PendingIntent {
        val intent = Intent(context, ReminderAlarmReceiver::class.java)
            .setAction(if (snooze) ACTION_SNOOZE else ACTION_REGULAR)
            .putExtra(EXTRA_REMINDER_ID, id)
        return PendingIntent.getBroadcast(
            context, (id.hashCode() * 31) + if (snooze) 1 else 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val EXTRA_REMINDER_ID = "com.gymslut.app.extra.REMINDER_ID"
        const val EXTRA_DEEP_LINK_ROUTE = "com.gymslut.app.extra.DEEP_LINK_ROUTE"
        const val ACTION_REGULAR = "com.gymslut.app.action.REMINDER_REGULAR"
        const val ACTION_SNOOZE = "com.gymslut.app.action.REMINDER_SNOOZE"
        const val ACTION_RESCHEDULE = "com.gymslut.app.action.REMINDER_RESCHEDULE"
        const val ACTION_DISPATCH = "com.gymslut.app.action.REMINDER_DISPATCH"
    }
}

@Singleton
class ReminderManager @Inject constructor(
    private val repository: ReminderRepository,
    private val scheduler: ReminderScheduler
) {
    suspend fun save(reminder: ReminderConfig) {
        scheduler.cancel(reminder.id)
        scheduler.cancelNotification(reminder.id)
        repository.upsert(reminder)
        scheduler.schedule(reminder)
    }

    suspend fun setEnabled(id: String, enabled: Boolean) {
        val reminder = repository.get(id) ?: return
        save(reminder.copy(enabled = enabled, snoozedUntilEpochMs = if (enabled) reminder.snoozedUntilEpochMs else null))
    }

    suspend fun delete(id: String) {
        scheduler.cancel(id)
        scheduler.cancelNotification(id)
        repository.delete(id)
    }

    suspend fun rescheduleAll() = scheduler.rescheduleAll()

    suspend fun dispatchNow(id: String) = scheduler.dispatchNow(id)

    suspend fun checkAllNow() {
        repository.getEnabled().forEach { scheduler.dispatchNow(it.id) }
    }

    suspend fun clearAll() {
        repository.getEnabled().forEach { reminder ->
            scheduler.cancel(reminder.id)
            scheduler.cancelNotification(reminder.id)
            repository.delete(reminder.id)
        }
    }

}
