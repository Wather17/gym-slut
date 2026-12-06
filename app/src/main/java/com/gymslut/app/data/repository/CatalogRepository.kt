package com.gymslut.app.data.repository

import android.database.sqlite.SQLiteConstraintException
import com.gymslut.app.core.media.CatalogMediaPaths
import com.gymslut.app.core.media.CatalogMediaStorage
import com.gymslut.app.core.media.NoOpCatalogMediaStorage
import com.gymslut.app.core.media.YouTubeLinkHelper
import com.gymslut.app.data.local.DatabaseTransactionRunner
import com.gymslut.app.data.local.dao.EquipmentDao
import com.gymslut.app.data.local.dao.ExerciseDao
import com.gymslut.app.data.local.dao.PlanDao
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.model.DuplicateResourceException
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.ResourceInUseException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Contrato de acesso e mutação do catálogo de aparelhos e exercícios.
 */
interface CatalogRepository {
    fun observeEquipment(): Flow<List<EquipmentEntity>>
    fun observeExercisesWithEquipment(): Flow<List<ExerciseWithEquipment>>

    suspend fun createEquipment(
        name: String,
        category: EquipmentCategory,
        notes: String = "",
        customImagePath: String? = null
    ): Long

    suspend fun updateEquipment(
        id: Long,
        name: String,
        category: EquipmentCategory,
        notes: String = "",
        customImagePath: String? = null
    )

    suspend fun deleteEquipment(id: Long)

    suspend fun createExercise(
        name: String,
        primaryMuscle: MuscleGroup,
        secondaryMuscle: MuscleGroup?,
        equipmentId: Long,
        notes: String = "",
        youtubeUrl: String? = null,
        customImagePath: String? = null,
        trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS
    ): Long

    suspend fun updateExercise(
        id: Long,
        name: String,
        primaryMuscle: MuscleGroup,
        secondaryMuscle: MuscleGroup?,
        equipmentId: Long,
        notes: String = "",
        youtubeUrl: String? = null,
        customImagePath: String? = null,
        trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS
    )

    suspend fun deleteExercise(id: Long)
}

@Singleton
class RoomCatalogRepository @Inject constructor(
    private val equipmentDao: EquipmentDao,
    private val exerciseDao: ExerciseDao,
    private val mediaStorage: CatalogMediaStorage = NoOpCatalogMediaStorage,
    private val planDao: PlanDao? = null,
    private val transactionRunner: DatabaseTransactionRunner = object : DatabaseTransactionRunner {
        override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
    }
) : CatalogRepository {

    override fun observeEquipment(): Flow<List<EquipmentEntity>> = equipmentDao.observeAll()

    override fun observeExercisesWithEquipment(): Flow<List<ExerciseWithEquipment>> =
        exerciseDao.observeAllWithEquipment()

    override suspend fun createEquipment(
        name: String,
        category: EquipmentCategory,
        notes: String,
        customImagePath: String?
    ): Long {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Informe o nome do aparelho." }
        val validatedImagePath = validateOptionalImagePath(customImagePath)
        if (equipmentDao.getByNameIgnoreCase(cleanName) != null) {
            throw DuplicateResourceException("Já existe um aparelho com o nome \"$cleanName\".")
        }
        return equipmentDao.insert(
            EquipmentEntity(
                name = cleanName,
                category = category,
                notes = notes.trim(),
                isCustom = true,
                customImagePath = validatedImagePath
            )
        )
    }

    override suspend fun updateEquipment(
        id: Long,
        name: String,
        category: EquipmentCategory,
        notes: String,
        customImagePath: String?
    ) {
        val current = equipmentDao.getById(id)
            ?: throw IllegalArgumentException("Aparelho não encontrado.")
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Informe o nome do aparelho." }
        val validatedImagePath = validateOptionalImagePath(customImagePath)
        val existingWithName = equipmentDao.getByNameIgnoreCase(cleanName)
        if (existingWithName != null && existingWithName.id != id) {
            throw DuplicateResourceException("Já existe um aparelho com o nome \"$cleanName\".")
        }
        equipmentDao.update(
            current.copy(
                name = cleanName,
                category = category,
                notes = notes.trim(),
                customImagePath = validatedImagePath
            )
        )
        if (current.customImagePath != null && current.customImagePath != validatedImagePath) {
            withContext(Dispatchers.IO) { mediaStorage.deleteImage(current.customImagePath) }
        }
    }

    override suspend fun deleteEquipment(id: Long) {
        val current = equipmentDao.getById(id) ?: return
        if (equipmentDao.countExercisesUsingEquipment(id) > 0) {
            throw ResourceInUseException(
                "Não é possível excluir \"${current.name}\" porque há exercícios vinculados a este aparelho."
            )
        }
        try {
            equipmentDao.delete(current)
            withContext(Dispatchers.IO) { mediaStorage.deleteImage(current.customImagePath) }
        } catch (e: SQLiteConstraintException) {
            throw ResourceInUseException(
                "Não é possível excluir \"${current.name}\" porque ele está em uso."
            )
        }
    }

    override suspend fun createExercise(
        name: String,
        primaryMuscle: MuscleGroup,
        secondaryMuscle: MuscleGroup?,
        equipmentId: Long,
        notes: String,
        youtubeUrl: String?,
        customImagePath: String?,
        trackingType: ExerciseTrackingType
    ): Long {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Informe o nome do exercício." }
        require(equipmentDao.getById(equipmentId) != null) { "Selecione um aparelho válido." }
        val normalizedYoutubeUrl = YouTubeLinkHelper.normalizeAndValidateUrl(youtubeUrl).getOrThrow()
        val validatedImagePath = validateOptionalImagePath(customImagePath)
        if (exerciseDao.getByNameAndEquipment(cleanName, equipmentId) != null) {
            throw DuplicateResourceException("Já existe o exercício \"$cleanName\" neste aparelho.")
        }
        return exerciseDao.insert(
            ExerciseEntity(
                name = cleanName,
                primaryMuscle = primaryMuscle,
                secondaryMuscle = secondaryMuscle?.takeIf { it != primaryMuscle },
                equipmentId = equipmentId,
                notes = notes.trim(),
                isCustom = true,
                youtubeUrl = normalizedYoutubeUrl,
                customImagePath = validatedImagePath,
                trackingType = trackingType
            )
        )
    }

    override suspend fun updateExercise(
        id: Long,
        name: String,
        primaryMuscle: MuscleGroup,
        secondaryMuscle: MuscleGroup?,
        equipmentId: Long,
        notes: String,
        youtubeUrl: String?,
        customImagePath: String?,
        trackingType: ExerciseTrackingType
    ) {
        val current = exerciseDao.getById(id)
            ?: throw IllegalArgumentException("Exercício não encontrado.")
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Informe o nome do exercício." }
        require(equipmentDao.getById(equipmentId) != null) { "Selecione um aparelho válido." }
        val normalizedYoutubeUrl = YouTubeLinkHelper.normalizeAndValidateUrl(youtubeUrl).getOrThrow()
        val validatedImagePath = validateOptionalImagePath(customImagePath)
        val existing = exerciseDao.getByNameAndEquipment(cleanName, equipmentId)
        if (existing != null && existing.id != id) {
            throw DuplicateResourceException("Já existe o exercício \"$cleanName\" neste aparelho.")
        }
        val editedSeededMetadata = !current.isCustom &&
            (trackingType != current.trackingType || normalizedYoutubeUrl != current.youtubeUrl)
        transactionRunner.runInTransaction {
            exerciseDao.update(
                current.copy(
                    name = cleanName,
                    primaryMuscle = primaryMuscle,
                    secondaryMuscle = secondaryMuscle?.takeIf { it != primaryMuscle },
                    equipmentId = equipmentId,
                    notes = notes.trim(),
                    isCustom = current.isCustom || editedSeededMetadata,
                    youtubeUrl = normalizedYoutubeUrl,
                    customImagePath = validatedImagePath,
                    trackingType = trackingType
                )
            )
            if (current.trackingType != trackingType && planDao != null) {
                val linkedPrescriptions = planDao.getWorkoutExercisesForExercise(id)
                if (linkedPrescriptions.isNotEmpty()) {
                    val sanitized = linkedPrescriptions.map { existing ->
                        WorkoutPrescriptionSanitizer.sanitizeForTrackingType(
                            existing = existing,
                            newTrackingType = trackingType,
                            previousTrackingType = current.trackingType
                        )
                    }
                    planDao.updateWorkoutExercises(sanitized)
                }
            }
        }
        if (current.customImagePath != null && current.customImagePath != validatedImagePath) {
            withContext(Dispatchers.IO) { mediaStorage.deleteImage(current.customImagePath) }
        }
    }

    override suspend fun deleteExercise(id: Long) {
        val current = exerciseDao.getById(id) ?: return
        if (exerciseDao.countWorkoutUsages(id) > 0) {
            throw ResourceInUseException(
                "Não é possível excluir \"${current.name}\" porque ele faz parte de uma ou mais fichas de treino."
            )
        }
        try {
            exerciseDao.delete(current)
            withContext(Dispatchers.IO) { mediaStorage.deleteImage(current.customImagePath) }
        } catch (e: SQLiteConstraintException) {
            throw ResourceInUseException(
                "Não é possível excluir \"${current.name}\" porque ele está em uso."
            )
        }
    }

    private fun validateOptionalImagePath(path: String?): String? {
        if (path == null) return null
        require(CatalogMediaPaths.isValidRelativePath(path)) {
            "Caminho de imagem inválido."
        }
        return path
    }
}
