package com.gymslut.app.data.repository

import com.gymslut.app.data.local.dao.ImportExerciseDraft
import com.gymslut.app.data.local.dao.ImportWorkoutDraft
import com.gymslut.app.data.local.dao.PlanDao
import com.gymslut.app.data.local.dao.ScheduleDao
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import com.gymslut.app.data.local.entity.WorkoutExerciseEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.model.DuplicateResourceException
import com.gymslut.app.data.model.PlanTransferValidationException
import com.gymslut.app.data.model.WorkoutExerciseDetail
import com.gymslut.app.data.model.normalizePtBrUniqueKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Contrato de gerenciamento de planos de treino, fichas e cronograma semanal.
 */
interface PlanRepository {
    fun observeAllPlans(): Flow<List<TrainingPlanEntity>>
    fun observeActivePlan(): Flow<TrainingPlanEntity?>
    fun observeTemplatesForPlan(planId: Long): Flow<List<WorkoutTemplateEntity>>
    fun observeWorkoutExercises(workoutTemplateId: Long): Flow<List<WorkoutExerciseDetail>>
    fun observeScheduleForPlan(planId: Long): Flow<List<WeeklyScheduleEntity>>

    suspend fun getPlanById(planId: Long): TrainingPlanEntity?
    suspend fun getTemplateById(templateId: Long): WorkoutTemplateEntity?

    suspend fun createPlan(name: String, createdAtEpochMs: Long = System.currentTimeMillis()): Long
    suspend fun renamePlan(planId: Long, newName: String)
    suspend fun deletePlan(planId: Long)
    suspend fun setActivePlan(planId: Long)

    suspend fun createWorkoutTemplate(planId: Long, name: String): Long
    suspend fun renameWorkoutTemplate(templateId: Long, newName: String)
    suspend fun deleteWorkoutTemplate(templateId: Long)
    suspend fun moveWorkoutTemplate(planId: Long, templateId: Long, moveUp: Boolean)

    suspend fun addExerciseToWorkout(
        workoutTemplateId: Long,
        exerciseId: Long,
        targetSets: Int,
        targetReps: Int,
        restSeconds: Int,
        targetDurationSeconds: Int? = null,
        targetDistanceKm: Double? = null,
        targetRepsMin: Int? = null
    ): Long

    suspend fun updateWorkoutExercise(
        id: Long,
        targetSets: Int,
        targetReps: Int,
        restSeconds: Int,
        targetDurationSeconds: Int? = null,
        targetDistanceKm: Double? = null,
        targetRepsMin: Int? = null
    )

    suspend fun removeWorkoutExercise(id: Long)
    suspend fun moveWorkoutExercise(workoutTemplateId: Long, workoutExerciseId: Long, moveUp: Boolean)

    suspend fun setScheduleDay(planId: Long, dayOfWeek: Int, workoutTemplateId: Long?)

    suspend fun importPlan(
        preview: PlanImportPreview,
        activateOnImport: Boolean,
        createdAtEpochMs: Long = System.currentTimeMillis()
    ): Long

    suspend fun exportPlanToJson(planId: Long): String
}

@Singleton
class RoomPlanRepository @Inject constructor(
    private val planDao: PlanDao,
    private val scheduleDao: ScheduleDao
) : PlanRepository {

    override fun observeAllPlans(): Flow<List<TrainingPlanEntity>> = planDao.observeAll()

    override fun observeActivePlan(): Flow<TrainingPlanEntity?> = planDao.observeActivePlan()

    override fun observeTemplatesForPlan(planId: Long): Flow<List<WorkoutTemplateEntity>> =
        planDao.observeTemplatesForPlan(planId)

    override fun observeWorkoutExercises(workoutTemplateId: Long): Flow<List<WorkoutExerciseDetail>> =
        planDao.observeWorkoutExercisesWithDetails(workoutTemplateId)

    override fun observeScheduleForPlan(planId: Long): Flow<List<WeeklyScheduleEntity>> =
        scheduleDao.observeScheduleForPlan(planId)

    override suspend fun getPlanById(planId: Long): TrainingPlanEntity? = planDao.getById(planId)

    override suspend fun getTemplateById(templateId: Long): WorkoutTemplateEntity? =
        planDao.getTemplateById(templateId)

    override suspend fun createPlan(name: String, createdAtEpochMs: Long): Long {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Informe o nome do plano." }
        return planDao.createPlanWithDefaultSchedule(cleanName, createdAtEpochMs)
    }

    override suspend fun renamePlan(planId: Long, newName: String) {
        val cleanName = newName.trim()
        require(cleanName.isNotEmpty()) { "Informe o nome do plano." }
        val current = planDao.getById(planId) ?: return
        planDao.updatePlan(current.copy(name = cleanName))
    }

    override suspend fun deletePlan(planId: Long) {
        planDao.deletePlanAndEnsureActive(planId)
    }

    override suspend fun setActivePlan(planId: Long) {
        planDao.setActivePlan(planId)
    }

    override suspend fun createWorkoutTemplate(planId: Long, name: String): Long {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Informe o nome do treino." }
        val normalizedKey = cleanName.normalizePtBrUniqueKey()
        if (planDao.getTemplatesForPlan(planId).any { it.name.normalizePtBrUniqueKey() == normalizedKey }) {
            throw DuplicateResourceException("Já existe uma ficha com o nome \"$cleanName\" neste plano.")
        }
        val nextOrder = (planDao.getTemplatesForPlan(planId).maxOfOrNull { it.orderIndex } ?: -1) + 1
        return planDao.insertTemplate(
            WorkoutTemplateEntity(
                planId = planId,
                name = cleanName,
                orderIndex = nextOrder
            )
        )
    }

    override suspend fun renameWorkoutTemplate(templateId: Long, newName: String) {
        val cleanName = newName.trim()
        require(cleanName.isNotEmpty()) { "Informe o nome do treino." }
        val current = planDao.getTemplateById(templateId) ?: return
        val normalizedKey = cleanName.normalizePtBrUniqueKey()
        if (planDao.getTemplatesForPlan(current.planId).any {
                it.id != templateId && it.name.normalizePtBrUniqueKey() == normalizedKey
            }
        ) {
            throw DuplicateResourceException("Já existe uma ficha com o nome \"$cleanName\" neste plano.")
        }
        planDao.updateTemplate(current.copy(name = cleanName))
    }

    override suspend fun deleteWorkoutTemplate(templateId: Long) {
        planDao.deleteTemplateById(templateId)
    }

    override suspend fun moveWorkoutTemplate(planId: Long, templateId: Long, moveUp: Boolean) {
        planDao.moveWorkoutTemplate(planId, templateId, moveUp)
    }

    override suspend fun addExerciseToWorkout(
        workoutTemplateId: Long,
        exerciseId: Long,
        targetSets: Int,
        targetReps: Int,
        restSeconds: Int,
        targetDurationSeconds: Int?,
        targetDistanceKm: Double?,
        targetRepsMin: Int?
    ): Long {
        validatePrescriptionMetrics(
            targetSets, targetReps, restSeconds, targetDurationSeconds, targetDistanceKm, targetRepsMin
        )
        val nextOrder =
            (planDao.getWorkoutExercises(workoutTemplateId).maxOfOrNull { it.orderIndex } ?: -1) + 1
        return planDao.insertWorkoutExercise(
            WorkoutExerciseEntity(
                workoutTemplateId = workoutTemplateId,
                exerciseId = exerciseId,
                orderIndex = nextOrder,
                targetSets = targetSets,
                targetReps = targetReps,
                restSeconds = restSeconds,
                targetDurationSeconds = targetDurationSeconds,
                targetDistanceKm = targetDistanceKm,
                targetRepsMin = targetRepsMin
            )
        )
    }

    override suspend fun updateWorkoutExercise(
        id: Long,
        targetSets: Int,
        targetReps: Int,
        restSeconds: Int,
        targetDurationSeconds: Int?,
        targetDistanceKm: Double?,
        targetRepsMin: Int?
    ) {
        validatePrescriptionMetrics(
            targetSets, targetReps, restSeconds, targetDurationSeconds, targetDistanceKm, targetRepsMin
        )
        val current = planDao.getWorkoutExerciseById(id) ?: return
        planDao.updateWorkoutExercise(
            current.copy(
                targetSets = targetSets,
                targetReps = targetReps,
                restSeconds = restSeconds,
                targetDurationSeconds = targetDurationSeconds,
                targetDistanceKm = targetDistanceKm,
                targetRepsMin = targetRepsMin
            )
        )
    }

    private fun validatePrescriptionMetrics(
        targetSets: Int,
        targetReps: Int,
        restSeconds: Int,
        targetDurationSeconds: Int?,
        targetDistanceKm: Double?,
        targetRepsMin: Int?
    ) {
        require(targetSets in 1..PlanTransferManager.MAX_SETS) {
            "Número de séries deve estar entre 1 e ${PlanTransferManager.MAX_SETS}."
        }
        require(targetReps in 1..PlanTransferManager.MAX_REPS) {
            "Número de repetições deve estar entre 1 e ${PlanTransferManager.MAX_REPS}."
        }
        if (targetRepsMin != null) {
            require(targetRepsMin in 1..targetReps) {
                "O mínimo de repetições deve estar entre 1 e o alvo máximo ($targetReps)."
            }
        }
        require(restSeconds in 0..PlanTransferManager.MAX_REST_SECONDS) {
            "Descanso deve estar entre 0 e ${PlanTransferManager.MAX_REST_SECONDS} segundos."
        }
        if (targetDurationSeconds != null) {
            require(targetDurationSeconds in 1..PlanTransferManager.MAX_DURATION_SECONDS) {
                "Tempo alvo deve estar entre 1 e ${PlanTransferManager.MAX_DURATION_SECONDS} segundos."
            }
        }
        if (targetDistanceKm != null) {
            require(
                targetDistanceKm.isFinite() &&
                    targetDistanceKm >= 0.0 &&
                    targetDistanceKm <= PlanTransferManager.MAX_DISTANCE_KM
            ) {
                "Distância alvo deve estar entre 0 e ${PlanTransferManager.MAX_DISTANCE_KM} km."
            }
        }
    }

    override suspend fun removeWorkoutExercise(id: Long) {
        planDao.deleteWorkoutExerciseAndReindex(id)
    }

    override suspend fun moveWorkoutExercise(
        workoutTemplateId: Long,
        workoutExerciseId: Long,
        moveUp: Boolean
    ) {
        planDao.moveWorkoutExercise(workoutTemplateId, workoutExerciseId, moveUp)
    }

    override suspend fun setScheduleDay(planId: Long, dayOfWeek: Int, workoutTemplateId: Long?) {
        require(dayOfWeek in 1..7) { "Dia da semana inválido: $dayOfWeek" }
        if (workoutTemplateId != null) {
            val template = planDao.getTemplateById(workoutTemplateId)
            require(template != null && template.planId == planId) {
                "Treino não pertence ao plano selecionado."
            }
        }
        scheduleDao.upsertScheduleEntry(
            WeeklyScheduleEntity(
                planId = planId,
                dayOfWeek = dayOfWeek,
                workoutTemplateId = workoutTemplateId
            )
        )
    }

    override suspend fun importPlan(
        preview: PlanImportPreview,
        activateOnImport: Boolean,
        createdAtEpochMs: Long
    ): Long {
        val cleanName = preview.planName.trim()
        if (cleanName.isEmpty()) {
            throw PlanTransferValidationException("Informe o nome do plano.")
        }
        if (!preview.canConfirm) {
            throw PlanTransferValidationException("Resolva todos os exercícios pendentes antes de importar.")
        }
        val workoutDrafts = preview.workouts.map { workout ->
            val activeExercises = workout.exercises
                .filter { !it.ignored && it.resolvedExercise != null }
                .map { item ->
                    val type = item.effectiveTrackingType
                    val sanitizedSets = if (type == com.gymslut.app.data.local.entity.ExerciseTrackingType.CARDIO_TIME_DISTANCE) {
                        1
                    } else {
                        item.sets
                    }
                    val sanitizedReps = when (type) {
                        com.gymslut.app.data.local.entity.ExerciseTrackingType.WEIGHT_REPS,
                        com.gymslut.app.data.local.entity.ExerciseTrackingType.BODYWEIGHT_REPS -> item.reps ?: 10
                        else -> 1
                    }
                    val sanitizedDuration = when (type) {
                        com.gymslut.app.data.local.entity.ExerciseTrackingType.DURATION,
                        com.gymslut.app.data.local.entity.ExerciseTrackingType.CARDIO_TIME_DISTANCE -> item.durationSeconds
                        else -> null
                    }
                    val sanitizedDistance = if (type == com.gymslut.app.data.local.entity.ExerciseTrackingType.CARDIO_TIME_DISTANCE) {
                        item.distanceKm
                    } else {
                        null
                    }
                    val sanitizedRepsMin = when (type) {
                        com.gymslut.app.data.local.entity.ExerciseTrackingType.WEIGHT_REPS,
                        com.gymslut.app.data.local.entity.ExerciseTrackingType.BODYWEIGHT_REPS ->
                            item.repsMin?.takeIf { it in 1..sanitizedReps }
                        else -> null
                    }
                    ImportExerciseDraft(
                        exerciseId = item.resolvedExercise!!.exercise.id,
                        targetSets = sanitizedSets,
                        targetReps = sanitizedReps,
                        restSeconds = item.effectiveRestSeconds,
                        targetDurationSeconds = sanitizedDuration,
                        targetDistanceKm = sanitizedDistance,
                        targetRepsMin = sanitizedRepsMin
                    )
                }
            ImportWorkoutDraft(
                name = workout.name,
                exercises = activeExercises
            )
        }
        return planDao.importPlanTransactional(
            planName = cleanName,
            createdAtEpochMs = createdAtEpochMs,
            activateOnImport = activateOnImport,
            workouts = workoutDrafts,
            weeklyScheduleByWorkoutName = preview.weeklySchedule
        )
    }

    override suspend fun exportPlanToJson(planId: Long): String {
        val plan = planDao.getById(planId)
            ?: throw IllegalArgumentException("Plano não encontrado.")
        val templates = planDao.getTemplatesForPlan(planId)
        require(templates.isNotEmpty()) { "Adicione ao menos uma ficha antes de exportar o plano." }
        val detailsByTemplate = templates.associate { tpl ->
            tpl.id to planDao.getWorkoutExercisesWithDetails(tpl.id)
        }
        require(detailsByTemplate.values.none { it.isEmpty() }) {
            "Todas as fichas do plano precisam ter ao menos um exercício para exportar."
        }
        val schedule = scheduleDao.observeScheduleForPlan(planId).first()
        return PlanTransferManager.exportToJson(
            planName = plan.name,
            templates = templates,
            exercisesByTemplate = detailsByTemplate,
            schedule = schedule
        )
    }
}
