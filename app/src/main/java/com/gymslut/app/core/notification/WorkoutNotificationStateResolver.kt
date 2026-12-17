package com.gymslut.app.core.notification

import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.workout.ExerciseMetricsFormatter
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.feature.workout.RestTimerState
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

enum class WorkoutNotificationMode {
    INACTIVE,
    WORKOUT_SET,
    REST_TIMER,
    ALL_COMPLETED
}

sealed interface WorkoutNotificationRenderState {
    val mode: WorkoutNotificationMode

    data object Inactive : WorkoutNotificationRenderState {
        override val mode = WorkoutNotificationMode.INACTIVE
    }

    data class RestTimer(
        val timer: RestTimerState,
        val sessionId: Long?,
        val nextSetId: Long?,
        val nextSetNumber: Int?,
        val exerciseSetCount: Int?,
        val nextSetSummary: String?,
        val completedSetsCount: Int?,
        val totalSetsCount: Int?
    ) : WorkoutNotificationRenderState {
        override val mode = WorkoutNotificationMode.REST_TIMER
    }

    data class PendingSet(
        val sessionId: Long,
        val workoutName: String,
        val set: SessionSetEntity,
        val exerciseSetCount: Int,
        val pendingExerciseOrderIndexes: List<Int>,
        val completedSetsCount: Int,
        val totalSetsCount: Int,
        val metricsSummary: String,
        val lastInputError: String?
    ) : WorkoutNotificationRenderState {
        override val mode = WorkoutNotificationMode.WORKOUT_SET
    }

    data class AllSetsCompleted(
        val sessionId: Long,
        val workoutName: String,
        val completedSetsCount: Int,
        val totalSetsCount: Int
    ) : WorkoutNotificationRenderState {
        override val mode = WorkoutNotificationMode.ALL_COMPLETED
    }
}

/** Resolve o snapshot observável da sessão em um estado pequeno para a notificação. */
object WorkoutNotificationStateResolver {

    fun resolve(
        session: WorkoutSessionEntity?,
        sets: List<SessionSetEntity>,
        timer: RestTimerState,
        preferences: WorkoutPreferences,
        focusedExerciseOrderIndex: Int? = null,
        lastInputError: String? = null
    ): WorkoutNotificationRenderState {
        val visibleSession = session?.takeIf {
            it.finishedAtEpochMs == null && preferences.workoutNotificationControlEnabled
        }
        val sessionSets = if (visibleSession != null) sets else emptyList()
        val pending = sessionSets.filterNot { it.completed }
        val focused = focusedPendingSet(pending, focusedExerciseOrderIndex)
        val completedCount = sessionSets.count { it.completed }
        val totalCount = sessionSets.size

        if (timer.isActive) {
            return WorkoutNotificationRenderState.RestTimer(
                timer = timer,
                sessionId = visibleSession?.id,
                nextSetId = focused?.id,
                nextSetNumber = focused?.setNumber,
                exerciseSetCount = focused?.let { target ->
                    sessionSets.count { it.exerciseOrderIndex == target.exerciseOrderIndex }
                },
                nextSetSummary = focused?.let(::formatMetrics),
                completedSetsCount = visibleSession?.let { completedCount },
                totalSetsCount = visibleSession?.let { totalCount }
            )
        }

        if (visibleSession == null) return WorkoutNotificationRenderState.Inactive
        if (focused == null) {
            return WorkoutNotificationRenderState.AllSetsCompleted(
                sessionId = visibleSession.id,
                workoutName = visibleSession.workoutNameSnapshot,
                completedSetsCount = completedCount,
                totalSetsCount = totalCount
            )
        }

        return WorkoutNotificationRenderState.PendingSet(
            sessionId = visibleSession.id,
            workoutName = visibleSession.workoutNameSnapshot,
            set = focused,
            exerciseSetCount = sessionSets.count { it.exerciseOrderIndex == focused.exerciseOrderIndex },
            pendingExerciseOrderIndexes = pending.map { it.exerciseOrderIndex }.distinct().sorted(),
            completedSetsCount = completedCount,
            totalSetsCount = totalCount,
            metricsSummary = formatMetrics(focused),
            lastInputError = lastInputError
        )
    }

    private fun focusedPendingSet(
        pending: List<SessionSetEntity>,
        requestedExerciseOrderIndex: Int?
    ): SessionSetEntity? {
        if (pending.isEmpty()) return null
        val groups = pending.groupBy { it.exerciseOrderIndex }.toSortedMap()
        val focusIndex = requestedExerciseOrderIndex?.takeIf { it in groups.keys }
            ?: groups.keys.first()
        return groups.getValue(focusIndex).minWithOrNull(compareBy<SessionSetEntity> { it.setNumber }.thenBy { it.id })
    }

    private fun formatMetrics(set: SessionSetEntity): String = ExerciseMetricsFormatter.formatSetSummary(set) { kg ->
        DecimalFormat("0.##", DecimalFormatSymbols(Locale.forLanguageTag("pt-BR"))).format(kg)
    }
}
