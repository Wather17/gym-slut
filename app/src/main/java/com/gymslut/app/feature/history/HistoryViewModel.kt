package com.gymslut.app.feature.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.core.workout.WorkoutAnalyticsCalculator
import com.gymslut.app.core.workout.WorkoutAnalyticsSummary
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import com.gymslut.app.data.model.ExerciseWithEquipment
import java.time.LocalDate
import com.gymslut.app.data.repository.BodyWeightRepository
import com.gymslut.app.data.repository.CatalogRepository
import com.gymslut.app.data.repository.SessionRepository
import com.gymslut.app.data.repository.WaistMeasurementRepository
import com.gymslut.app.feature.bodyweight.BodyWeightFormatters
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import java.time.ZoneId
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class CompletedSessionCard(
    val sessionId: Long,
    val workoutName: String,
    val startedAtEpochMs: Long,
    val finishedAtEpochMs: Long,
    val formattedDate: String,
    val formattedDuration: String,
    val completedSetsCount: Int,
    val totalVolumeKg: Double,
    val hasWeightedVolume: Boolean = true,
    val cardioSummary: String? = null
)

data class HistoryUiState(
    val sessions: List<CompletedSessionCard> = emptyList(),
    val catalogExercises: List<ExerciseWithEquipment> = emptyList(),
    val bodyWeightSummary: String? = null,
    val waistSummary: String? = null,
    val bodyWeights: List<BodyWeightEntity> = emptyList(),
    val waistMeasurements: List<WaistMeasurementEntity> = emptyList(),
    val effectiveToday: LocalDate? = null,
    val analytics: WorkoutAnalyticsSummary? = null,
    val muscleDistribution7d: Map<com.gymslut.app.data.local.entity.MuscleGroup?, Int> = emptyMap(),
    val muscleDistribution30d: Map<com.gymslut.app.data.local.entity.MuscleGroup?, Int> = emptyMap()
)

@HiltViewModel
class HistoryViewModel internal constructor(
    sessionRepository: SessionRepository,
    catalogRepository: CatalogRepository,
    bodyWeightRepository: BodyWeightRepository,
    waistMeasurementRepository: WaistMeasurementRepository,
    private val currentDateProvider: CurrentDateProvider,
    private val appContext: android.content.Context? = null
) : ViewModel() {

    @Inject
    constructor(
        @dagger.hilt.android.qualifiers.ApplicationContext appContext: android.content.Context,
        sessionRepository: SessionRepository,
        catalogRepository: CatalogRepository,
        bodyWeightRepository: BodyWeightRepository,
        waistMeasurementRepository: WaistMeasurementRepository,
        currentDateProvider: CurrentDateProvider
    ) : this(
        sessionRepository = sessionRepository,
        catalogRepository = catalogRepository,
        bodyWeightRepository = bodyWeightRepository,
        waistMeasurementRepository = waistMeasurementRepository,
        currentDateProvider = currentDateProvider,
        appContext = appContext as android.content.Context?
    )

    private fun activeLocale(): java.util.Locale =
        if (appContext != null) {
            com.gymslut.app.core.locale.AppLocaleHelper.activeLocale(appContext)
        } else {
            com.gymslut.app.core.locale.AppLocaleHelper.PT_BR
        }

    private val referenceDate = MutableStateFlow(currentDateProvider.today())

    val uiState: StateFlow<HistoryUiState> = combine(
        sessionRepository.observeCompletedSessionsWithSets(),
        catalogRepository.observeExercisesWithEquipment(),
        bodyWeightRepository.observeWeights(),
        waistMeasurementRepository.observeMeasurements(),
        referenceDate
    ) { sessionsWithSets, catalog, weights, waists, today ->
        val zone = ZoneId.systemDefault()
        val locale = activeLocale()
        val cards = sessionsWithSets.mapNotNull { item ->
            val finishedAt = item.session.finishedAtEpochMs ?: return@mapNotNull null
            val completedSets = item.sets.count { it.completed }
            val volume = HistoryFormatters.calculateTotalVolumeKg(item.sets)
            val hasWeighted = HistoryFormatters.hasWeightedSets(item.sets)
            val cardio = HistoryFormatters.formatCardioSessionSummary(item.sets)
            CompletedSessionCard(
                sessionId = item.session.id,
                workoutName = item.session.workoutNameSnapshot,
                startedAtEpochMs = item.session.startedAtEpochMs,
                finishedAtEpochMs = finishedAt,
                formattedDate = HistoryFormatters.formatEpochMs(
                    item.session.startedAtEpochMs,
                    zoneId = zone,
                    locale = locale
                ),
                formattedDuration = HistoryFormatters.formatDuration(
                    item.session.startedAtEpochMs,
                    finishedAt
                ),
                completedSetsCount = completedSets,
                totalVolumeKg = volume,
                hasWeightedVolume = hasWeighted,
                cardioSummary = cardio
            )
        }
        val weightSummary = BodyWeightFormatters.formatCompactSummary(
            weights,
            today,
            zoneId = zone,
            locale = locale
        )
        val waistSummary = BodyWeightFormatters.formatCompactWaistSummary(
            waists,
            today,
            zoneId = zone,
            locale = locale
        )
        val muscles = catalog.associate { it.exercise.id to it.exercise.primaryMuscle }
        HistoryUiState(
            sessions = cards,
            catalogExercises = catalog,
            bodyWeightSummary = weightSummary,
            waistSummary = waistSummary,
            bodyWeights = weights,
            waistMeasurements = waists,
            effectiveToday = today,
            analytics = WorkoutAnalyticsCalculator.calculate(sessionsWithSets, muscles, today, zone),
            muscleDistribution7d = WorkoutAnalyticsCalculator.muscleDistribution(
                sessionsWithSets, muscles, today, zone, 7
            ),
            muscleDistribution30d = WorkoutAnalyticsCalculator.muscleDistribution(
                sessionsWithSets, muscles, today, zone, 30
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HistoryUiState()
    )

    fun refreshDate() {
        val latest = currentDateProvider.today()
        if (referenceDate.value != latest) {
            referenceDate.value = latest
        }
    }
}
