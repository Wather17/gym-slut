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
        const val CURRENT_SCHEMA_VERSION = 1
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
    val sets: Int,
    val reps: Int,
    val restSeconds: Int = 60
)

class PlanTransferValidationException(message: String) : IllegalArgumentException(message)
