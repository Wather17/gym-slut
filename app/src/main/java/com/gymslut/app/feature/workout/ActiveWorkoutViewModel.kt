package com.gymslut.app.feature.workout

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.core.telemetry.NoOpUsageTelemetry
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.core.telemetry.UsageTelemetry
import com.gymslut.app.core.cloud.CloudBackupScheduler
import com.gymslut.app.core.cloud.NoOpCloudBackupScheduler
import com.gymslut.app.core.media.CatalogMediaStorage
import com.gymslut.app.core.media.NoOpCatalogMediaStorage
import com.gymslut.app.core.notification.WorkoutSetCompletionHandler
import com.gymslut.app.core.notification.ActiveWorkoutNotificationController
import com.gymslut.app.core.workout.ExerciseMetricsFormatter
import com.gymslut.app.core.workout.ProgressionSuggestionEngine
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.workout.DefaultRestTimerDurationResolver
import com.gymslut.app.core.workout.RestTimerDurationResolver
import com.gymslut.app.core.workout.WorkoutSetProgressionEvaluator
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.model.ExerciseHistoryRow
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.WorkoutExerciseDetail
import com.gymslut.app.data.model.filterCatalog
import com.gymslut.app.data.repository.CatalogRepository
import com.gymslut.app.data.repository.PlanRepository
import com.gymslut.app.data.repository.SessionRepository
import com.gymslut.app.feature.catalog.snapshotReferenceUiData
import com.gymslut.app.feature.catalog.toReferenceUiData
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ActiveWorkoutViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val sessionRepository: SessionRepository,
    private val planRepository: PlanRepository,
    catalogRepository: CatalogRepository,
    private val preferencesRepository: PreferencesRepository,
    private val restTimerSessionManager: RestTimerSessionManager,
    private val restTimerDurationResolver: RestTimerDurationResolver = DefaultRestTimerDurationResolver(),
    private val mediaStorage: CatalogMediaStorage = NoOpCatalogMediaStorage,
    private val cloudBackupScheduler: CloudBackupScheduler = NoOpCloudBackupScheduler,
    private val workoutSetCompletionHandler: WorkoutSetCompletionHandler? = null,
    private val workoutNotificationController: ActiveWorkoutNotificationController? = null,
    private val currentTimeProvider: com.gymslut.app.core.time.CurrentTimeProvider =
        com.gymslut.app.core.time.SystemCurrentTimeProvider(),
    private val usageTelemetry: UsageTelemetry = NoOpUsageTelemetry
) : ViewModel() {

    fun ensureActiveWorkoutNotification() {
        workoutNotificationController?.ensureActiveNotification()
    }

    fun resolveMediaFile(relativePath: String?): File? = mediaStorage.resolveFile(relativePath)

    private val sessionId: Long = checkNotNull(savedStateHandle["sessionId"])
    private var isClosingSession = false
    private var isMutatingStructure = false

    private val pickerSearchQuery = MutableStateFlow("")
    private val pickerMuscleFilter = MutableStateFlow<MuscleGroup?>(null)
    private val localDismissedProgressionExerciseIds = MutableStateFlow<Set<Long>>(emptySet())
    private val dismissedProgressionExerciseIds: Flow<Set<Long>> = combine(
        preferencesRepository.observeDismissedProgressionExerciseIds(sessionId),
        localDismissedProgressionExerciseIds
    ) { persisted, local -> persisted + local }
    private val progressionCooldownSessions = preferencesRepository.observeProgressionCooldownSessions()

    private fun filterTimerState(state: RestTimerState): RestTimerState =
        if (state.ownerSessionId != null && state.ownerSessionId != sessionId) {
            RestTimerState()
        } else {
            state
        }

    val timerState: StateFlow<RestTimerState> = restTimerSessionManager.state
        .map(::filterTimerState)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = filterTimerState(restTimerSessionManager.state.value)
        )

    private val sessionFlow = sessionRepository.observeSession(sessionId)
    private val setsFlow = sessionRepository.observeSetsForSession(sessionId)

    private val exerciseHistoryFlow = setsFlow
        .map { sets -> sets.mapNotNull { it.exerciseId }.distinct().sorted() }
        .distinctUntilChanged()
        .flatMapLatest { exerciseIds ->
            if (exerciseIds.isEmpty()) {
                flowOf(emptyMap())
            } else {
                combine(exerciseIds.map(sessionRepository::observeExerciseHistory)) { historyLists ->
                    exerciseIds.mapIndexed { index, exerciseId ->
                        @Suppress("UNCHECKED_CAST")
                        exerciseId to (historyLists[index] as List<ExerciseHistoryRow>)
                    }.toMap()
                }
            }
        }

    private val templateExercisesFlow: Flow<List<WorkoutExerciseDetail>> =
        sessionFlow.flatMapLatest { session ->
            val templateId = session?.workoutTemplateId
            if (templateId == null) {
                flowOf(emptyList())
            } else {
                planRepository.observeWorkoutExercises(templateId)
            }
        }

    private data class CatalogBundle(
        val filtered: List<ExerciseWithEquipment>,
        val byId: Map<Long, ExerciseWithEquipment>,
        val query: String,
        val muscle: MuscleGroup?
    )

    private val filteredCatalogFlow = combine(
        catalogRepository.observeExercisesWithEquipment(),
        pickerSearchQuery,
        pickerMuscleFilter
    ) { catalog, query, muscle ->
        CatalogBundle(
            filtered = catalog.filterCatalog(query, muscle),
            byId = catalog.associateBy { it.exercise.id },
            query = query,
            muscle = muscle
        )
    }

    private val baseUiState = combine(
        sessionFlow,
        setsFlow,
        templateExercisesFlow,
        preferencesRepository.workoutPreferences,
        filteredCatalogFlow
    ) { session, sets, templateDetails, workoutPrefs, catalogBundle ->
        val restByExerciseId = templateDetails.associate { it.exerciseId to it.restSeconds }
        val templateExerciseIds = templateDetails.map { it.exerciseId }.toSet()

        val groups = sets
            .groupBy { it.exerciseOrderIndex }
            .toSortedMap()
            .map { (orderIndex, exerciseSets) ->
                val first = exerciseSets.first()
                val restSeconds = first.restSeconds
                    ?: templateDetails.getOrNull(orderIndex)
                        ?.takeIf { it.exerciseId == first.exerciseId }
                        ?.restSeconds
                    ?: first.exerciseId?.let { restByExerciseId[it] }
                    ?: DEFAULT_REST_SECONDS
                val existsInTemplate = session?.workoutTemplateId != null &&
                    first.exerciseId != null &&
                    first.exerciseId in templateExerciseIds
                val prescription = templateDetails.firstOrNull {
                    it.orderIndex == orderIndex && it.exerciseId == first.exerciseId
                }
                val catalogEntry = first.exerciseId?.let(catalogBundle.byId::get)
                val referenceData = catalogEntry?.toReferenceUiData()
                    ?: snapshotReferenceUiData(
                        exerciseName = first.exerciseNameSnapshot,
                        equipmentName = first.equipmentNameSnapshot
                    )
                val orderedSets = exerciseSets.sortedBy { it.setNumber }
                ActiveExerciseGroup(
                    exerciseOrderIndex = orderIndex,
                    exerciseId = first.exerciseId,
                    exerciseName = first.exerciseNameSnapshot,
                    equipmentName = first.equipmentNameSnapshot,
                    restSeconds = restSeconds,
                    trackingType = first.trackingTypeSnapshot,
                    existsInTemplate = existsInTemplate,
                    sets = orderedSets,
                    referenceData = referenceData,
                    targetSets = prescription?.targetSets ?: orderedSets.size,
                    targetReps = prescription?.targetReps ?: orderedSets.firstOrNull()?.reps ?: 10,
                    targetRepsMin = prescription?.targetRepsMin,
                    targetDurationSeconds = prescription?.targetDurationSeconds,
                    customLoadIncrementKg = prescription?.equipmentLoadIncrementKg ?: catalogEntry?.equipmentLoadIncrementKg
                )
            }

        ActiveWorkoutUiState(
            session = session,
            exerciseGroups = groups,
            catalogExercises = catalogBundle.filtered,
            pickerSearchQuery = catalogBundle.query,
            pickerMuscleFilter = catalogBundle.muscle,
            workoutPreferences = workoutPrefs
        )
    }

    val uiState: StateFlow<ActiveWorkoutUiState> = combine(
        baseUiState,
        exerciseHistoryFlow,
        dismissedProgressionExerciseIds,
        progressionCooldownSessions
    ) { state, historyByExerciseId, dismissedExerciseIds, cooldownSessions ->
        val session = state.session
        state.copy(
            exerciseGroups = state.exerciseGroups.map { group ->
                val history = group.exerciseId?.let(historyByExerciseId::get).orEmpty()
                val latestSessionId = history
                    .firstOrNull {
                        it.sessionId != (session?.id ?: sessionId) &&
                            it.trackingTypeSnapshot == group.trackingType &&
                            it.setType == com.gymslut.app.data.local.entity.SessionSetType.WORKING
                    }
                    ?.sessionId
                val recentSessions = ProgressionSuggestionEngine.groupRecentSessions(
                    rows = history,
                    trackingType = group.trackingType,
                    excludeSessionId = session?.id ?: sessionId,
                    limit = ProgressionSuggestionEngine.CONSOLIDATION_LOOKBACK_LIMIT
                )
                val previousSessionRows = history.filter {
                    it.sessionId == latestSessionId &&
                        it.trackingTypeSnapshot == group.trackingType &&
                        it.setType == com.gymslut.app.data.local.entity.SessionSetType.WORKING
                }
                val firstPreviousOrder = previousSessionRows.minOfOrNull { it.exerciseOrderIndex }
                val previousHistory = if (firstPreviousOrder == null) {
                    emptyList()
                } else {
                    previousSessionRows.filter { it.exerciseOrderIndex == firstPreviousOrder }
                }
                group.copy(
                    progressionBySetId = WorkoutSetProgressionEvaluator.evaluate(
                        currentSessionId = session?.id ?: sessionId,
                        trackingType = group.trackingType,
                        currentSets = group.sets,
                        history = history
                    ),
                    progressionSuggestion = if (group.exerciseId?.let(dismissedExerciseIds::contains) == true) {
                        null
                    } else {
                        ProgressionSuggestionEngine.evaluateSessions(
                            trackingType = group.trackingType,
                            targetSets = group.targetSets,
                            targetReps = group.targetReps,
                            targetRepsMin = group.targetRepsMin,
                            targetDurationSeconds = group.targetDurationSeconds,
                            recentSessions = recentSessions,
                            customLoadIncrementKg = group.customLoadIncrementKg,
                            nowEpochMs = currentTimeProvider.nowEpochMs(),
                            currentExerciseOrderIndex = group.exerciseOrderIndex,
                            prescribedRestSeconds = group.restSeconds,
                            isInCooldown = group.exerciseId?.let(cooldownSessions::get)
                                ?.let { it == recentSessions.firstOrNull()?.sets?.firstOrNull()?.sessionId }
                                ?: false
                        )
                    },
                    previousSessionSets = previousHistory
                )
            }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ActiveWorkoutUiState()
    )

    fun updateSetWeight(set: SessionSetEntity, rawWeight: String) {
        val parsed = parseWeight(rawWeight) ?: return
        viewModelScope.launch {
            sessionRepository.updateSetWeight(set.id, parsed)
        }
    }

    private val recordedSessionEventsLock = Any()
    private val recordedSessionEvents = mutableSetOf<UsageEventType>()

    private fun recordOncePerSession(eventType: UsageEventType) {
        val shouldRecord = synchronized(recordedSessionEventsLock) {
            recordedSessionEvents.add(eventType)
        }
        if (shouldRecord) {
            viewModelScope.launch { usageTelemetry.record(eventType) }
        }
    }

    fun keepPreviousProgression(exerciseOrderIndex: Int) {
        val group = uiState.value.exerciseGroups.firstOrNull {
            it.exerciseOrderIndex == exerciseOrderIndex
        } ?: return
        val dismissedExerciseId = group.exerciseId
        if (dismissedExerciseId != null) {
            localDismissedProgressionExerciseIds.value =
                localDismissedProgressionExerciseIds.value + dismissedExerciseId
        }
        val previousBySetNumber = group.previousSessionSets.associateBy { it.setNumber }
        val fallbackLastSet = group.previousSessionSets.maxByOrNull { it.setNumber }
        val restoredSets = group.sets
            .filterNot {
                it.completed ||
                    it.setType == com.gymslut.app.data.local.entity.SessionSetType.WARMUP
            }
            .mapNotNull { current ->
                val previous = previousBySetNumber[current.setNumber] ?: fallbackLastSet ?: return@mapNotNull null
                current.copy(
                    weightKg = previous.weightKg,
                    reps = previous.reps,
                    durationSeconds = previous.durationSeconds,
                    distanceKm = previous.distanceKm
                )
            }
        viewModelScope.launch {
            if (dismissedExerciseId != null) {
                preferencesRepository.dismissProgressionExercise(sessionId, dismissedExerciseId)
            }
            sessionRepository.updateSets(restoredSets)
            usageTelemetry.record(UsageEventType.WORKOUT_PROGRESSION_KEPT_PREVIOUS)
        }
    }

    fun updateSetReps(set: SessionSetEntity, rawReps: String) {
        val parsed = rawReps.trim().toIntOrNull()?.takeIf { it >= 0 } ?: return
        viewModelScope.launch {
            sessionRepository.updateSetReps(set.id, parsed)
        }
    }

    fun updateSetDurationSeconds(set: SessionSetEntity, rawSeconds: String) {
        val parsed = rawSeconds.trim().toIntOrNull()?.takeIf { it >= 0 } ?: return
        viewModelScope.launch {
            sessionRepository.updateSetDurationSeconds(set.id, parsed)
        }
    }

    fun updateSetCardioMinutes(set: SessionSetEntity, rawMinutes: String) {
        val parsedMinutes = ExerciseMetricsFormatter.parseDecimalInput(rawMinutes)
            ?.takeIf { it >= 0.0 }
            ?: return
        val seconds = kotlin.math.round(parsedMinutes * 60.0).toInt().coerceAtLeast(0)
        viewModelScope.launch {
            sessionRepository.updateSetDurationSeconds(set.id, seconds)
        }
    }

    fun updateSetDistanceKm(set: SessionSetEntity, rawDistance: String) {
        val trimmed = rawDistance.trim()
        val parsed: Double? = if (trimmed.isEmpty()) {
            null
        } else {
            ExerciseMetricsFormatter.parseDecimalInput(trimmed)?.takeIf { it >= 0.0 } ?: return
        }
        viewModelScope.launch {
            sessionRepository.updateSetDistanceKm(set.id, parsed)
        }
    }

    fun updateSetRir(set: SessionSetEntity, rir: Int?) {
        val sanitized = rir?.coerceIn(0, 4)
        viewModelScope.launch {
            sessionRepository.updateSetRir(set.id, sanitized)
            if (sanitized != null) {
                recordOncePerSession(UsageEventType.WORKOUT_RIR_USED)
            }
        }
    }

    fun toggleSetType(set: SessionSetEntity) {
        val nextType = if (set.setType == com.gymslut.app.data.local.entity.SessionSetType.WARMUP) {
            com.gymslut.app.data.local.entity.SessionSetType.WORKING
        } else {
            com.gymslut.app.data.local.entity.SessionSetType.WARMUP
        }
        viewModelScope.launch {
            sessionRepository.updateSetType(set.id, nextType)
            recordOncePerSession(UsageEventType.WORKOUT_WARMUP_TOGGLED)
        }
    }

    fun toggleExerciseDiscomfort(group: ActiveExerciseGroup) {
        val next = !group.hasDiscomfort
        viewModelScope.launch {
            sessionRepository.updateExerciseGroupDiscomfort(
                sessionId = sessionId,
                exerciseOrderIndex = group.exerciseOrderIndex,
                hasDiscomfort = next
            )
            recordOncePerSession(UsageEventType.WORKOUT_DISCOMFORT_TOGGLED)
        }
    }

    fun updateSessionReadiness(readiness: com.gymslut.app.data.local.entity.SessionReadiness?) {
        val current = uiState.value.session?.readiness
        val next = if (current == readiness) null else readiness
        viewModelScope.launch {
            sessionRepository.updateSessionReadiness(sessionId, next)
            if (next != null) {
                recordOncePerSession(UsageEventType.WORKOUT_READINESS_SET)
            }
        }
    }

    fun toggleSetCompleted(set: SessionSetEntity, restSeconds: Int) {
        val newCompleted = !set.completed
        val completedAt = if (newCompleted) currentTimeProvider.nowEpochMs() else null
        viewModelScope.launch {
            if (newCompleted && workoutSetCompletionHandler != null) {
                workoutSetCompletionHandler.complete(
                    sessionId = set.sessionId,
                    setId = set.id,
                    restSecondsOverride = restSeconds
                )
            } else {
                sessionRepository.updateSetCompleted(set.id, newCompleted, completedAt)
                if (newCompleted) {
                    val autoStart = preferencesRepository.workoutPreferences.first().autoStartRestTimer
                    val effectiveRestSeconds = restTimerDurationResolver.resolve(restSeconds)
                    if (effectiveRestSeconds > 0 && autoStart) {
                        restTimerSessionManager.start(
                            exerciseName = set.exerciseNameSnapshot,
                            durationSeconds = effectiveRestSeconds,
                            ownerSessionId = set.sessionId,
                            ownerExerciseOrderIndex = set.exerciseOrderIndex
                        )
                    }
                }
            }
        }
    }

    fun addTimerSeconds(deltaSeconds: Int) {
        restTimerSessionManager.addSeconds(deltaSeconds)
        recordOncePerSession(UsageEventType.WORKOUT_REST_TIMER_ADJUSTED)
    }

    fun toggleTimerPause() {
        restTimerSessionManager.togglePause()
        recordOncePerSession(UsageEventType.WORKOUT_REST_TIMER_ADJUSTED)
    }

    fun skipTimer() {
        restTimerSessionManager.skip()
        recordOncePerSession(UsageEventType.WORKOUT_REST_TIMER_ADJUSTED)
    }

    fun addExtraSet(exerciseOrderIndex: Int) {
        if (isMutatingStructure || isClosingSession) return
        isMutatingStructure = true
        viewModelScope.launch {
            try {
                sessionRepository.addExtraSet(sessionId, exerciseOrderIndex)
                usageTelemetry.record(UsageEventType.WORKOUT_EXTRA_SET_ADDED)
            } catch (_: IllegalArgumentException) {
            } catch (_: IllegalStateException) {
            } finally {
                isMutatingStructure = false
            }
        }
    }

    fun removeSet(setId: Long) {
        if (isMutatingStructure || isClosingSession) return
        isMutatingStructure = true
        viewModelScope.launch {
            try {
                sessionRepository.removeSet(setId)
            } catch (_: IllegalArgumentException) {
            } catch (_: IllegalStateException) {
            } finally {
                isMutatingStructure = false
            }
        }
    }

    fun updatePickerSearch(query: String) {
        pickerSearchQuery.value = query
    }

    fun selectPickerMuscle(muscle: MuscleGroup?) {
        pickerMuscleFilter.value = muscle
    }

    fun resetPickerFilters() {
        pickerSearchQuery.value = ""
        pickerMuscleFilter.value = null
    }

    fun replaceExercise(
        group: ActiveExerciseGroup,
        newExerciseId: Long,
        alsoUpdateTemplate: Boolean
    ) {
        if (isMutatingStructure || isClosingSession) return
        isMutatingStructure = true
        viewModelScope.launch {
            try {
                sessionRepository.replaceSessionExercise(
                    sessionId = sessionId,
                    exerciseOrderIndex = group.exerciseOrderIndex,
                    newExerciseId = newExerciseId,
                    fallbackRestSeconds = group.restSeconds,
                    alsoUpdateTemplate = alsoUpdateTemplate
                )
                restTimerSessionManager.onSessionExerciseReplaced(sessionId, group.exerciseOrderIndex)
                usageTelemetry.record(UsageEventType.WORKOUT_EXERCISE_REPLACED)
            } catch (_: IllegalArgumentException) {
            } catch (_: IllegalStateException) {
            } finally {
                isMutatingStructure = false
            }
        }
    }

    fun removeExercise(
        group: ActiveExerciseGroup,
        alsoUpdateTemplate: Boolean
    ) {
        if (isMutatingStructure || isClosingSession) return
        if (uiState.value.exerciseGroups.size <= 1) return
        isMutatingStructure = true
        viewModelScope.launch {
            try {
                sessionRepository.removeSessionExercise(
                    sessionId = sessionId,
                    exerciseOrderIndex = group.exerciseOrderIndex,
                    alsoUpdateTemplate = alsoUpdateTemplate
                )
                restTimerSessionManager.onSessionExerciseRemoved(sessionId, group.exerciseOrderIndex)
                usageTelemetry.record(UsageEventType.WORKOUT_EXERCISE_REMOVED)
            } catch (_: IllegalArgumentException) {
            } catch (_: IllegalStateException) {
            } finally {
                isMutatingStructure = false
            }
        }
    }

    fun addExercise(
        exerciseId: Long,
        targetSets: Int,
        restSeconds: Int,
        alsoUpdateTemplate: Boolean
    ) {
        if (isMutatingStructure || isClosingSession) return
        isMutatingStructure = true
        viewModelScope.launch {
            try {
                sessionRepository.addSessionExercise(
                    sessionId = sessionId,
                    exerciseId = exerciseId,
                    targetSets = targetSets,
                    restSeconds = restSeconds,
                    alsoUpdateTemplate = alsoUpdateTemplate
                )
                usageTelemetry.record(UsageEventType.WORKOUT_EXERCISE_ADDED)
            } catch (_: IllegalArgumentException) {
            } catch (_: IllegalStateException) {
            } finally {
                isMutatingStructure = false
            }
        }
    }

    fun finishWorkout(onFinished: () -> Unit) {
        if (isClosingSession) return
        isClosingSession = true
        restTimerSessionManager.cancel()
        viewModelScope.launch {
            try {
                sessionRepository.finishSession(sessionId, finishedAtEpochMs = currentTimeProvider.nowEpochMs())
                val completedExerciseIds = sessionRepository.observeSetsForSession(sessionId)
                    .first()
                    .asSequence()
                    .filter {
                        it.completed &&
                            it.setType == com.gymslut.app.data.local.entity.SessionSetType.WORKING
                    }
                    .mapNotNull { it.exerciseId }
                    .toSet()
                val dismissedExerciseIds = localDismissedProgressionExerciseIds.value +
                    preferencesRepository.observeDismissedProgressionExerciseIds(sessionId).first()
                withContext(NonCancellable) {
                    completedExerciseIds.forEach { exerciseId ->
                        if (exerciseId in dismissedExerciseIds) {
                            preferencesRepository.setProgressionCooldownSession(exerciseId, sessionId)
                        } else {
                            preferencesRepository.clearProgressionCooldownSession(exerciseId)
                        }
                    }
                    localDismissedProgressionExerciseIds.value = emptySet()
                    preferencesRepository.clearDismissedProgressionForSession(sessionId)
                }
                usageTelemetry.record(UsageEventType.WORKOUT_FINISHED)
                try {
                    cloudBackupScheduler.schedulePostWorkoutBackup()
                } catch (ce: kotlinx.coroutines.CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    // Best-effort post-workout backup scheduling.
                }
                onFinished()
            } finally {
                isClosingSession = false
            }
        }
    }

    fun discardWorkout(onDiscarded: () -> Unit) {
        if (isClosingSession) return
        isClosingSession = true
        restTimerSessionManager.cancel()
        viewModelScope.launch {
            try {
                sessionRepository.discardSession(sessionId)
                withContext(NonCancellable) {
                    localDismissedProgressionExerciseIds.value = emptySet()
                    preferencesRepository.clearDismissedProgressionForSession(sessionId)
                }
                usageTelemetry.record(UsageEventType.WORKOUT_DISCARDED)
                onDiscarded()
            } finally {
                isClosingSession = false
            }
        }
    }

    companion object {
        const val DEFAULT_REST_SECONDS = 60
        const val MAX_WEIGHT_KG = 10_000.0

        fun parseWeight(raw: String): Double? {
            val parsed = ExerciseMetricsFormatter.parseDecimalInput(raw) ?: return null
            return parsed.takeIf { it >= 0.0 && it <= MAX_WEIGHT_KG }
        }
    }
}
