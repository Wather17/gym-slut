package com.gymslut.app.data.model

import androidx.room.Embedded
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.MuscleGroup

/**
 * Projeção de exercício combinado com os dados do aparelho associado.
 */
data class ExerciseWithEquipment(
    @Embedded val exercise: ExerciseEntity,
    val equipmentName: String,
    val equipmentCategory: EquipmentCategory,
    val equipmentNotes: String = "",
    val equipmentDefaultImageKey: String? = null,
    val equipmentCustomImagePath: String? = null
)

/**
 * Snapshot mínimo de um exercício do catálogo e seu aparelho para inserção em sessão.
 */
data class ExerciseSnapshotInfo(
    val exerciseId: Long,
    val exerciseName: String,
    val equipmentName: String,
    val trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS
)

fun List<ExerciseWithEquipment>.filterCatalog(
    searchQuery: String,
    muscleFilter: MuscleGroup?
): List<ExerciseWithEquipment> {
    val query = searchQuery.trim()
    return filter { item ->
        val matchesQuery = query.isEmpty() ||
            item.exercise.name.contains(query, ignoreCase = true) ||
            item.equipmentName.contains(query, ignoreCase = true)
        val matchesMuscle = muscleFilter == null ||
            item.exercise.primaryMuscle == muscleFilter ||
            item.exercise.secondaryMuscle == muscleFilter
        matchesQuery && matchesMuscle
    }
}

/**
 * Projeção de exercício prescrito em uma ficha com detalhes do catálogo.
 */
data class WorkoutExerciseDetail(
    val id: Long,
    val workoutTemplateId: Long,
    val exerciseId: Long,
    val orderIndex: Int,
    val targetSets: Int,
    val targetReps: Int,
    val restSeconds: Int,
    val exerciseName: String,
    val equipmentName: String,
    val trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS,
    val targetDurationSeconds: Int? = null,
    val targetDistanceKm: Double? = null
)

/**
 * Exceção de domínio lançada quando uma exclusão viola integridade referencial em uso.
 */
class ResourceInUseException(message: String) : IllegalStateException(message)

/**
 * Exceção de domínio lançada quando um registro único (ex.: nome de aparelho) já existe.
 */
class DuplicateResourceException(message: String) : IllegalArgumentException(message)
