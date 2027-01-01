package com.gymslut.app.core.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import androidx.core.app.ServiceCompat
import com.gymslut.app.MainActivity
import com.gymslut.app.R
import com.gymslut.app.core.locale.AppLocaleHelper
import com.gymslut.app.data.local.localization.CatalogLocalization
import com.gymslut.app.feature.workout.RestTimerSessionManager
import com.gymslut.app.feature.workout.RestTimerState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

object WorkoutNotificationIntentContract {
    const val EXTRA_OPEN_ACTIVE_WORKOUT_SESSION_ID = "com.gymslut.app.extra.ACTIVE_WORKOUT_SESSION_ID"
    const val EXTRA_SESSION_ID = "com.gymslut.app.extra.NOTIFICATION_SESSION_ID"
    const val EXTRA_SET_ID = "com.gymslut.app.extra.NOTIFICATION_SET_ID"
    const val EXTRA_QUICK_REPLY = "com.gymslut.app.extra.NOTIFICATION_QUICK_REPLY"
}

/** Constrói a notificação persistente unificada do treino e do descanso. */
object RestTimerOngoingNotificationBuilder {

    const val ONGOING_CHANNEL_ID = "active_workout_ongoing_channel"
    const val ONGOING_NOTIFICATION_ID = 7002
    const val ACTION_ADD_15S = "com.gymslut.app.action.REST_TIMER_ADD_15S"
    const val ACTION_SKIP = "com.gymslut.app.action.REST_TIMER_SKIP"
    const val ACTION_COMPLETE_SET = "com.gymslut.app.action.WORKOUT_COMPLETE_SET"
    const val ACTION_QUICK_REPLY = "com.gymslut.app.action.WORKOUT_QUICK_REPLY"
    const val ACTION_NEXT_EXERCISE = "com.gymslut.app.action.WORKOUT_NEXT_EXERCISE"
    const val ACTION_NOTIFICATION_DELETED = "com.gymslut.app.action.WORKOUT_NOTIFICATION_DELETED"

    fun ensureChannel(context: Context) {
        val lContext = AppLocaleHelper.localizedContext(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            ONGOING_CHANNEL_ID,
            lContext.getString(R.string.workout_ongoing_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    fun build(context: Context, state: WorkoutNotificationRenderState): Notification {
        val lContext = AppLocaleHelper.localizedContext(context)
        val locale = AppLocaleHelper.activeLocale(lContext)
        ensureChannel(lContext)
        val sessionId = when (state) {
            is WorkoutNotificationRenderState.PendingSet -> state.sessionId
            is WorkoutNotificationRenderState.AllSetsCompleted -> state.sessionId
            is WorkoutNotificationRenderState.RestTimer -> state.sessionId
            WorkoutNotificationRenderState.Inactive -> null
        }
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            sessionId?.let {
                putExtra(WorkoutNotificationIntentContract.EXTRA_OPEN_ACTIVE_WORKOUT_SESSION_ID, it)
            }
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            ONGOING_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(context, ONGOING_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentIntent(contentIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setOngoing(true)
            .setDeleteIntent(
                PendingIntent.getBroadcast(
                    context,
                    ONGOING_NOTIFICATION_ID + 6,
                    Intent(context, WorkoutNotificationDeleteReceiver::class.java)
                        .setAction(ACTION_NOTIFICATION_DELETED),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        when (state) {
            WorkoutNotificationRenderState.Inactive -> builder
                .setContentTitle(lContext.getString(R.string.app_name))
                .setContentText("")

            is WorkoutNotificationRenderState.RestTimer -> {
                val prefix = lContext.getString(
                    if (state.timer.isPaused) R.string.workout_notif_rest_paused else R.string.workout_notif_rest
                )
                val exerciseDisplay = CatalogLocalization.localizeExerciseSnapshotName(
                    state.timer.exerciseName,
                    locale = locale
                )
                val body = buildString {
                    append(exerciseDisplay)
                    if (state.nextSetSummary != null && state.nextSetNumber != null && state.exerciseSetCount != null) {
                        append(
                            lContext.getString(
                                R.string.workout_notif_next_set_suffix,
                                state.nextSetNumber,
                                state.exerciseSetCount,
                                state.nextSetSummary
                            )
                        )
                    }
                    if (state.completedSetsCount != null && state.totalSetsCount != null) {
                        append(" • ")
                        append(
                            lContext.resources.getQuantityString(
                                R.plurals.workout_notif_sets_progress,
                                state.totalSetsCount,
                                state.completedSetsCount,
                                state.totalSetsCount
                            )
                        )
                    }
                }
                builder.setContentTitle("$prefix • ${formatCountdown(state.timer.remainingSeconds)}")
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .addAction(
                        action(
                            context = context,
                            title = lContext.getString(R.string.workout_notif_action_add_15s),
                            action = ACTION_ADD_15S,
                            requestCode = ONGOING_NOTIFICATION_ID + 1,
                            sessionId = state.sessionId
                        )
                    )
                    .addAction(
                        action(
                            context = context,
                            title = lContext.getString(R.string.workout_notif_action_skip),
                            action = ACTION_SKIP,
                            requestCode = ONGOING_NOTIFICATION_ID + 2,
                            sessionId = state.sessionId
                        )
                    )
            }

            is WorkoutNotificationRenderState.PendingSet -> {
                val progress = lContext.resources.getQuantityString(
                    R.plurals.workout_notif_sets_progress,
                    state.totalSetsCount,
                    state.completedSetsCount,
                    state.totalSetsCount
                )
                val body = "${state.metricsSummary} • $progress"
                val expandedBody = state.lastInputError?.let { "$body\n$it" } ?: body
                val exerciseDisplay = CatalogLocalization.localizeExerciseSnapshotName(
                    state.set.exerciseNameSnapshot,
                    locale = locale
                )
                builder.setContentTitle(
                    lContext.getString(
                        R.string.workout_notif_pending_title,
                        exerciseDisplay,
                        state.set.setNumber,
                        state.exerciseSetCount
                    )
                )
                    .setContentText(expandedBody)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(expandedBody))
                    .addAction(
                        action(
                            context = context,
                            title = lContext.getString(R.string.workout_notif_action_complete),
                            action = ACTION_COMPLETE_SET,
                            requestCode = ONGOING_NOTIFICATION_ID + 3,
                            sessionId = state.sessionId,
                            setId = state.set.id
                        )
                    )
                    .addAction(quickReplyAction(context, lContext, state))

                if (state.pendingExerciseOrderIndexes.size > 1) {
                    builder.addAction(
                        action(
                            context = context,
                            title = lContext.getString(R.string.workout_notif_action_next_exercise),
                            action = ACTION_NEXT_EXERCISE,
                            requestCode = ONGOING_NOTIFICATION_ID + 5,
                            sessionId = state.sessionId
                        )
                    )
                }
            }

            is WorkoutNotificationRenderState.AllSetsCompleted -> {
                val body = lContext.resources.getQuantityString(
                    R.plurals.workout_notif_completed_body,
                    state.totalSetsCount,
                    state.totalSetsCount
                )
                builder.setContentTitle(
                    lContext.getString(R.string.workout_notif_completed_title, state.workoutName)
                )
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            }
        }
        return builder.build()
    }

    fun build(context: Context, state: RestTimerState): Notification = build(
        context,
        WorkoutNotificationRenderState.RestTimer(
            timer = state,
            sessionId = state.ownerSessionId,
            nextSetId = null,
            nextSetNumber = null,
            exerciseSetCount = null,
            nextSetSummary = null,
            completedSetsCount = null,
            totalSetsCount = null
        )
    )

    private fun action(
        context: Context,
        title: String,
        action: String,
        requestCode: Int,
        sessionId: Long?,
        setId: Long? = null
    ): NotificationCompat.Action {
        val intent = Intent(context, RestTimerForegroundService::class.java).setAction(action).apply {
            sessionId?.let { putExtra(WorkoutNotificationIntentContract.EXTRA_SESSION_ID, it) }
            setId?.let { putExtra(WorkoutNotificationIntentContract.EXTRA_SET_ID, it) }
        }
        val pendingIntent = PendingIntent.getForegroundService(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Action.Builder(0, title, pendingIntent)
            .setAuthenticationRequired(false)
            .build()
    }

    private fun quickReplyAction(
        context: Context,
        lContext: Context,
        state: WorkoutNotificationRenderState.PendingSet
    ): NotificationCompat.Action {
        val label = when (state.set.trackingTypeSnapshot) {
            com.gymslut.app.data.local.entity.ExerciseTrackingType.WEIGHT_REPS ->
                lContext.getString(R.string.workout_notif_reply_weight_reps)
            com.gymslut.app.data.local.entity.ExerciseTrackingType.BODYWEIGHT_REPS ->
                lContext.getString(R.string.workout_notif_reply_bodyweight_reps)
            com.gymslut.app.data.local.entity.ExerciseTrackingType.DURATION ->
                lContext.getString(R.string.workout_notif_reply_duration)
            com.gymslut.app.data.local.entity.ExerciseTrackingType.CARDIO_TIME_DISTANCE ->
                lContext.getString(R.string.workout_notif_reply_cardio)
        }
        val remoteInput = RemoteInput.Builder(WorkoutNotificationIntentContract.EXTRA_QUICK_REPLY)
            .setLabel(label)
            .setAllowFreeFormInput(true)
            .build()
        val intent = Intent(context, RestTimerForegroundService::class.java)
            .setAction(ACTION_QUICK_REPLY)
            .putExtra(WorkoutNotificationIntentContract.EXTRA_SESSION_ID, state.sessionId)
            .putExtra(WorkoutNotificationIntentContract.EXTRA_SET_ID, state.set.id)
        val pendingIntent = PendingIntent.getForegroundService(
            context,
            ONGOING_NOTIFICATION_ID + 4,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        return NotificationCompat.Action.Builder(
            0,
            lContext.getString(R.string.workout_notif_action_edit),
            pendingIntent
        )
            .addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(false)
            .setAuthenticationRequired(false)
            .build()
    }

    fun formatCountdown(totalSeconds: Int): String {
        val clamped = totalSeconds.coerceAtLeast(0)
        val mins = clamped / 60
        val secs = clamped % 60
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

/** Serviço contínuo para o treino ativo e o timer de descanso. */
@AndroidEntryPoint
class RestTimerForegroundService : Service() {

    @Inject lateinit var sessionManager: RestTimerSessionManager
    @Inject lateinit var notificationController: ActiveWorkoutNotificationController

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observeJob: Job? = null
    private var isInForeground = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (this::notificationController.isInitialized) notificationController.start()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        handleAction(intent)
        if (this::notificationController.isInitialized) notificationController.start()
        val state = currentRenderState()
        if (state is WorkoutNotificationRenderState.Inactive) {
            if (this::notificationController.isInitialized && !notificationController.isInitialStateReady) {
                if (!enterForeground(syncingNotification())) {
                    stopForegroundSafely()
                    return START_NOT_STICKY
                }
            } else if (sessionManager.state.value.isActive) {
                if (!enterForeground(RestTimerOngoingNotificationBuilder.build(this, sessionManager.state.value))) {
                    stopForegroundSafely()
                    return START_NOT_STICKY
                }
            } else {
                enterForeground(syncingNotification())
                stopForegroundSafely()
                return START_NOT_STICKY
            }
        } else if (!enterForeground(RestTimerOngoingNotificationBuilder.build(this, state))) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (observeJob?.isActive != true && this::notificationController.isInitialized) {
            observeJob = serviceScope.launch {
                notificationController.awaitInitialState()
                notificationController.renderState.collect { updatedState ->
                    if (updatedState is WorkoutNotificationRenderState.Inactive) {
                        stopForegroundSafely()
                    } else {
                        publish(updatedState)
                    }
                }
            }
        } else if (observeJob?.isActive != true) {
            observeJob = serviceScope.launch {
                sessionManager.state.collect { timerState ->
                    if (!timerState.isActive) stopForegroundSafely()
                    else publish(RestTimerOngoingNotificationBuilder.build(this@RestTimerForegroundService, timerState))
                }
            }
        }
        return START_STICKY
    }

    private fun syncingNotification(): Notification {
        val lContext = AppLocaleHelper.localizedContext(this)
        RestTimerOngoingNotificationBuilder.ensureChannel(lContext)
        return NotificationCompat.Builder(this, RestTimerOngoingNotificationBuilder.ONGOING_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(lContext.getString(R.string.workout_notif_syncing_title))
            .setContentText(lContext.getString(R.string.workout_notif_syncing_body))
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private fun handleAction(intent: Intent?) {
        val action = intent?.action ?: return
        val sessionId = intent.getLongExtra(WorkoutNotificationIntentContract.EXTRA_SESSION_ID, -1L)
        val setId = intent.getLongExtra(WorkoutNotificationIntentContract.EXTRA_SET_ID, -1L)
        when (action) {
            RestTimerOngoingNotificationBuilder.ACTION_ADD_15S -> sessionManager.addSeconds(15)
            RestTimerOngoingNotificationBuilder.ACTION_SKIP -> sessionManager.skip()
            RestTimerOngoingNotificationBuilder.ACTION_COMPLETE_SET -> serviceScope.launch {
                if (sessionId >= 0L && setId >= 0L) notificationController.completeFocusedSet(sessionId, setId)
            }
            RestTimerOngoingNotificationBuilder.ACTION_NEXT_EXERCISE -> serviceScope.launch {
                if (sessionId >= 0L) notificationController.nextExercise(sessionId)
            }
            RestTimerOngoingNotificationBuilder.ACTION_QUICK_REPLY -> {
                val reply = RemoteInput.getResultsFromIntent(intent)
                    ?.getCharSequence(WorkoutNotificationIntentContract.EXTRA_QUICK_REPLY)
                    ?.toString()
                serviceScope.launch {
                    if (sessionId >= 0L && setId >= 0L) {
                        notificationController.submitQuickReply(
                            sessionId = sessionId,
                            setId = setId,
                            reply = reply,
                            locale = AppLocaleHelper.activeLocale(AppLocaleHelper.localizedContext(this@RestTimerForegroundService))
                        )
                    }
                }
            }
        }
    }

    private fun publish(state: WorkoutNotificationRenderState) {
        publish(RestTimerOngoingNotificationBuilder.build(this, state))
    }

    private fun publish(notification: Notification) {
        try {
            NotificationManagerCompat.from(this).notify(
                RestTimerOngoingNotificationBuilder.ONGOING_NOTIFICATION_ID,
                notification
            )
        } catch (_: SecurityException) {
            // Android 13+ pode manter a permissão de notificações desativada.
        }
    }

    private fun currentRenderState(): WorkoutNotificationRenderState =
        if (this::notificationController.isInitialized) {
            notificationController.renderState.value
        } else {
            val timer = sessionManager.state.value
            if (timer.isActive) {
                WorkoutNotificationRenderState.RestTimer(
                    timer = timer,
                    sessionId = timer.ownerSessionId,
                    nextSetId = null,
                    nextSetNumber = null,
                    exerciseSetCount = null,
                    nextSetSummary = null,
                    completedSetsCount = null,
                    totalSetsCount = null
                )
            } else {
                WorkoutNotificationRenderState.Inactive
            }
        }

    private fun enterForeground(notification: Notification): Boolean {
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        return try {
            ServiceCompat.startForeground(
                this,
                RestTimerOngoingNotificationBuilder.ONGOING_NOTIFICATION_ID,
                notification,
                serviceType
            )
            isInForeground = true
            if (this::notificationController.isInitialized) {
                notificationController.markServiceRunning(true)
            }
            true
        } catch (_: IllegalStateException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    private fun stopForegroundSafely() {
        if (isInForeground) {
            runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
            isInForeground = false
        }
        if (this::notificationController.isInitialized) {
            notificationController.markServiceRunning(false)
        }
        stopSelf()
    }

    override fun onDestroy() {
        val wasInForeground = isInForeground
        isInForeground = false
        observeJob?.cancel()
        serviceScope.cancel()
        if (this::notificationController.isInitialized) {
            notificationController.markServiceRunning(false)
            if (wasInForeground &&
                notificationController.renderState.value !is WorkoutNotificationRenderState.Inactive
            ) {
                notificationController.ensureActiveNotification()
            }
        }
        super.onDestroy()
    }
}
