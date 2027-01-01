package com.gymslut.app.core.notification

import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.core.workout.RestTimerDurationResolver
import com.gymslut.app.data.repository.SessionRepository
import com.gymslut.app.feature.workout.RestTimerSessionManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** Serializa a conclusão da série e o disparo do descanso para UI e notificação. */
@Singleton
class WorkoutSetCompletionHandler internal constructor(
    private val sessionRepository: SessionRepository,
    private val preferencesRepository: PreferencesRepository,
    private val restTimerSessionManager: RestTimerSessionManager,
    private val restTimerDurationResolver: RestTimerDurationResolver,
    private val currentTimeMs: () -> Long
) {
    @Inject
    constructor(
        sessionRepository: SessionRepository,
        preferencesRepository: PreferencesRepository,
        restTimerSessionManager: RestTimerSessionManager,
        restTimerDurationResolver: RestTimerDurationResolver,
        currentTimeProvider: CurrentTimeProvider
    ) : this(
        sessionRepository,
        preferencesRepository,
        restTimerSessionManager,
        restTimerDurationResolver,
        currentTimeProvider::nowEpochMs
    )

    private val mutex = Mutex()

    suspend fun complete(
        sessionId: Long,
        setId: Long,
        metrics: WorkoutSetMetrics? = null,
        restSecondsOverride: Int? = null
    ): Boolean = mutex.withLock {
        val session = sessionRepository.observeSession(sessionId).first()
            ?.takeIf { it.finishedAtEpochMs == null }
            ?: return@withLock false
        val set = sessionRepository.observeSetsForSession(sessionId).first()
            .firstOrNull { it.id == setId }
            ?.takeIf { !it.completed }
            ?: return@withLock false

        val updated = set.copy(
            weightKg = metrics?.weightKg ?: set.weightKg,
            reps = metrics?.reps ?: set.reps,
            durationSeconds = metrics?.durationSeconds ?: set.durationSeconds,
            distanceKm = metrics?.distanceKm ?: set.distanceKm,
            completed = true,
            completedAtEpochMs = currentTimeMs()
        )
        sessionRepository.updateSet(updated)

        val preferences = preferencesRepository.workoutPreferences.first()
        val restSeconds = restTimerDurationResolver.resolve(set.restSeconds ?: restSecondsOverride ?: 0)
        if (preferences.autoStartRestTimer && restSeconds > 0) {
            restTimerSessionManager.start(
                exerciseName = set.exerciseNameSnapshot,
                durationSeconds = restSeconds,
                ownerSessionId = sessionId,
                ownerExerciseOrderIndex = set.exerciseOrderIndex
            )
        }
        true
    }
}
