package com.gymslut.app.core.workout

import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.SessionSetEntity
import kotlin.math.round

/**
 * Produces a reversible next-session suggestion from the latest completed prescribed sets.
 */
object ProgressionSuggestionEngine {
    data class Suggestion(
        val suggestedWeightKg: Double? = null,
        val suggestedReps: Int? = null,
        val suggestedDurationSeconds: Int? = null,
        val guidance: Guidance
    ) {
        enum class Guidance {
            INCREASE_LOAD,
            INCREASE_REPS,
            INCREASE_DURATION,
            KEEP_WORKING,
            PREVIOUS_SESSION_ONLY
        }
    }

    fun evaluate(
        trackingType: ExerciseTrackingType,
        targetSets: Int,
        targetReps: Int,
        targetRepsMin: Int? = null,
        targetDurationSeconds: Int? = null,
        previousSets: List<SessionSetEntity>
    ): Suggestion? {
        if (previousSets.isEmpty()) return null

        val prescribedSets = previousSets
            .asSequence()
            .filter { it.completed && it.setNumber in 1..targetSets }
            .sortedBy { it.setNumber }
            .toList()
        val repFloor = targetRepsMin?.takeIf { it in 1..targetReps } ?: targetReps

        return when (trackingType) {
            ExerciseTrackingType.WEIGHT_REPS -> evaluateWeightReps(
                prescribedSets = prescribedSets,
                targetSets = targetSets,
                targetReps = targetReps,
                startingReps = repFloor
            )

            ExerciseTrackingType.BODYWEIGHT_REPS -> evaluateBodyweight(
                prescribedSets = prescribedSets,
                targetSets = targetSets,
                targetReps = targetReps
            )

            ExerciseTrackingType.DURATION -> evaluateDuration(
                prescribedSets = prescribedSets,
                targetSets = targetSets,
                targetDurationSeconds = targetDurationSeconds
            )

            ExerciseTrackingType.CARDIO_TIME_DISTANCE ->
                Suggestion(guidance = Suggestion.Guidance.PREVIOUS_SESSION_ONLY)
        }
    }

    private fun evaluateWeightReps(
        prescribedSets: List<SessionSetEntity>,
        targetSets: Int,
        targetReps: Int,
        startingReps: Int
    ): Suggestion? {
        if (prescribedSets.isEmpty()) return null
        val validSets = prescribedSets.filter { it.weightKg > 0.0 }
        val allPrescriptionCompleted = prescribedSets.size >= targetSets && validSets.size >= targetSets
        if (!allPrescriptionCompleted || validSets.any { it.reps < targetReps }) {
            val load = validSets.minOfOrNull { it.weightKg }
            return Suggestion(
                suggestedWeightKg = load,
                suggestedReps = targetReps,
                guidance = Suggestion.Guidance.KEEP_WORKING
            )
        }

        val baseLoad = validSets.minOf { it.weightKg }
        return Suggestion(
            suggestedWeightKg = roundToHalfKg(baseLoad + loadIncrement(baseLoad)),
            suggestedReps = startingReps,
            guidance = Suggestion.Guidance.INCREASE_LOAD
        )
    }

    private fun evaluateBodyweight(
        prescribedSets: List<SessionSetEntity>,
        targetSets: Int,
        targetReps: Int
    ): Suggestion? {
        if (prescribedSets.isEmpty()) return null
        val allPrescriptionCompleted = prescribedSets.size >= targetSets
        val reachedCeiling = prescribedSets.all { it.reps >= targetReps }
        return if (allPrescriptionCompleted && reachedCeiling) {
            Suggestion(
                suggestedReps = targetReps + 1,
                guidance = Suggestion.Guidance.INCREASE_REPS
            )
        } else {
            Suggestion(
                suggestedReps = targetReps,
                guidance = Suggestion.Guidance.KEEP_WORKING
            )
        }
    }

    private fun evaluateDuration(
        prescribedSets: List<SessionSetEntity>,
        targetSets: Int,
        targetDurationSeconds: Int?
    ): Suggestion? {
        if (prescribedSets.isEmpty()) return null
        val target = targetDurationSeconds ?: return Suggestion(
            guidance = Suggestion.Guidance.PREVIOUS_SESSION_ONLY
        )
        val reachedTarget = prescribedSets.size >= targetSets &&
            prescribedSets.all { (it.durationSeconds ?: 0) >= target }
        return if (reachedTarget) {
            Suggestion(
                suggestedDurationSeconds = target + DURATION_INCREMENT_SECONDS,
                guidance = Suggestion.Guidance.INCREASE_DURATION
            )
        } else {
            Suggestion(
                suggestedDurationSeconds = target,
                guidance = Suggestion.Guidance.KEEP_WORKING
            )
        }
    }

    private fun loadIncrement(weightKg: Double): Double = when {
        weightKg < 15.0 -> 1.0
        weightKg < 40.0 -> 2.0
        weightKg < 100.0 -> 2.5
        else -> 5.0
    }

    private fun roundToHalfKg(weightKg: Double): Double = round(weightKg * 2.0) / 2.0

    private const val DURATION_INCREMENT_SECONDS = 5
}
