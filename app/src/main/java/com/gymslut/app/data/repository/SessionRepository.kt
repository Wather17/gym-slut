package com.gymslut.app.data.repository

import com.gymslut.app.data.local.DatabaseTransactionRunner
import com.gymslut.app.data.local.dao.PlanDao
import com.gymslut.app.data.local.dao.SessionDao
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.WorkoutExerciseEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.model.ExerciseHistoryRow
import com.gymslut.app.data.model.SessionWithSets
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Contrato de execução de sessões de treino e consulta de histórico.
 */
interface SessionRepository {
    fun observeInProgressSession(): Flow<WorkoutSessionEntity?>
    fun observeCompletedSessions(): Flow<List<WorkoutSessionEntity>>
    fun observeCompletedSessionsWithSets(): Flow<List<SessionWithSets>>
    fun observeExerciseHistory(exerciseId: Long): Flow<List<ExerciseHistoryRow>>
    fun observeSession(sessionId: Long): Flow<WorkoutSessionEntity?>
    fun observeSetsForSession(sessionId: Long): Flow<List<SessionSetEntity>>

    suspend fun startWorkoutSession(
        workoutTemplateId: Long,
        startedAtEpochMs: Long = System.currentTimeMillis()
    ): Long

    suspend fun updateSet(set: SessionSetEntity)
    suspend fun updateSetWeight(setId: Long, weightKg: Double)
    suspend fun updateSetReps(setId: Long, reps: Int)
    suspend fun updateSetCompleted(setId: Long, completed: Boolean, completedAtEpochMs: Long?)
    suspend fun addExtraSet(sessionId: Long, exerciseOrderIndex: Int): Long
    suspend fun removeSet(setId: Long)

    suspend fun replaceSessionExercise(
        sessionId: Long,
        exerciseOrderIndex: Int,
        newExerciseId: Long,
        fallbackRestSeconds: Int,
        alsoUpdateTemplate: Boolean
    )

    suspend fun removeSessionExercise(
        sessionId: Long,
        exerciseOrderIndex: Int,
        alsoUpdateTemplate: Boolean
    )

    suspend fun finishSession(sessionId: Long, finishedAtEpochMs: Long = System.currentTimeMillis())
    suspend fun discardSession(sessionId: Long)
}

@Singleton
class RoomSessionRepository @Inject constructor(
    private val sessionDao: SessionDao,
    private val planDao: PlanDao,
    private val transactionRunner: DatabaseTransactionRunner
) : SessionRepository {

    constructor(
        sessionDao: SessionDao,
        planDao: PlanDao
    ) : this(
        sessionDao = sessionDao,
        planDao = planDao,
        transactionRunner = object : DatabaseTransactionRunner {
            override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
        }
    )

    override fun observeInProgressSession(): Flow<WorkoutSessionEntity?> =
        sessionDao.observeInProgressSession()

    override fun observeCompletedSessions(): Flow<List<WorkoutSessionEntity>> =
        sessionDao.observeCompletedSessions()

    override fun observeCompletedSessionsWithSets(): Flow<List<SessionWithSets>> =
        sessionDao.observeCompletedSessionsWithSets()

    override fun observeExerciseHistory(exerciseId: Long): Flow<List<ExerciseHistoryRow>> =
        sessionDao.observeCompletedExerciseHistory(exerciseId)

    override fun observeSession(sessionId: Long): Flow<WorkoutSessionEntity?> =
        sessionDao.observeSessionById(sessionId)

    override fun observeSetsForSession(sessionId: Long): Flow<List<SessionSetEntity>> =
        sessionDao.observeSetsForSession(sessionId)

    override suspend fun startWorkoutSession(
        workoutTemplateId: Long,
        startedAtEpochMs: Long
    ): Long {
        val template = planDao.getTemplateById(workoutTemplateId)
            ?: throw IllegalArgumentException("Treino não encontrado.")
        val exercises = planDao.getWorkoutExercisesWithDetails(workoutTemplateId)

        val setsToInsert = mutableListOf<SessionSetEntity>()
        exercises.forEachIndexed { orderIndex, detail ->
            val previousSets = sessionDao.getLatestCompletedSetsForExercise(detail.exerciseId)
            val fallbackLastSet = previousSets.lastOrNull()

            for (setNumber in 1..detail.targetSets) {
                val suggested = previousSets.firstOrNull { it.setNumber == setNumber } ?: fallbackLastSet
                setsToInsert += SessionSetEntity(
                    sessionId = 0L,
                    exerciseId = detail.exerciseId,
                    exerciseNameSnapshot = detail.exerciseName,
                    equipmentNameSnapshot = detail.equipmentName,
                    exerciseOrderIndex = orderIndex,
                    setNumber = setNumber,
                    weightKg = suggested?.weightKg ?: 0.0,
                    reps = suggested?.reps ?: detail.targetReps,
                    completed = false,
                    completedAtEpochMs = null,
                    restSeconds = detail.restSeconds
                )
            }
        }

        return sessionDao.insertSessionWithSets(
            session = WorkoutSessionEntity(
                planId = template.planId,
                workoutTemplateId = template.id,
                workoutNameSnapshot = template.name,
                startedAtEpochMs = startedAtEpochMs,
                finishedAtEpochMs = null
            ),
            sets = setsToInsert
        )
    }

    override suspend fun updateSet(set: SessionSetEntity) {
        sessionDao.updateSet(set)
    }

    override suspend fun updateSetWeight(setId: Long, weightKg: Double) {
        sessionDao.updateSetWeight(setId, weightKg)
    }

    override suspend fun updateSetReps(setId: Long, reps: Int) {
        sessionDao.updateSetReps(setId, reps)
    }

    override suspend fun updateSetCompleted(
        setId: Long,
        completed: Boolean,
        completedAtEpochMs: Long?
    ) {
        sessionDao.updateSetCompleted(setId, completed, completedAtEpochMs)
    }

    override suspend fun addExtraSet(sessionId: Long, exerciseOrderIndex: Int): Long {
        val currentSets = sessionDao.getSetsForSession(sessionId)
            .filter { it.exerciseOrderIndex == exerciseOrderIndex }
        val templateSet = currentSets.lastOrNull()
            ?: throw IllegalArgumentException("Exercício não encontrado na sessão.")
        val nextSetNumber = (currentSets.maxOfOrNull { it.setNumber } ?: 0) + 1
        return sessionDao.insertSet(
            SessionSetEntity(
                sessionId = sessionId,
                exerciseId = templateSet.exerciseId,
                exerciseNameSnapshot = templateSet.exerciseNameSnapshot,
                equipmentNameSnapshot = templateSet.equipmentNameSnapshot,
                exerciseOrderIndex = exerciseOrderIndex,
                setNumber = nextSetNumber,
                weightKg = templateSet.weightKg,
                reps = templateSet.reps,
                completed = false,
                completedAtEpochMs = null,
                restSeconds = templateSet.restSeconds
            )
        )
    }

    override suspend fun removeSet(setId: Long) {
        sessionDao.deleteSetAndRenumber(setId)
    }

    override suspend fun replaceSessionExercise(
        sessionId: Long,
        exerciseOrderIndex: Int,
        newExerciseId: Long,
        fallbackRestSeconds: Int,
        alsoUpdateTemplate: Boolean
    ) {
        transactionRunner.runInTransaction {
            val allSets = sessionDao.getSetsForSession(sessionId)
            val targetSets = allSets.filter { it.exerciseOrderIndex == exerciseOrderIndex }
                .sortedBy { it.setNumber }
            if (targetSets.isEmpty()) {
                throw IllegalArgumentException("Exercício não encontrado na sessão.")
            }

            val newExerciseInfo = sessionDao.getExerciseSnapshotInfo(newExerciseId)
                ?: throw IllegalArgumentException("Exercício substituto não encontrado no catálogo.")

            val oldExerciseId = targetSets.first().exerciseId
            val preservedRestSeconds = targetSets.first().restSeconds ?: fallbackRestSeconds
            val setCount = targetSets.size.coerceAtLeast(1)

            val previousSets = sessionDao.getLatestCompletedSetsForExercise(newExerciseId)
            val fallbackLastSet = previousSets.lastOrNull()

            val replacementSets = (1..setCount).map { setNumber ->
                val suggested = previousSets.firstOrNull { it.setNumber == setNumber } ?: fallbackLastSet
                val oldReps = targetSets.getOrNull(setNumber - 1)?.reps ?: targetSets.first().reps
                SessionSetEntity(
                    sessionId = sessionId,
                    exerciseId = newExerciseInfo.exerciseId,
                    exerciseNameSnapshot = newExerciseInfo.exerciseName,
                    equipmentNameSnapshot = newExerciseInfo.equipmentName,
                    exerciseOrderIndex = exerciseOrderIndex,
                    setNumber = setNumber,
                    weightKg = suggested?.weightKg ?: 0.0,
                    reps = suggested?.reps ?: oldReps,
                    completed = false,
                    completedAtEpochMs = null,
                    restSeconds = preservedRestSeconds
                )
            }

            sessionDao.deleteSetsForExerciseGroup(sessionId, exerciseOrderIndex)
            sessionDao.insertSets(replacementSets)

            if (alsoUpdateTemplate) {
                val match = findMatchingTemplateExercise(sessionId, exerciseOrderIndex, oldExerciseId)
                if (match != null) {
                    planDao.updateWorkoutExercise(match.copy(exerciseId = newExerciseId))
                }
            }
        }
    }

    override suspend fun removeSessionExercise(
        sessionId: Long,
        exerciseOrderIndex: Int,
        alsoUpdateTemplate: Boolean
    ) {
        transactionRunner.runInTransaction {
            val allSets = sessionDao.getSetsForSession(sessionId)
            val distinctIndices = allSets.map { it.exerciseOrderIndex }.distinct()
            if (exerciseOrderIndex !in distinctIndices) return@runInTransaction
            check(distinctIndices.size > 1) {
                "Não é possível excluir o único exercício do treino."
            }

            val oldExerciseId = allSets
                .firstOrNull { it.exerciseOrderIndex == exerciseOrderIndex }
                ?.exerciseId

            sessionDao.deleteSetsForExerciseGroup(sessionId, exerciseOrderIndex)

            val remainingSets = allSets.filter { it.exerciseOrderIndex != exerciseOrderIndex }
            val renumberedIndices = remainingSets
                .map { it.exerciseOrderIndex }
                .distinct()
                .sorted()
                .withIndex()
                .associate { (newIndex, oldIndex) -> oldIndex to newIndex }

            val setsToUpdate = remainingSets.mapNotNull { set ->
                val newOrderIndex = renumberedIndices.getValue(set.exerciseOrderIndex)
                if (newOrderIndex == set.exerciseOrderIndex) null else set.copy(exerciseOrderIndex = newOrderIndex)
            }
            if (setsToUpdate.isNotEmpty()) {
                sessionDao.updateSets(setsToUpdate)
            }

            if (alsoUpdateTemplate) {
                val match = findMatchingTemplateExercise(sessionId, exerciseOrderIndex, oldExerciseId)
                if (match != null) {
                    planDao.deleteWorkoutExerciseById(match.id)
                    val remainingTemplateItems = planDao.getWorkoutExercises(match.workoutTemplateId)
                    val reindexed = remainingTemplateItems.mapIndexedNotNull { index, item ->
                        if (item.orderIndex == index) null else item.copy(orderIndex = index)
                    }
                    if (reindexed.isNotEmpty()) {
                        planDao.updateWorkoutExercises(reindexed)
                    }
                }
            }
        }
    }

    private suspend fun findMatchingTemplateExercise(
        sessionId: Long,
        exerciseOrderIndex: Int,
        oldExerciseId: Long?
    ): WorkoutExerciseEntity? {
        if (oldExerciseId == null) return null
        val templateId = sessionDao.getSessionById(sessionId)?.workoutTemplateId ?: return null
        val templateExercises = planDao.getWorkoutExercises(templateId)
        return templateExercises.firstOrNull {
            it.orderIndex == exerciseOrderIndex && it.exerciseId == oldExerciseId
        } ?: templateExercises.firstOrNull { it.exerciseId == oldExerciseId }
    }

    override suspend fun finishSession(sessionId: Long, finishedAtEpochMs: Long) {
        val current = sessionDao.getSessionById(sessionId) ?: return
        sessionDao.updateSession(current.copy(finishedAtEpochMs = finishedAtEpochMs))
    }

    override suspend fun discardSession(sessionId: Long) {
        sessionDao.deleteSessionById(sessionId)
    }
}
