package com.gymslut.app.core.workout

import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.SessionSetEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressionSuggestionEngineTest {
    @Test
    fun completedPrescriptionSuggestsLoadIncrementAndStartsAtRangeFloor() {
        val result = evaluate(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 3,
            targetReps = 12,
            targetRepsMin = 8,
            sets = listOf(
                set(1, weight = 80.0, reps = 12),
                set(2, weight = 82.5, reps = 13),
                set(3, weight = 80.0, reps = 12)
            )
        )

        assertEquals(82.5, result?.suggestedWeightKg ?: 0.0, 0.0)
        assertEquals(8, result?.suggestedReps)
        assertEquals(
            ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_LOAD,
            result?.guidance
        )
    }

    @Test
    fun incompletePrescriptionKeepsPreviousLoadAndIgnoresExtraTestSet() {
        val result = evaluate(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 3,
            targetReps = 12,
            sets = listOf(
                set(1, weight = 80.0, reps = 12),
                set(2, weight = 80.0, reps = 11),
                set(3, weight = 80.0, reps = 12),
                set(4, weight = 100.0, reps = 20)
            )
        )

        assertEquals(80.0, result?.suggestedWeightKg ?: 0.0, 0.0)
        assertEquals(12, result?.suggestedReps)
        assertEquals(
            ProgressionSuggestionEngine.Suggestion.Guidance.KEEP_WORKING,
            result?.guidance
        )
    }

    @Test
    fun loadIncrementUsesSpecifiedBoundaries() {
        val cases = listOf(
            14.5 to 15.5,
            15.0 to 17.0,
            39.8 to 42.0,
            39.5 to 41.5,
            40.0 to 42.5,
            99.5 to 102.0,
            100.0 to 105.0
        )

        cases.forEach { (weight, expected) ->
            val result = evaluate(
                trackingType = ExerciseTrackingType.WEIGHT_REPS,
                targetSets = 1,
                targetReps = 10,
                sets = listOf(set(1, weight = weight, reps = 10))
            )
            assertEquals(expected, result?.suggestedWeightKg ?: 0.0, 0.0)
        }
    }

    @Test
    fun bodyweightAndDurationSuggestOnlyAfterEveryPrescribedSetMeetsTarget() {
        val bodyweight = evaluate(
            trackingType = ExerciseTrackingType.BODYWEIGHT_REPS,
            targetSets = 2,
            targetReps = 10,
            targetRepsMin = 6,
            sets = listOf(set(1, reps = 10), set(2, reps = 11))
        )
        val duration = evaluate(
            trackingType = ExerciseTrackingType.DURATION,
            targetSets = 2,
            targetReps = 1,
            targetDurationSeconds = 45,
            sets = listOf(
                set(1, durationSeconds = 45, trackingType = ExerciseTrackingType.DURATION),
                set(2, durationSeconds = 50, trackingType = ExerciseTrackingType.DURATION)
            )
        )

        assertEquals(11, bodyweight?.suggestedReps)
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_REPS, bodyweight?.guidance)
        assertEquals(50, duration?.suggestedDurationSeconds)
        assertEquals(ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_DURATION, duration?.guidance)
    }

    @Test
    fun noCompletedBaseSetsHasNoSuggestionAndCardioOnlyReportsPreviousSession() {
        val noHistory = evaluate(
            trackingType = ExerciseTrackingType.WEIGHT_REPS,
            targetSets = 2,
            targetReps = 10,
            sets = listOf(set(1, reps = 10, completed = false))
        )
        val cardio = evaluate(
            trackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE,
            targetSets = 1,
            targetReps = 1,
            sets = listOf(set(1, completed = true, trackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE))
        )

        assertNull(noHistory)
        assertEquals(
            ProgressionSuggestionEngine.Suggestion.Guidance.PREVIOUS_SESSION_ONLY,
            cardio?.guidance
        )
    }

    private fun evaluate(
        trackingType: ExerciseTrackingType,
        targetSets: Int,
        targetReps: Int,
        targetRepsMin: Int? = null,
        targetDurationSeconds: Int? = null,
        sets: List<SessionSetEntity>
    ) = ProgressionSuggestionEngine.evaluate(
        trackingType = trackingType,
        targetSets = targetSets,
        targetReps = targetReps,
        targetRepsMin = targetRepsMin,
        targetDurationSeconds = targetDurationSeconds,
        previousSets = sets
    )

    private fun set(
        number: Int,
        weight: Double = 0.0,
        reps: Int = 0,
        durationSeconds: Int? = null,
        completed: Boolean = true,
        trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS
    ) = SessionSetEntity(
        id = number.toLong(),
        sessionId = 1L,
        exerciseId = 1L,
        exerciseNameSnapshot = "Exercício",
        equipmentNameSnapshot = "Equipamento",
        exerciseOrderIndex = 0,
        setNumber = number,
        weightKg = weight,
        reps = reps,
        completed = completed,
        trackingTypeSnapshot = trackingType,
        durationSeconds = durationSeconds
    )
}
