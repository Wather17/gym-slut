package com.gymslut.app.data.repository

import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.WorkoutExerciseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutPrescriptionSanitizerTest {

    private fun baseExercise(
        targetSets: Int = 3,
        targetReps: Int = 12,
        targetRepsMin: Int? = null,
        restSeconds: Int = 60,
        targetDurationSeconds: Int? = 45,
        targetDistanceKm: Double? = 2.5
    ) = WorkoutExerciseEntity(
        id = 1L,
        workoutTemplateId = 10L,
        exerciseId = 100L,
        orderIndex = 0,
        targetSets = targetSets,
        targetReps = targetReps,
        targetRepsMin = targetRepsMin,
        restSeconds = restSeconds,
        targetDurationSeconds = targetDurationSeconds,
        targetDistanceKm = targetDistanceKm
    )

    @Test
    fun sanitizeForTrackingType_weightAndBodyweight_preservesOrResetsRepsAndRest() {
        val preserved = WorkoutPrescriptionSanitizer.sanitizeForTrackingType(
            existing = baseExercise(targetReps = 8, restSeconds = 90),
            newTrackingType = ExerciseTrackingType.WEIGHT_REPS,
            previousTrackingType = ExerciseTrackingType.BODYWEIGHT_REPS
        )
        assertEquals(8, preserved.targetReps)
        assertEquals(90, preserved.restSeconds)
        assertNull(preserved.targetDurationSeconds)
        assertNull(preserved.targetDistanceKm)

        val fromDuration = WorkoutPrescriptionSanitizer.sanitizeForTrackingType(
            existing = baseExercise(targetReps = 10, restSeconds = 0),
            newTrackingType = ExerciseTrackingType.BODYWEIGHT_REPS,
            previousTrackingType = ExerciseTrackingType.DURATION
        )
        assertEquals(WorkoutPrescriptionSanitizer.DEFAULT_REPS, fromDuration.targetReps)
        assertEquals(WorkoutPrescriptionSanitizer.DEFAULT_WEIGHT_REST_SECONDS, fromDuration.restSeconds)

        val fromCardio = WorkoutPrescriptionSanitizer.sanitizeForTrackingType(
            existing = baseExercise(targetReps = 12, restSeconds = 30),
            newTrackingType = ExerciseTrackingType.WEIGHT_REPS,
            previousTrackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE
        )
        assertEquals(WorkoutPrescriptionSanitizer.DEFAULT_REPS, fromCardio.targetReps)
        assertEquals(30, fromCardio.restSeconds)

        val lowRepsSameMode = WorkoutPrescriptionSanitizer.sanitizeForTrackingType(
            existing = baseExercise(targetReps = 1, restSeconds = 60),
            newTrackingType = ExerciseTrackingType.WEIGHT_REPS,
            previousTrackingType = null
        )
        assertEquals(WorkoutPrescriptionSanitizer.DEFAULT_REPS, lowRepsSameMode.targetReps)
    }

    @Test
    fun sanitizeForTrackingType_duration_handlesCardioAndFallbackDuration() {
        val fromCardio = WorkoutPrescriptionSanitizer.sanitizeForTrackingType(
            existing = baseExercise(targetDurationSeconds = 1200, restSeconds = 0),
            newTrackingType = ExerciseTrackingType.DURATION,
            previousTrackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE
        )
        assertEquals(1, fromCardio.targetReps)
        assertEquals(WorkoutPrescriptionSanitizer.DEFAULT_DURATION_SECONDS, fromCardio.targetDurationSeconds)
        assertEquals(WorkoutPrescriptionSanitizer.DEFAULT_DURATION_SECONDS, fromCardio.restSeconds)
        assertNull(fromCardio.targetDistanceKm)

        val preservedDuration = WorkoutPrescriptionSanitizer.sanitizeForTrackingType(
            existing = baseExercise(targetDurationSeconds = 75, restSeconds = 30),
            newTrackingType = ExerciseTrackingType.DURATION,
            previousTrackingType = ExerciseTrackingType.WEIGHT_REPS
        )
        assertEquals(75, preservedDuration.targetDurationSeconds)
        assertEquals(30, preservedDuration.restSeconds)

        val invalidDuration = WorkoutPrescriptionSanitizer.sanitizeForTrackingType(
            existing = baseExercise(targetDurationSeconds = 0, restSeconds = 45),
            newTrackingType = ExerciseTrackingType.DURATION,
            previousTrackingType = null
        )
        assertEquals(WorkoutPrescriptionSanitizer.DEFAULT_DURATION_SECONDS, invalidDuration.targetDurationSeconds)

        val nullDuration = WorkoutPrescriptionSanitizer.sanitizeForTrackingType(
            existing = baseExercise(targetDurationSeconds = null, restSeconds = 45),
            newTrackingType = ExerciseTrackingType.DURATION,
            previousTrackingType = null
        )
        assertEquals(WorkoutPrescriptionSanitizer.DEFAULT_DURATION_SECONDS, nullDuration.targetDurationSeconds)
    }

    @Test
    fun sanitizeForTrackingType_cardio_normalizesSetsRepsRestAndDuration() {
        val preserved = WorkoutPrescriptionSanitizer.sanitizeForTrackingType(
            existing = baseExercise(targetSets = 4, targetReps = 15, restSeconds = 60, targetDurationSeconds = 900, targetDistanceKm = 5.0),
            newTrackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE,
            previousTrackingType = ExerciseTrackingType.WEIGHT_REPS
        )
        assertEquals(1, preserved.targetSets)
        assertEquals(1, preserved.targetReps)
        assertEquals(0, preserved.restSeconds)
        assertEquals(900, preserved.targetDurationSeconds)
        assertEquals(5.0, preserved.targetDistanceKm!!, 0.001)

        val fallbackDuration = WorkoutPrescriptionSanitizer.sanitizeForTrackingType(
            existing = baseExercise(targetDurationSeconds = 0, targetDistanceKm = null),
            newTrackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE
        )
        assertEquals(WorkoutPrescriptionSanitizer.DEFAULT_CARDIO_DURATION_SECONDS, fallbackDuration.targetDurationSeconds)
        assertNull(fallbackDuration.targetDistanceKm)

        val nullDuration = WorkoutPrescriptionSanitizer.sanitizeForTrackingType(
            existing = baseExercise(targetDurationSeconds = null, targetDistanceKm = null),
            newTrackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE
        )
        assertEquals(WorkoutPrescriptionSanitizer.DEFAULT_CARDIO_DURATION_SECONDS, nullDuration.targetDurationSeconds)
    }

    @Test
    fun sanitizeForTrackingType_sanitizesTargetRepsMinAcrossAllModes() {
        val toDuration = WorkoutPrescriptionSanitizer.sanitizeForTrackingType(
            existing = baseExercise(targetReps = 12, targetRepsMin = 8),
            newTrackingType = ExerciseTrackingType.DURATION,
            previousTrackingType = ExerciseTrackingType.WEIGHT_REPS
        )
        assertEquals(1, toDuration.targetReps)
        assertNull(toDuration.targetRepsMin)

        val toCardio = WorkoutPrescriptionSanitizer.sanitizeForTrackingType(
            existing = baseExercise(targetReps = 12, targetRepsMin = 8),
            newTrackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE,
            previousTrackingType = ExerciseTrackingType.WEIGHT_REPS
        )
        assertEquals(1, toCardio.targetReps)
        assertNull(toCardio.targetRepsMin)

        val preservedRange = WorkoutPrescriptionSanitizer.sanitizeForTrackingType(
            existing = baseExercise(targetReps = 12, targetRepsMin = 8),
            newTrackingType = ExerciseTrackingType.BODYWEIGHT_REPS,
            previousTrackingType = ExerciseTrackingType.WEIGHT_REPS
        )
        assertEquals(12, preservedRange.targetReps)
        assertEquals(8, preservedRange.targetRepsMin)

        val invalidRange = WorkoutPrescriptionSanitizer.sanitizeForTrackingType(
            existing = baseExercise(targetReps = 12, targetRepsMin = 11),
            newTrackingType = ExerciseTrackingType.WEIGHT_REPS,
            previousTrackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE
        )
        assertEquals(WorkoutPrescriptionSanitizer.DEFAULT_REPS, invalidRange.targetReps)
        assertNull(invalidRange.targetRepsMin)

        val aboveResetReps = WorkoutPrescriptionSanitizer.sanitizeForTrackingType(
            existing = baseExercise(targetReps = 1, targetRepsMin = 12),
            newTrackingType = ExerciseTrackingType.WEIGHT_REPS,
            previousTrackingType = null
        )
        assertEquals(WorkoutPrescriptionSanitizer.DEFAULT_REPS, aboveResetReps.targetReps)
        assertNull(aboveResetReps.targetRepsMin)
    }
}
