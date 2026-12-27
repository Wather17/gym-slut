package com.gymslut.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import com.gymslut.app.data.local.entity.WorkoutExerciseEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.model.WorkoutExerciseDetail
import kotlinx.coroutines.flow.Flow

@Dao
interface PlanDao {

    @Query("SELECT * FROM training_plans ORDER BY isActive DESC, createdAtEpochMs DESC")
    fun observeAll(): Flow<List<TrainingPlanEntity>>

    @Query("SELECT * FROM training_plans WHERE isActive = 1 LIMIT 1")
    fun observeActivePlan(): Flow<TrainingPlanEntity?>

    @Query("SELECT * FROM training_plans WHERE id = :id")
    suspend fun getById(id: Long): TrainingPlanEntity?

    @Query("SELECT * FROM training_plans WHERE isActive = 1 LIMIT 1")
    suspend fun getActivePlan(): TrainingPlanEntity?

    @Query("SELECT COUNT(*) FROM training_plans")
    suspend fun countPlans(): Int

    @Query("SELECT id FROM training_plans ORDER BY createdAtEpochMs DESC, id DESC LIMIT 1")
    suspend fun getLatestPlanId(): Long?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPlan(plan: TrainingPlanEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDefaultSchedule(entries: List<WeeklyScheduleEntity>)

    @Transaction
    suspend fun createPlanWithDefaultSchedule(name: String, createdAtEpochMs: Long): Long {
        val shouldActivate = getActivePlan() == null
        val planId = insertPlan(
            TrainingPlanEntity(
                name = name,
                isActive = shouldActivate,
                createdAtEpochMs = createdAtEpochMs
            )
        )
        val defaultSchedule = (1..7).map { day ->
            WeeklyScheduleEntity(planId = planId, dayOfWeek = day, workoutTemplateId = null)
        }
        upsertDefaultSchedule(defaultSchedule)
        return planId
    }

    @Update
    suspend fun updatePlan(plan: TrainingPlanEntity)

    @Query("DELETE FROM training_plans WHERE id = :planId")
    suspend fun deletePlanById(planId: Long)

    @Transaction
    suspend fun deletePlanAndEnsureActive(planId: Long) {
        val deletedWasActive = getById(planId)?.isActive == true
        deletePlanById(planId)
        if (deletedWasActive && getActivePlan() == null) {
            val fallbackPlanId = getLatestPlanId()
            if (fallbackPlanId != null) {
                markPlanActive(fallbackPlanId)
            }
        }
    }

    @Query("UPDATE training_plans SET isActive = 0")
    suspend fun clearActivePlans()

    @Query("UPDATE training_plans SET isActive = 1 WHERE id = :planId")
    suspend fun markPlanActive(planId: Long)

    @Transaction
    suspend fun setActivePlan(planId: Long) {
        if (getById(planId) == null) return
        clearActivePlans()
        markPlanActive(planId)
    }

    @Query("SELECT * FROM workout_templates WHERE planId = :planId ORDER BY orderIndex ASC, id ASC")
    fun observeTemplatesForPlan(planId: Long): Flow<List<WorkoutTemplateEntity>>

    @Query("SELECT * FROM workout_templates WHERE planId = :planId ORDER BY orderIndex ASC, id ASC")
    suspend fun getTemplatesForPlan(planId: Long): List<WorkoutTemplateEntity>

    @Query("SELECT * FROM workout_templates WHERE id = :templateId")
    suspend fun getTemplateById(templateId: Long): WorkoutTemplateEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTemplate(template: WorkoutTemplateEntity): Long

    @Update
    suspend fun updateTemplate(template: WorkoutTemplateEntity)

    @Update
    suspend fun updateTemplates(templates: List<WorkoutTemplateEntity>)

    @Query("DELETE FROM workout_templates WHERE id = :templateId")
    suspend fun deleteTemplateById(templateId: Long)

    @Transaction
    suspend fun moveWorkoutTemplate(planId: Long, templateId: Long, moveUp: Boolean) {
        val items = getTemplatesForPlan(planId).toMutableList()
        val index = items.indexOfFirst { it.id == templateId }
        if (index == -1) return
        val targetIndex = if (moveUp) index - 1 else index + 1
        if (targetIndex !in items.indices) return
        val swapped = items[index]
        items[index] = items[targetIndex]
        items[targetIndex] = swapped
        val reindexed = items.mapIndexed { idx, item -> item.copy(orderIndex = idx) }
        updateTemplates(reindexed)
    }

    @Query(
        """
        SELECT we.id, we.workoutTemplateId, we.exerciseId, we.orderIndex,
               we.targetSets, we.targetReps, we.restSeconds,
               e.name AS exerciseName, eq.name AS equipmentName,
               e.trackingType AS trackingType, we.targetDurationSeconds, we.targetDistanceKm,
               we.targetRepsMin, eq.loadIncrementKg AS equipmentLoadIncrementKg
        FROM workout_exercises we
        INNER JOIN exercises e ON we.exerciseId = e.id
        INNER JOIN equipment eq ON e.equipmentId = eq.id
        WHERE we.workoutTemplateId = :workoutTemplateId
        ORDER BY we.orderIndex ASC, we.id ASC
        """
    )
    fun observeWorkoutExercisesWithDetails(workoutTemplateId: Long): Flow<List<WorkoutExerciseDetail>>

    @Query(
        """
        SELECT we.id, we.workoutTemplateId, we.exerciseId, we.orderIndex,
               we.targetSets, we.targetReps, we.restSeconds,
               e.name AS exerciseName, eq.name AS equipmentName,
               e.trackingType AS trackingType, we.targetDurationSeconds, we.targetDistanceKm,
               we.targetRepsMin, eq.loadIncrementKg AS equipmentLoadIncrementKg
        FROM workout_exercises we
        INNER JOIN exercises e ON we.exerciseId = e.id
        INNER JOIN equipment eq ON e.equipmentId = eq.id
        WHERE we.workoutTemplateId = :workoutTemplateId
        ORDER BY we.orderIndex ASC, we.id ASC
        """
    )
    suspend fun getWorkoutExercisesWithDetails(workoutTemplateId: Long): List<WorkoutExerciseDetail>

    @Query("SELECT * FROM workout_exercises WHERE exerciseId = :exerciseId")
    suspend fun getWorkoutExercisesForExercise(exerciseId: Long): List<WorkoutExerciseEntity>

    @Query("SELECT * FROM workout_exercises WHERE workoutTemplateId = :workoutTemplateId ORDER BY orderIndex ASC, id ASC")
    suspend fun getWorkoutExercises(workoutTemplateId: Long): List<WorkoutExerciseEntity>

    @Query("SELECT * FROM workout_exercises WHERE id = :id")
    suspend fun getWorkoutExerciseById(id: Long): WorkoutExerciseEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertWorkoutExercise(item: WorkoutExerciseEntity): Long

    @Update
    suspend fun updateWorkoutExercise(item: WorkoutExerciseEntity)

    @Update
    suspend fun updateWorkoutExercises(items: List<WorkoutExerciseEntity>)

    @Query("DELETE FROM workout_exercises WHERE id = :id")
    suspend fun deleteWorkoutExerciseById(id: Long)

    @Transaction
    suspend fun moveWorkoutExercise(workoutTemplateId: Long, workoutExerciseId: Long, moveUp: Boolean) {
        val items = getWorkoutExercises(workoutTemplateId).toMutableList()
        val index = items.indexOfFirst { it.id == workoutExerciseId }
        if (index == -1) return
        val targetIndex = if (moveUp) index - 1 else index + 1
        if (targetIndex !in items.indices) return
        val swapped = items[index]
        items[index] = items[targetIndex]
        items[targetIndex] = swapped
        val reindexed = items.mapIndexed { idx, item -> item.copy(orderIndex = idx) }
        updateWorkoutExercises(reindexed)
    }

    @Transaction
    suspend fun deleteWorkoutExerciseAndReindex(id: Long) {
        val target = getWorkoutExerciseById(id) ?: return
        deleteWorkoutExerciseById(id)
        val remaining = getWorkoutExercises(target.workoutTemplateId)
        val reindexed = remaining.mapIndexedNotNull { index, item ->
            if (item.orderIndex == index) null else item.copy(orderIndex = index)
        }
        if (reindexed.isNotEmpty()) {
            updateWorkoutExercises(reindexed)
        }
    }

    @Transaction
    suspend fun importPlanTransactional(
        planName: String,
        createdAtEpochMs: Long,
        activateOnImport: Boolean,
        workouts: List<ImportWorkoutDraft>,
        weeklyScheduleByWorkoutName: Map<Int, String?>
    ): Long {
        val shouldActivate = activateOnImport || getActivePlan() == null
        if (shouldActivate) {
            clearActivePlans()
        }
        val planId = insertPlan(
            TrainingPlanEntity(
                name = planName,
                isActive = shouldActivate,
                createdAtEpochMs = createdAtEpochMs
            )
        )
        val templateIdByName = mutableMapOf<String, Long>()
        workouts.forEachIndexed { workoutIdx, workout ->
            val templateId = insertTemplate(
                WorkoutTemplateEntity(
                    planId = planId,
                    name = workout.name,
                    orderIndex = workoutIdx
                )
            )
            templateIdByName[workout.name] = templateId
            workout.exercises.forEachIndexed { exIdx, ex ->
                insertWorkoutExercise(
                    WorkoutExerciseEntity(
                        workoutTemplateId = templateId,
                        exerciseId = ex.exerciseId,
                        orderIndex = exIdx,
                        targetSets = ex.targetSets,
                        targetReps = ex.targetReps,
                        restSeconds = ex.restSeconds,
                        targetDurationSeconds = ex.targetDurationSeconds,
                        targetDistanceKm = ex.targetDistanceKm,
                        targetRepsMin = ex.targetRepsMin
                    )
                )
            }
        }
        val scheduleEntries = (1..7).map { day ->
            val targetName = weeklyScheduleByWorkoutName[day]
            val templateId = targetName?.let { templateIdByName[it] }
            WeeklyScheduleEntity(
                planId = planId,
                dayOfWeek = day,
                workoutTemplateId = templateId
            )
        }
        upsertDefaultSchedule(scheduleEntries)
        return planId
    }
}

data class ImportWorkoutDraft(
    val name: String,
    val exercises: List<ImportExerciseDraft>
)

data class ImportExerciseDraft(
    val exerciseId: Long,
    val targetSets: Int,
    val targetReps: Int,
    val restSeconds: Int,
    val targetDurationSeconds: Int? = null,
    val targetDistanceKm: Double? = null,
    val targetRepsMin: Int? = null
)
