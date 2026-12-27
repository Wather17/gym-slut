package com.gymslut.app.data.model

import androidx.room.Embedded
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.localization.CatalogLocalization
import java.text.Normalizer
import java.util.Locale

private val DIACRITICS_REGEX = Regex("\\p{Mn}+")
private val PT_BR_LOCALE: Locale = Locale.forLanguageTag("pt-BR")

internal fun String.normalizePtBrSearch(): String =
    Normalizer.normalize(trim(), Normalizer.Form.NFD)
        .replace(DIACRITICS_REGEX, "")
        .lowercase(Locale.ROOT)

internal fun String.normalizePtBrUniqueKey(): String =
    trim().lowercase(PT_BR_LOCALE)

/**
 * Projeção de exercício combinado com os dados do aparelho associado.
 */
data class ExerciseWithEquipment(
    @Embedded val exercise: ExerciseEntity,
    val equipmentName: String,
    val equipmentCategory: EquipmentCategory,
    val equipmentNotes: String = "",
    val equipmentDefaultImageKey: String? = null,
    val equipmentCustomImagePath: String? = null,
    val equipmentIsCustom: Boolean = false,
    val equipmentLoadIncrementKg: Double? = null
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
    val query = searchQuery.normalizePtBrSearch()
    return filter { item ->
        val matchesQuery = query.isEmpty() ||
            CatalogLocalization.exerciseSearchTerms(item).any { it.contains(query) }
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
    val targetDistanceKm: Double? = null,
    val targetRepsMin: Int? = null,
    val equipmentLoadIncrementKg: Double? = null
)

/**
 * Exceção de domínio lançada quando uma exclusão viola integridade referencial em uso.
 */
class ResourceInUseException(message: String) : IllegalStateException(message)

/**
 * Exceção de domínio lançada quando um registro único (ex.: nome de aparelho) já existe.
 */
class DuplicateResourceException(message: String) : IllegalArgumentException(message)
