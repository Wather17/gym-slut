package com.gymslut.app.feature.gamification

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.core.gamification.GamificationEngine
import com.gymslut.app.core.gamification.GamificationInput
import com.gymslut.app.core.gamification.GamificationSnapshot
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.data.local.entity.AcademyReviewLogEntity
import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.MealCheckInEntity
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.repository.AcademyRepository
import com.gymslut.app.data.repository.BodyWeightRepository
import com.gymslut.app.data.repository.MealPlanRepository
import com.gymslut.app.data.repository.PlanRepository
import com.gymslut.app.data.repository.SessionRepository
import com.gymslut.app.data.repository.WaistMeasurementRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class GamificationUiState(
    val isEnabled: Boolean = true,
    val isLoading: Boolean = true,
    val today: LocalDate = LocalDate.ofEpochDay(0),
    val snapshot: GamificationSnapshot? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GamificationViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val sessionRepository: SessionRepository,
    private val mealPlanRepository: MealPlanRepository,
    private val bodyWeightRepository: BodyWeightRepository,
    private val waistMeasurementRepository: WaistMeasurementRepository,
    private val academyRepository: AcademyRepository,
    private val planRepository: PlanRepository,
    private val currentDateProvider: CurrentDateProvider
) : ViewModel() {

    private val currentDate = MutableStateFlow(currentDateProvider.today())
    private val zoneId: ZoneId = ZoneId.systemDefault()

    private val activeWeeklyScheduleFlow: Flow<List<WeeklyScheduleEntity>> =
        planRepository.observeActivePlan().flatMapLatest { activePlan ->
            if (activePlan == null) {
                flowOf(emptyList())
            } else {
                planRepository.observeScheduleForPlan(activePlan.id)
            }
        }

    private data class DomainRecords(
        val sessions: List<WorkoutSessionEntity>,
        val checkIns: List<MealCheckInEntity>,
        val weights: List<BodyWeightEntity>,
        val waists: List<WaistMeasurementEntity>,
        val reviewLogs: List<AcademyReviewLogEntity>
    )

    private val recordsFlow: Flow<DomainRecords> = combine(
        sessionRepository.observeCompletedSessions(),
        mealPlanRepository.observeAllMealCheckIns(),
        bodyWeightRepository.observeWeights(),
        waistMeasurementRepository.observeMeasurements(),
        academyRepository.observeAllReviewLogs()
    ) { sessions, checkIns, weights, waists, reviewLogs ->
        DomainRecords(
            sessions = sessions,
            checkIns = checkIns,
            weights = weights,
            waists = waists,
            reviewLogs = reviewLogs
        )
    }

    val uiState: StateFlow<GamificationUiState> = combine(
        preferencesRepository.gamificationEnabled,
        currentDate,
        recordsFlow,
        activeWeeklyScheduleFlow
    ) { enabled, today, records, schedule ->
        val snapshot = GamificationEngine.calculate(
            GamificationInput(
                today = today,
                zoneId = zoneId,
                workoutSessions = records.sessions,
                mealCheckIns = records.checkIns,
                bodyWeights = records.weights,
                waistMeasurements = records.waists,
                academyReviewLogs = records.reviewLogs,
                activeWeeklySchedule = schedule
            )
        )
        GamificationUiState(
            isEnabled = enabled,
            isLoading = false,
            today = today,
            snapshot = snapshot
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GamificationUiState(
            isEnabled = true,
            isLoading = true,
            today = currentDateProvider.today()
        )
    )

    fun refreshDate() {
        val latest = currentDateProvider.today()
        if (currentDate.value != latest) {
            currentDate.value = latest
        }
    }
}
