package com.gymslut.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class PlanTransferPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val planName: String,
    val workouts: List<PlanTransferWorkoutDto>,
    val weeklySchedule: Map<String, String?> = emptyMap()
) {
    companion object {
        const val MIN_SUPPORTED_SCHEMA_VERSION = 1
        const val CURRENT_SCHEMA_VERSION = 2
    }
}

@Serializable
data class PlanTransferWorkoutDto(
    val name: String,
    val exercises: List<PlanTransferExerciseDto>
)

@Serializable
data class PlanTransferExerciseDto(
    val name: String,
    val equipmentName: String? = null,
    val sets: Int = 1,
    val reps: Int? = null,
    val durationSeconds: Int? = null,
    val durationMinutes: Int? = null,
    val distanceKm: Double? = null,
    val restSeconds: Int? = null,
    val repsMin: Int? = null
)

class PlanTransferValidationException(message: String) : IllegalArgumentException(message)
