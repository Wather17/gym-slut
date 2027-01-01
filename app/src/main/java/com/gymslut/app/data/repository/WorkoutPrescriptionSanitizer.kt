package com.gymslut.app.data.repository

import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.WorkoutExerciseEntity

/**
 * Sanitiza prescrições de ficha ([WorkoutExerciseEntity]) ao alterar ou substituir
 * exercícios entre modos de [ExerciseTrackingType] diferentes.
 */
object WorkoutPrescriptionSanitizer {
    const val DEFAULT_REPS = 10
    const val DEFAULT_WEIGHT_REST_SECONDS = 60
    const val DEFAULT_DURATION_SECONDS = 45
    const val DEFAULT_CARDIO_DURATION_SECONDS = 1200

    fun sanitizeForTrackingType(
        existing: WorkoutExerciseEntity,
        newTrackingType: ExerciseTrackingType,
        previousTrackingType: ExerciseTrackingType? = null
    ): WorkoutExerciseEntity = when (newTrackingType) {
        ExerciseTrackingType.WEIGHT_REPS,
        ExerciseTrackingType.BODYWEIGHT_REPS -> {
            val fromTimeOrCardio = previousTrackingType == ExerciseTrackingType.DURATION ||
                previousTrackingType == ExerciseTrackingType.CARDIO_TIME_DISTANCE
            val safeReps = if (fromTimeOrCardio || existing.targetReps <= 1) {
                DEFAULT_REPS
            } else {
                existing.targetReps
            }
            existing.copy(
                targetReps = safeReps,
                targetRepsMin = existing.targetRepsMin?.takeIf { !fromTimeOrCardio && it in 1..safeReps },
                restSeconds = if (existing.restSeconds <= 0) DEFAULT_WEIGHT_REST_SECONDS else existing.restSeconds,
                targetDurationSeconds = null,
                targetDistanceKm = null
            )
        }

        ExerciseTrackingType.DURATION -> {
            val preservedDuration = if (previousTrackingType == ExerciseTrackingType.CARDIO_TIME_DISTANCE) {
                DEFAULT_DURATION_SECONDS
            } else {
                existing.targetDurationSeconds?.takeIf { it > 0 } ?: DEFAULT_DURATION_SECONDS
            }
            existing.copy(
                targetReps = 1,
                targetRepsMin = null,
                restSeconds = if (existing.restSeconds <= 0) DEFAULT_DURATION_SECONDS else existing.restSeconds,
                targetDurationSeconds = preservedDuration,
                targetDistanceKm = null
            )
        }

        ExerciseTrackingType.CARDIO_TIME_DISTANCE -> existing.copy(
            targetSets = 1,
            targetReps = 1,
            targetRepsMin = null,
            restSeconds = 0,
            targetDurationSeconds = existing.targetDurationSeconds?.takeIf { it > 0 }
                ?: DEFAULT_CARDIO_DURATION_SECONDS,
            targetDistanceKm = existing.targetDistanceKm
        )
    }
}
