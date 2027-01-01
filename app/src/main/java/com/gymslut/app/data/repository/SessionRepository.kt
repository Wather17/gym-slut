package com.gymslut.app.data.repository

import com.gymslut.app.core.workout.ProgressionSuggestionEngine
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.data.local.DatabaseTransactionRunner
import com.gymslut.app.data.local.dao.PlanDao
import com.gymslut.app.data.local.dao.SessionDao
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.SessionReadiness
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.SessionSetType
import com.gymslut.app.data.local.entity.WorkoutExerciseEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.model.ExerciseHistoryRow
import com.gymslut.app.data.model.SessionWithSets
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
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
    suspend fun updateSets(sets: List<SessionSetEntity>) {
        sets.forEach { updateSet(it) }
    }
    suspend fun updateSetWeight(setId: Long, weightKg: Double)
    suspend fun updateSetReps(setId: Long, reps: Int)
    suspend fun updateSetDurationSeconds(setId: Long, durationSeconds: Int?)
    suspend fun updateSetDistanceKm(setId: Long, distanceKm: Double?)
    suspend fun updateSetCompleted(setId: Long, completed: Boolean, completedAtEpochMs: Long?)
    suspend fun updateSetRir(setId: Long, rir: Int?) = Unit
    suspend fun updateSetType(setId: Long, setType: SessionSetType) = Unit
    suspend fun updateExerciseGroupDiscomfort(
        sessionId: Long,
        exerciseOrderIndex: Int,
        hasDiscomfort: Boolean
    ) = Unit
    suspend fun updateSessionReadiness(sessionId: Long, readiness: SessionReadiness?) = Unit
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

    suspend fun addSessionExercise(
        sessionId: Long,
        exerciseId: Long,
        targetSets: Int,
        restSeconds: Int,
        alsoUpdateTemplate: Boolean
    )

    suspend fun finishSession(sessionId: Long, finishedAtEpochMs: Long = System.currentTimeMillis())
    suspend fun discardSession(sessionId: Long)

    suspend fun replaceInProgressSessionWithNewWorkout(
        existingSessionId: Long,
        newWorkoutTemplateId: Long,
        startedAtEpochMs: Long = System.currentTimeMillis()
    ): Long {
        discardSession(existingSessionId)
        return startWorkoutSession(newWorkoutTemplateId, startedAtEpochMs)
    }
}

@Singleton
class RoomSessionRepository internal constructor(
    private val sessionDao: SessionDao,
    private val planDao: PlanDao,
    private val transactionRunner: DatabaseTransactionRunner,
    private val preferencesRepository: PreferencesRepository? = null,
    @Suppress("UNUSED_PARAMETER") constructorMarker: Unit = Unit
) : SessionRepository {

    @Inject
    constructor(
        sessionDao: SessionDao,
        planDao: PlanDao,
        transactionRunner: DatabaseTransactionRunner,
        preferencesRepository: PreferencesRepository
    ) : this(sessionDao, planDao, transactionRunner, preferencesRepository, Unit)

    constructor(
        sessionDao: SessionDao,
        planDao: PlanDao
    ) : this(
        sessionDao = sessionDao,
        planDao = planDao,
        transactionRunner = object : DatabaseTransactionRunner {
            override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
        },
        preferencesRepository = null,
        constructorMarker = Unit
    )

    constructor(
        sessionDao: SessionDao,
        planDao: PlanDao,
        transactionRunner: DatabaseTransactionRunner
    ) : this(sessionDao, planDao, transactionRunner, null, Unit)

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
        val cooldownByExercise = preferencesRepository
            ?.observeProgressionCooldownSessions()
            ?.first()
            .orEmpty()
        return transactionRunner.runInTransaction {
            startWorkoutSessionInternal(workoutTemplateId, startedAtEpochMs, cooldownByExercise)
        }
    }

    override suspend fun replaceInProgressSessionWithNewWorkout(
        existingSessionId: Long,
        newWorkoutTemplateId: Long,
        startedAtEpochMs: Long
    ): Long {
        val cooldownByExercise = preferencesRepository
            ?.observeProgressionCooldownSessions()
            ?.first()
            .orEmpty()
        return transactionRunner.runInTransaction {
            val template = planDao.getTemplateById(newWorkoutTemplateId)
                ?: throw IllegalArgumentException("Treino não encontrado.")
            val exercises = planDao.getWorkoutExercisesWithDetails(newWorkoutTemplateId)
            require(exercises.isNotEmpty()) { "A ficha selecionada não possui exercícios." }
            sessionDao.deleteSessionById(existingSessionId)
            createSessionForTemplate(template, exercises, startedAtEpochMs, cooldownByExercise)
        }
    }

    private suspend fun startWorkoutSessionInternal(
        workoutTemplateId: Long,
        startedAtEpochMs: Long,
        cooldownByExercise: Map<Long, Long>
    ): Long {
        val template = planDao.getTemplateById(workoutTemplateId)
            ?: throw IllegalArgumentException("Treino não encontrado.")
        val exercises = planDao.getWorkoutExercisesWithDetails(workoutTemplateId)
        require(exercises.isNotEmpty()) { "A ficha selecionada não possui exercícios." }
        return createSessionForTemplate(template, exercises, startedAtEpochMs, cooldownByExercise)
    }

    private suspend fun createSessionForTemplate(
        template: com.gymslut.app.data.local.entity.WorkoutTemplateEntity,
        exercises: List<com.gymslut.app.data.model.WorkoutExerciseDetail>,
        startedAtEpochMs: Long,
        cooldownByExercise: Map<Long, Long>
    ): Long {
        val setsToInsert = mutableListOf<SessionSetEntity>()
        exercises.forEachIndexed { orderIndex, detail ->
            val historyRows = sessionDao.getCompletedExerciseHistory(
                detail.exerciseId,
                detail.trackingType
            )
            val recentSessions = ProgressionSuggestionEngine.groupRecentSessions(
                rows = historyRows,
                trackingType = detail.trackingType,
                limit = ProgressionSuggestionEngine.CONSOLIDATION_LOOKBACK_LIMIT
            )
            val previousSets = recentSessions.firstOrNull()?.sets
                ?: sessionDao.getLatestCompletedSetsForExercise(detail.exerciseId, detail.trackingType)
            val effectiveSessions = recentSessions.ifEmpty {
                if (previousSets.isEmpty()) emptyList()
                else listOf(ProgressionSuggestionEngine.SessionSnapshot(sets = previousSets))
            }
            val cooldownSessionId = cooldownByExercise[detail.exerciseId]
            val latestSessionId = effectiveSessions.firstOrNull()?.sets?.firstOrNull()?.sessionId
            val progression = ProgressionSuggestionEngine.evaluateSessions(
                trackingType = detail.trackingType,
                targetSets = detail.targetSets,
                targetReps = detail.targetReps,
                targetRepsMin = detail.targetRepsMin,
                targetDurationSeconds = detail.targetDurationSeconds,
                recentSessions = effectiveSessions,
                customLoadIncrementKg = detail.equipmentLoadIncrementKg,
                nowEpochMs = startedAtEpochMs,
                currentExerciseOrderIndex = orderIndex,
                prescribedRestSeconds = detail.restSeconds,
                isInCooldown = cooldownSessionId != null && latestSessionId == cooldownSessionId
            )
            val fallbackLastSet = previousSets.lastOrNull()

            for (setNumber in 1..detail.targetSets) {
                val suggested = previousSets.firstOrNull { it.setNumber == setNumber } ?: fallbackLastSet
                val suggestedSet = buildSuggestedSet(
                    sessionId = 0L,
                    exerciseId = detail.exerciseId,
                    exerciseName = detail.exerciseName,
                    equipmentName = detail.equipmentName,
                    exerciseOrderIndex = orderIndex,
                    setNumber = setNumber,
                    trackingType = detail.trackingType,
                    suggested = suggested,
                    fallbackReps = detail.targetReps,
                    fallbackDurationSeconds = detail.targetDurationSeconds,
                    fallbackDistanceKm = detail.targetDistanceKm,
                    restSeconds = detail.restSeconds
                )
                setsToInsert += when (progression?.guidance) {
                    ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_LOAD ->
                        suggestedSet.copy(
                            weightKg = progression.suggestedWeightKg ?: suggestedSet.weightKg,
                            reps = progression.suggestedReps ?: suggestedSet.reps
                        )
                    ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_REPS ->
                        suggestedSet.copy(reps = progression.suggestedReps ?: suggestedSet.reps)
                    ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_DURATION ->
                        suggestedSet.copy(
                            durationSeconds = progression.suggestedDurationSeconds ?: suggestedSet.durationSeconds
                        )
                    else -> suggestedSet
                }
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

    override suspend fun updateSets(sets: List<SessionSetEntity>) {
        transactionRunner.runInTransaction {
            if (sets.isNotEmpty()) sessionDao.updateSets(sets)
        }
    }

    override suspend fun updateSetWeight(setId: Long, weightKg: Double) {
        sessionDao.updateSetWeight(setId, weightKg)
    }

    override suspend fun updateSetReps(setId: Long, reps: Int) {
        sessionDao.updateSetReps(setId, reps)
    }

    override suspend fun updateSetDurationSeconds(setId: Long, durationSeconds: Int?) {
        sessionDao.updateSetDurationSeconds(setId, durationSeconds)
    }

    override suspend fun updateSetDistanceKm(setId: Long, distanceKm: Double?) {
        sessionDao.updateSetDistanceKm(setId, distanceKm)
    }

    override suspend fun updateSetCompleted(
        setId: Long,
        completed: Boolean,
        completedAtEpochMs: Long?
    ) {
        sessionDao.updateSetCompleted(setId, completed, completedAtEpochMs)
    }

    override suspend fun updateSetRir(setId: Long, rir: Int?) {
        val sanitized = rir?.coerceIn(0, 4)
        sessionDao.updateSetRir(setId, sanitized)
    }

    override suspend fun updateSetType(setId: Long, setType: SessionSetType) {
        sessionDao.updateSetType(setId, setType)
    }

    override suspend fun updateExerciseGroupDiscomfort(
        sessionId: Long,
        exerciseOrderIndex: Int,
        hasDiscomfort: Boolean
    ) {
        sessionDao.updateExerciseGroupDiscomfort(sessionId, exerciseOrderIndex, hasDiscomfort)
    }

    override suspend fun updateSessionReadiness(sessionId: Long, readiness: SessionReadiness?) {
        sessionDao.updateSessionReadiness(sessionId, readiness)
    }

    override suspend fun addExtraSet(sessionId: Long, exerciseOrderIndex: Int): Long =
        transactionRunner.runInTransaction {
            val currentSets = sessionDao.getSetsForSession(sessionId)
                .filter { it.exerciseOrderIndex == exerciseOrderIndex }
            val templateSet = currentSets.lastOrNull()
                ?: throw IllegalArgumentException("Exercício não encontrado na sessão.")
            val nextSetNumber = (currentSets.maxOfOrNull { it.setNumber } ?: 0) + 1
            sessionDao.insertSet(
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
                    restSeconds = templateSet.restSeconds,
                    trackingTypeSnapshot = templateSet.trackingTypeSnapshot,
                    durationSeconds = templateSet.durationSeconds,
                    distanceKm = templateSet.distanceKm,
                    setType = SessionSetType.WORKING,
                    hasDiscomfort = templateSet.hasDiscomfort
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
            val oldTrackingType = targetSets.first().trackingTypeSnapshot
            val preservedRestSeconds = if (newExerciseInfo.trackingType == ExerciseTrackingType.CARDIO_TIME_DISTANCE) {
                0
            } else {
                targetSets.first().restSeconds ?: fallbackRestSeconds
            }
            val setCount = targetSets.size.coerceAtLeast(1)

            val previousSets = sessionDao.getLatestCompletedSetsForExercise(
                newExerciseId,
                newExerciseInfo.trackingType
            )
            val fallbackLastSet = previousSets.lastOrNull()

            val replacementSets = (1..setCount).map { setNumber ->
                val suggested = previousSets.firstOrNull { it.setNumber == setNumber } ?: fallbackLastSet
                val oldSet = targetSets.getOrNull(setNumber - 1) ?: targetSets.first()
                val oldReps = if (
                    oldTrackingType == ExerciseTrackingType.DURATION ||
                    oldTrackingType == ExerciseTrackingType.CARDIO_TIME_DISTANCE ||
                    oldSet.reps <= 1
                ) {
                    WorkoutPrescriptionSanitizer.DEFAULT_REPS
                } else {
                    oldSet.reps
                }
                val sameMode = newExerciseInfo.trackingType == oldTrackingType
                buildSuggestedSet(
                    sessionId = sessionId,
                    exerciseId = newExerciseInfo.exerciseId,
                    exerciseName = newExerciseInfo.exerciseName,
                    equipmentName = newExerciseInfo.equipmentName,
                    exerciseOrderIndex = exerciseOrderIndex,
                    setNumber = setNumber,
                    trackingType = newExerciseInfo.trackingType,
                    suggested = suggested,
                    fallbackReps = oldReps,
                    fallbackDurationSeconds = if (sameMode) oldSet.durationSeconds else null,
                    fallbackDistanceKm = if (sameMode) oldSet.distanceKm else null,
                    restSeconds = preservedRestSeconds
                )
            }

            sessionDao.deleteSetsForExerciseGroup(sessionId, exerciseOrderIndex)
            sessionDao.insertSets(replacementSets)

            if (alsoUpdateTemplate) {
                val match = findMatchingTemplateExercise(allSets, sessionId, exerciseOrderIndex, oldExerciseId)
                if (match != null) {
                    val sanitized = WorkoutPrescriptionSanitizer.sanitizeForTrackingType(
                        existing = match.copy(exerciseId = newExerciseId),
                        newTrackingType = newExerciseInfo.trackingType,
                        previousTrackingType = oldTrackingType
                    )
                    planDao.updateWorkoutExercise(sanitized)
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
                val match = findMatchingTemplateExercise(allSets, sessionId, exerciseOrderIndex, oldExerciseId)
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
        allSessionSets: List<SessionSetEntity>,
        sessionId: Long,
        exerciseOrderIndex: Int,
        oldExerciseId: Long?
    ): WorkoutExerciseEntity? {
        if (oldExerciseId == null) return null
        val templateId = sessionDao.getSessionById(sessionId)?.workoutTemplateId ?: return null
        val templateExercises = planDao.getWorkoutExercises(templateId)
        templateExercises.firstOrNull {
            it.orderIndex == exerciseOrderIndex && it.exerciseId == oldExerciseId
        }?.let { return it }

        val occurrenceIndex = allSessionSets
            .groupBy { it.exerciseOrderIndex }
            .entries
            .sortedBy { it.key }
            .filter { it.value.firstOrNull()?.exerciseId == oldExerciseId }
            .indexOfFirst { it.key == exerciseOrderIndex }
        val matchingInTemplate = templateExercises.filter { it.exerciseId == oldExerciseId }
        return if (occurrenceIndex >= 0) {
            matchingInTemplate.getOrNull(occurrenceIndex) ?: matchingInTemplate.firstOrNull()
        } else {
            matchingInTemplate.firstOrNull()
        }
    }

    override suspend fun finishSession(sessionId: Long, finishedAtEpochMs: Long) {
        val current = sessionDao.getSessionById(sessionId) ?: return
        sessionDao.updateSession(current.copy(finishedAtEpochMs = finishedAtEpochMs))
    }

    override suspend fun discardSession(sessionId: Long) {
        sessionDao.deleteSessionById(sessionId)
    }

    override suspend fun addSessionExercise(
        sessionId: Long,
        exerciseId: Long,
        targetSets: Int,
        restSeconds: Int,
        alsoUpdateTemplate: Boolean
    ) {
        require(targetSets in 1..20) {
            "Quantidade de séries deve estar entre 1 e 20."
        }
        require(restSeconds in 0..600) {
            "Descanso deve estar entre 0 e 600 segundos."
        }
        transactionRunner.runInTransaction {
            val session = sessionDao.getSessionById(sessionId)
                ?: throw IllegalArgumentException("Sessão não encontrada.")
            check(session.finishedAtEpochMs == null) {
                "Sessão já finalizada."
            }
            val exerciseInfo = sessionDao.getExerciseSnapshotInfo(exerciseId)
                ?: throw IllegalArgumentException("Exercício não encontrado no catálogo.")

            val existingSets = sessionDao.getSetsForSession(sessionId)
            val nextOrderIndex = (existingSets.maxOfOrNull { it.exerciseOrderIndex } ?: -1) + 1

            val previousSets = sessionDao.getLatestCompletedSetsForExercise(
                exerciseId,
                exerciseInfo.trackingType
            )
            val fallbackLastSet = previousSets.lastOrNull()
            val fallbackDurationSeconds = when (exerciseInfo.trackingType) {
                ExerciseTrackingType.DURATION -> WorkoutPrescriptionSanitizer.DEFAULT_DURATION_SECONDS
                ExerciseTrackingType.CARDIO_TIME_DISTANCE ->
                    WorkoutPrescriptionSanitizer.DEFAULT_CARDIO_DURATION_SECONDS
                else -> null
            }

            val setsToInsert = (1..targetSets).map { setNumber ->
                val suggested = previousSets.firstOrNull { it.setNumber == setNumber } ?: fallbackLastSet
                buildSuggestedSet(
                    sessionId = sessionId,
                    exerciseId = exerciseInfo.exerciseId,
                    exerciseName = exerciseInfo.exerciseName,
                    equipmentName = exerciseInfo.equipmentName,
                    exerciseOrderIndex = nextOrderIndex,
                    setNumber = setNumber,
                    trackingType = exerciseInfo.trackingType,
                    suggested = suggested,
                    fallbackReps = WorkoutPrescriptionSanitizer.DEFAULT_REPS,
                    fallbackDurationSeconds = fallbackDurationSeconds,
                    fallbackDistanceKm = null,
                    restSeconds = restSeconds
                )
            }
            sessionDao.insertSets(setsToInsert)

            if (alsoUpdateTemplate) {
                val templateId = session.workoutTemplateId
                if (templateId != null && planDao.getTemplateById(templateId) != null) {
                    val nextTemplateOrderIndex =
                        (planDao.getWorkoutExercises(templateId).maxOfOrNull { it.orderIndex } ?: -1) + 1
                    val templateReps = when (exerciseInfo.trackingType) {
                        ExerciseTrackingType.DURATION,
                        ExerciseTrackingType.CARDIO_TIME_DISTANCE -> 1
                        ExerciseTrackingType.WEIGHT_REPS,
                        ExerciseTrackingType.BODYWEIGHT_REPS -> WorkoutPrescriptionSanitizer.DEFAULT_REPS
                    }
                    planDao.insertWorkoutExercise(
                        WorkoutExerciseEntity(
                            workoutTemplateId = templateId,
                            exerciseId = exerciseId,
                            orderIndex = nextTemplateOrderIndex,
                            targetSets = targetSets,
                            targetReps = templateReps,
                            restSeconds = restSeconds,
                            targetDurationSeconds = fallbackDurationSeconds,
                            targetDistanceKm = null
                        )
                    )
                }
            }
        }
    }

    private fun buildSuggestedSet(
        sessionId: Long,
        exerciseId: Long,
        exerciseName: String,
        equipmentName: String,
        exerciseOrderIndex: Int,
        setNumber: Int,
        trackingType: ExerciseTrackingType,
        suggested: SessionSetEntity?,
        fallbackReps: Int,
        fallbackDurationSeconds: Int?,
        fallbackDistanceKm: Double?,
        restSeconds: Int
    ): SessionSetEntity {
        val weightKg = if (trackingType == ExerciseTrackingType.WEIGHT_REPS) {
            suggested?.weightKg ?: 0.0
        } else {
            0.0
        }
        val reps = when (trackingType) {
            ExerciseTrackingType.WEIGHT_REPS,
            ExerciseTrackingType.BODYWEIGHT_REPS -> suggested?.reps ?: fallbackReps
            ExerciseTrackingType.DURATION,
            ExerciseTrackingType.CARDIO_TIME_DISTANCE -> 1
        }
        val durationSeconds = when (trackingType) {
            ExerciseTrackingType.DURATION -> suggested?.durationSeconds ?: (fallbackDurationSeconds ?: 45)
            ExerciseTrackingType.CARDIO_TIME_DISTANCE ->
                suggested?.durationSeconds ?: (fallbackDurationSeconds ?: 1200)
            else -> null
        }
        val distanceKm = if (trackingType == ExerciseTrackingType.CARDIO_TIME_DISTANCE) {
            suggested?.distanceKm ?: fallbackDistanceKm
        } else {
            null
        }
        return SessionSetEntity(
            sessionId = sessionId,
            exerciseId = exerciseId,
            exerciseNameSnapshot = exerciseName,
            equipmentNameSnapshot = equipmentName,
            exerciseOrderIndex = exerciseOrderIndex,
            setNumber = setNumber,
            weightKg = weightKg,
            reps = reps,
            completed = false,
            completedAtEpochMs = null,
            restSeconds = restSeconds,
            trackingTypeSnapshot = trackingType,
            durationSeconds = durationSeconds,
            distanceKm = distanceKm
        )
    }
}
