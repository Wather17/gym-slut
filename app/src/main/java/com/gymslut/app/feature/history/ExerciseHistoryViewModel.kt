package com.gymslut.app.feature.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.core.workout.ExerciseHistoryMetric
import com.gymslut.app.core.workout.ExercisePrCalculator
import com.gymslut.app.core.workout.ExercisePrRecord
import com.gymslut.app.core.workout.ExerciseProgressPoint
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.model.ExerciseHistoryRow
import com.gymslut.app.data.repository.SessionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class ExerciseSessionHistoryCard(
    val sessionId: Long,
    val workoutName: String,
    val startedAtEpochMs: Long = 0L,
    val formattedDate: String,
    val sets: List<ExerciseHistoryRow>,
    val isPersonalRecord: Boolean = false,
    val sessionSummary: String? = null
)

data class ExerciseHistoryUiState(
    val exerciseName: String = "",
    val equipmentName: String = "",
    val entries: List<ExerciseSessionHistoryCard> = emptyList(),
    val trackingType: ExerciseTrackingType? = null,
    val personalRecords: List<ExercisePrRecord> = emptyList(),
    val chartMetrics: List<ExerciseHistoryMetric> = emptyList(),
    val selectedChartMetric: ExerciseHistoryMetric? = null,
    val chartPoints: List<ExerciseProgressPoint> = emptyList()
)

@HiltViewModel
class ExerciseHistoryViewModel internal constructor(
    savedStateHandle: SavedStateHandle,
    sessionRepository: SessionRepository,
    private val appContext: android.content.Context? = null
) : ViewModel() {

    @Inject
    constructor(
        @dagger.hilt.android.qualifiers.ApplicationContext appContext: android.content.Context,
        savedStateHandle: SavedStateHandle,
        sessionRepository: SessionRepository
    ) : this(
        savedStateHandle = savedStateHandle,
        sessionRepository = sessionRepository,
        appContext = appContext as android.content.Context?
    )

    private fun activeLocale(): java.util.Locale =
        if (appContext != null) {
            com.gymslut.app.core.locale.AppLocaleHelper.activeLocale(appContext)
        } else {
            com.gymslut.app.core.locale.AppLocaleHelper.PT_BR
        }

    private val exerciseId: Long = checkNotNull(savedStateHandle["exerciseId"])
    private val selectedMetric = MutableStateFlow<ExerciseHistoryMetric?>(null)

    val uiState: StateFlow<ExerciseHistoryUiState> = combine(
        sessionRepository.observeExerciseHistory(exerciseId),
        selectedMetric
    ) { rows, requestedMetric ->
        val locale = activeLocale()
        val zone = java.time.ZoneId.systemDefault()
        val analysis = ExercisePrCalculator.calculate(rows)
        val chartMetric = requestedMetric
            ?.takeIf { it in analysis.chartMetrics }
            ?: analysis.chartMetrics.firstOrNull()
            val first = rows.firstOrNull()
            val grouped = rows
                .groupBy { it.sessionId }
                .values
                .map { sessionRows ->
                    val head = sessionRows.first()
                    ExerciseSessionHistoryCard(
                        sessionId = head.sessionId,
                        workoutName = head.workoutNameSnapshot,
                        startedAtEpochMs = head.startedAtEpochMs,
                        formattedDate = HistoryFormatters.formatEpochMs(
                            head.startedAtEpochMs,
                            zoneId = zone,
                            locale = locale
                        ),
                        sets = sessionRows,
                        isPersonalRecord = head.sessionId in analysis.personalRecordSessionIds,
                        sessionSummary = HistoryFormatters.formatExerciseSessionSummary(
                            sessionRows,
                            locale = locale
                        )
                    )
                }
            ExerciseHistoryUiState(
                exerciseName = first?.exerciseNameSnapshot ?: "",
                equipmentName = first?.equipmentNameSnapshot ?: "",
                entries = grouped,
                trackingType = analysis.trackingType,
                personalRecords = analysis.records,
                chartMetrics = analysis.chartMetrics,
                selectedChartMetric = chartMetric,
                chartPoints = chartMetric?.let(analysis::pointsFor).orEmpty()
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ExerciseHistoryUiState()
        )

    fun selectChartMetric(metric: ExerciseHistoryMetric) {
        if (metric in uiState.value.chartMetrics) {
            selectedMetric.value = metric
        }
    }
}
