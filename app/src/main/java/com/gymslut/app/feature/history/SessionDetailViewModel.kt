package com.gymslut.app.feature.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.core.telemetry.NoOpUsageTelemetry
import com.gymslut.app.core.telemetry.UsageEventType
import com.gymslut.app.core.telemetry.UsageTelemetry
import com.gymslut.app.core.workout.ExercisePrCalculator
import com.gymslut.app.core.workout.WorkoutAnalyticsCalculator
import com.gymslut.app.data.model.ExerciseHistoryRow
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.repository.SessionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SessionExerciseGroup(
    val exerciseOrderIndex: Int,
    val exerciseId: Long?,
    val exerciseName: String,
    val equipmentName: String,
    val sets: List<SessionSetEntity>
)

data class SessionDetailUiState(
    val session: WorkoutSessionEntity? = null,
    val groups: List<SessionExerciseGroup> = emptyList(),
    val totalVolumeKg: Double = 0.0,
    val hasWeightedVolume: Boolean = true,
    val cardioSummary: String? = null,
    val completedSetsCount: Int = 0,
    val comparison: com.gymslut.app.core.workout.SessionComparison? = null,
    val prExerciseIds: Set<Long> = emptySet(),
    val prCount: Int = 0
)

@HiltViewModel
class SessionDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val sessionRepository: SessionRepository,
    private val usageTelemetry: UsageTelemetry = NoOpUsageTelemetry
) : ViewModel() {

    internal constructor(
        savedStateHandle: SavedStateHandle,
        sessionRepository: SessionRepository
    ) : this(savedStateHandle, sessionRepository, NoOpUsageTelemetry)

    private val sessionId: Long = checkNotNull(savedStateHandle["sessionId"])

    val uiState: StateFlow<SessionDetailUiState> = combine(
        sessionRepository.observeSession(sessionId),
        sessionRepository.observeSetsForSession(sessionId),
        sessionRepository.observeCompletedSessionsWithSets()
    ) { session, sets, history ->
        val groups = sets
            .groupBy { it.exerciseOrderIndex }
            .toSortedMap()
            .map { (order, groupSets) ->
                val first = groupSets.first()
                SessionExerciseGroup(
                    exerciseOrderIndex = order,
                    exerciseId = first.exerciseId,
                    exerciseName = first.exerciseNameSnapshot,
                    equipmentName = first.equipmentNameSnapshot,
                    sets = groupSets.sortedBy { it.setNumber }
                )
            }
        val previous = session?.let {
            WorkoutAnalyticsCalculator.previousComparableSession(it, history.map { entry -> entry.session })
        }
        val previousSets = history.firstOrNull { it.session.id == previous?.id }?.sets
        val prAnalysisByExercise = session?.let {
            history.flatMap { entry ->
                entry.sets.asSequence().filter { it.completed && it.exerciseId != null }.map { set ->
                    set.exerciseId!! to ExerciseHistoryRow(
                        sessionId = entry.session.id,
                        workoutNameSnapshot = entry.session.workoutNameSnapshot,
                        startedAtEpochMs = entry.session.startedAtEpochMs,
                        finishedAtEpochMs = entry.session.finishedAtEpochMs ?: entry.session.startedAtEpochMs,
                        exerciseNameSnapshot = set.exerciseNameSnapshot,
                        equipmentNameSnapshot = set.equipmentNameSnapshot,
                        setNumber = set.setNumber,
                        weightKg = set.weightKg,
                        reps = set.reps,
                        completed = true,
                        trackingTypeSnapshot = set.trackingTypeSnapshot,
                        durationSeconds = set.durationSeconds,
                        distanceKm = set.distanceKm
                    )
                }
            }.groupBy({ it.first }, { it.second }).mapValues { (_, rows) ->
                ExercisePrCalculator.calculate(rows)
            }
        }.orEmpty()
        val prExercises = session?.let { current ->
            prAnalysisByExercise.filterValues { it.personalRecordSessionIds.contains(current.id) }.keys
        }.orEmpty()
        val prCount = session?.let { current ->
            prAnalysisByExercise.values.sumOf { it.personalRecordCountBySessionId[current.id] ?: 0 }
        } ?: 0
        SessionDetailUiState(
            session = session,
            groups = groups,
            totalVolumeKg = HistoryFormatters.calculateTotalVolumeKg(sets),
            hasWeightedVolume = HistoryFormatters.hasWeightedSets(sets) || sets.isEmpty(),
            cardioSummary = HistoryFormatters.formatCardioSessionSummary(sets),
            completedSetsCount = sets.count { it.completed },
            comparison = if (previousSets != null) {
                WorkoutAnalyticsCalculator.compareSessions(sets, previousSets)
            } else null,
            prExerciseIds = prExercises,
            prCount = prCount
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SessionDetailUiState()
    )

    fun deleteSession(onDeleted: () -> Unit) {
        viewModelScope.launch {
            sessionRepository.discardSession(sessionId)
            usageTelemetry.record(UsageEventType.SESSION_DELETED)
            onDeleted()
        }
    }
}
