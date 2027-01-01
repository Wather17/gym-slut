package com.gymslut.app.core.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.gymslut.app.MainActivity
import com.gymslut.app.R
import com.gymslut.app.core.locale.AppLocaleHelper
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.data.repository.ReminderRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@HiltWorker
class ReminderDispatchWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: ReminderRepository,
    private val scheduler: ReminderScheduler,
    private val checkers: Set<@JvmSuppressWildcards ReminderEligibilityChecker>,
    private val currentTimeProvider: CurrentTimeProvider
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getString(KEY_ID) ?: return Result.failure()
        val reminder = repository.get(id) ?: return Result.success()
        val now = currentTimeProvider.nowInstant()
        val zone = ZoneId.systemDefault()
        val today = now.atZone(zone).toLocalDate()
        val snoozeDue = reminder.snoozedUntilEpochMs?.let { it <= now.toEpochMilli() } == true
        val regular = ReminderScheduleCalculator.nextOccurrence(reminder, now, zone)
        val isCurrentDateOccurrence = regular != null &&
            !regular.isAfter(now) &&
            regular.atZone(zone).toLocalDate() == today
        if (reminder.enabled && (snoozeDue || (isCurrentDateOccurrence && reminder.lastNotifiedDate != today))) {
            val checker = checkers.firstOrNull { it.domainKey == reminder.domainKey }
            val eligible = checker?.isEligibleToNotify(reminder, today) == true && canNotify()
            if (eligible) {
                ReminderNotifier.show(applicationContext, reminder)
            }
            val completedOnce = reminder.recurrence == ReminderRecurrence.ONCE &&
                (snoozeDue || !eligible || !reminder.snoozeEnabled)
            repository.upsert(reminder.copy(
                snoozedUntilEpochMs = if (snoozeDue) null else reminder.snoozedUntilEpochMs,
                lastNotifiedDate = if (snoozeDue) reminder.lastNotifiedDate else today,
                enabled = reminder.enabled && !completedOnce
            ))
        }
        scheduler.schedule(repository.get(id) ?: return Result.success())
        return Result.success()
    }

    private fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    companion object {
        const val KEY_ID = "reminder_id"
        fun enqueue(context: Context, id: String) {
            val request = OneTimeWorkRequestBuilder<ReminderDispatchWorker>()
                .setInputData(androidx.work.workDataOf(KEY_ID to id))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("reminder-dispatch:$id", ExistingWorkPolicy.REPLACE, request)
        }
    }
}

object ReminderNotifier {
    const val CHANNEL_ID = "reminders_channel"
    fun show(context: Context, reminder: ReminderConfig) {
        if (
            Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        val lContext = AppLocaleHelper.localizedContext(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, lContext.getString(R.string.reminders_channel_name), NotificationManager.IMPORTANCE_DEFAULT)
        )
        val (title, message) = resolveLocalizedReminderText(lContext, reminder)
        val open = PendingIntent.getActivity(
            context, reminder.id.hashCode(),
            android.content.Intent(context, MainActivity::class.java)
                .putExtra(AlarmManagerReminderScheduler.EXTRA_DEEP_LINK_ROUTE, reminder.route)
                .setFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(message)
            .setContentIntent(open)
            .setAutoCancel(true)
            .apply {
                if (reminder.snoozeEnabled) {
                    listOf(15, 30, 60).forEach { minutes ->
                        val snoozeIntent = android.content.Intent(context, ReminderActionReceiver::class.java)
                            .putExtra(AlarmManagerReminderScheduler.EXTRA_REMINDER_ID, reminder.id)
                            .putExtra(ReminderActionReceiver.EXTRA_SNOOZE_MINUTES, minutes)
                        val action = PendingIntent.getBroadcast(
                            context, reminder.id.hashCode() + minutes, snoozeIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        addAction(0, lContext.getString(when (minutes) {
                            15 -> R.string.reminder_snooze_15
                            30 -> R.string.reminder_snooze_30
                            else -> R.string.reminder_snooze_60
                        }), action)
                    }
                }
            }
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(reminder.id.hashCode(), notification)
        }
    }

    internal fun resolveLocalizedReminderText(
        lContext: Context,
        reminder: ReminderConfig
    ): Pair<String, String> {
        val title = when {
            reminder.id == ReminderManager.BODY_WEIGHT_ID && reminder.title == "Hora de registrar o peso" ->
                lContext.getString(R.string.reminder_body_weight_title)
            reminder.id == ReminderManager.WAIST_MEASUREMENT_ID && reminder.title == "Hora de registrar a cintura" ->
                lContext.getString(R.string.reminder_waist_title)
            reminder.id == ReminderManager.ACADEMY_REVIEW_ID && reminder.title == "Hora de revisar na Gym Academy" ->
                lContext.getString(R.string.reminder_academy_title)
            else -> reminder.title
        }
        val message = when {
            reminder.id == ReminderManager.BODY_WEIGHT_ID && reminder.message == "Registre sua pesagem de hoje." ->
                lContext.getString(R.string.reminder_body_weight_message)
            reminder.id == ReminderManager.WAIST_MEASUREMENT_ID && reminder.message == "Registre sua medida de cintura de hoje." ->
                lContext.getString(R.string.reminder_waist_message)
            reminder.id == ReminderManager.ACADEMY_REVIEW_ID && reminder.message == "Você tem cartões pendentes para estudar hoje." -> // i18n-ignore: canonical persisted seed match
                lContext.getString(R.string.reminder_academy_message)
            else -> reminder.message
        }
        return title to message
    }

    fun cancelById(id: String, context: Context) {
        NotificationManagerCompat.from(context).cancel(id.hashCode())
    }
}
