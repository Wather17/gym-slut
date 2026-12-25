package com.gymslut.app.feature.academy

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.R
import com.gymslut.app.core.academy.AcademyDashboardStats
import com.gymslut.app.core.academy.AcademyQueueBuilder
import com.gymslut.app.core.academy.AcademyStatsCalculator
import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.preferences.AcademyPreferences
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.data.local.entity.AcademyCardEntity
import com.gymslut.app.data.local.entity.AcademyReviewLogEntity
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.SessionWithSets
import com.gymslut.app.data.repository.AcademyCatalogSynchronizer
import com.gymslut.app.data.repository.AcademyRepository
import com.gymslut.app.data.repository.CatalogRepository
import com.gymslut.app.data.repository.PlanRepository
import com.gymslut.app.data.repository.SessionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZoneId
import javax.inject.Inject

data class AcademyDashboardUiState(
    val isLoading: Boolean = true,
    val stats: AcademyDashboardStats = AcademyDashboardStats.EMPTY,
    val nextWorkoutHint: String? = null,
    val errorMessage: String? = null,
    @StringRes val errorMessageRes: Int? = null
)

@HiltViewModel
class AcademyDashboardViewModel internal constructor(
    private val academyRepository: AcademyRepository,
    private val catalogRepository: CatalogRepository,
    private val planRepository: PlanRepository,
    private val sessionRepository: SessionRepository,
    private val preferencesRepository: PreferencesRepository,
    private val synchronizer: AcademyCatalogSynchronizer,
    private val currentTimeProvider: CurrentTimeProvider,
    private val currentDateProvider: CurrentDateProvider,
    private val zoneId: ZoneId
) : ViewModel() {

    @Inject
    constructor(
        academyRepository: AcademyRepository,
        catalogRepository: CatalogRepository,
        planRepository: PlanRepository,
        sessionRepository: SessionRepository,
        preferencesRepository: PreferencesRepository,
        synchronizer: AcademyCatalogSynchronizer,
        currentTimeProvider: CurrentTimeProvider,
        currentDateProvider: CurrentDateProvider
    ) : this(
        academyRepository = academyRepository,
        catalogRepository = catalogRepository,
        planRepository = planRepository,
        sessionRepository = sessionRepository,
        preferencesRepository = preferencesRepository,
        synchronizer = synchronizer,
        currentTimeProvider = currentTimeProvider,
        currentDateProvider = currentDateProvider,
        zoneId = ZoneId.systemDefault()
    )

    private data class CoreInputs(
        val cards: List<AcademyCardEntity>,
        val reviewLogs: List<AcademyReviewLogEntity>,
        val equipment: List<EquipmentEntity>,
        val exercises: List<ExerciseWithEquipment>,
        val preferences: AcademyPreferences
    )

    private val syncCompleted = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val errorMessageRes = MutableStateFlow<Int?>(null)
    private val refreshTick = MutableStateFlow(0L)

    private val coreInputsFlow: Flow<CoreInputs> = combine(
        academyRepository.observeActiveCards(),
        academyRepository.observeAllReviewLogs(),
        catalogRepository.observeEquipment(),
        catalogRepository.observeExercisesWithEquipment(),
        preferencesRepository.academyPreferences
    ) { cards, logs, equipment, exercises, prefs ->
        CoreInputs(cards, logs, equipment, exercises, prefs)
    }

    val uiState: StateFlow<AcademyDashboardUiState> = combine(
        coreInputsFlow,
        observeActivePlanScheduleSnapshot(planRepository),
        sessionRepository.observeCompletedSessionsWithSets(),
        combine(syncCompleted, errorMessage, errorMessageRes, refreshTick) { done, err, errRes, tick ->
            SyncMeta(done, err, errRes, tick)
        }
    ) { core, planSnapshot, completedSessions, syncMeta ->
        val isSynced = syncMeta.done
        val error = syncMeta.error
        val errRes = syncMeta.errorRes
        val nowEpochMs = currentTimeProvider.nowEpochMs()
        val todayDayOfWeek = currentDateProvider.today().dayOfWeek.value

        val equipmentById = core.equipment.associateBy { it.id }
        val exercisesById = core.exercises.associateBy { it.exercise.id }

        val validActiveCards = core.cards.filter { card ->
            AcademyQueueBuilder.hasValidCatalogSource(card, equipmentById, exercisesById)
        }

        val (dayStart, dayEnd) = AcademyQueueBuilder.localCivilDayBounds(nowEpochMs, zoneId)
        val newReviewedToday = core.reviewLogs.count { log ->
            log.previousState == AcademyCardState.NEW &&
                log.reviewedAtEpochMs >= dayStart &&
                log.reviewedAtEpochMs < dayEnd
        }

        val nextWorkout = planSnapshot.resolveNextWorkout(todayDayOfWeek, exercisesById)
        val historySets = completedSessions.flatMap(SessionWithSets::sets)

        val queue = AcademyQueueBuilder.buildDailyQueue(
            cards = validActiveCards,
            nowEpochMs = nowEpochMs,
            dailyNewLimit = core.preferences.dailyNewLimit,
            newReviewedToday = newReviewedToday,
            equipmentById = equipmentById,
            exercisesById = exercisesById,
            nextWorkout = nextWorkout,
            historySessionSets = historySets
        )

        val stats = AcademyStatsCalculator.calculate(
            activeCards = validActiveCards,
            reviewLogs = core.reviewLogs,
            queue = queue,
            desiredRetention = core.preferences.desiredRetention,
            nowEpochMs = nowEpochMs
        )

        AcademyDashboardUiState(
            isLoading = !isSynced && error == null,
            stats = stats,
            nextWorkoutHint = nextWorkout.templateName?.takeIf { queue.newCards.isNotEmpty() },
            errorMessage = error,
            errorMessageRes = errRes
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AcademyDashboardUiState(isLoading = true)
    )

    init {
        syncCatalog()
    }

    fun refresh() {
        refreshTick.value += 1L
        syncCatalog()
    }

    fun retrySync() {
        syncCatalog()
    }

    private data class SyncMeta(
        val done: Boolean,
        val error: String?,
        val errorRes: Int?,
        val tick: Long
    )

    fun clearError() {
        errorMessage.value = null
        errorMessageRes.value = null
    }

    private fun syncCatalog() {
        viewModelScope.launch {
            try {
                synchronizer.syncCatalogCards()
                errorMessage.value = null
                errorMessageRes.value = null
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                val msg = t.message?.takeIf { it.isNotBlank() }
                if (msg != null) {
                    errorMessage.value = msg
                    errorMessageRes.value = null
                } else {
                    errorMessage.value = "Não foi possível sincronizar os cartões da Gym Academy." // i18n-ignore: JVM test fallback when appContext is null
                    errorMessageRes.value = R.string.academy_dashboard_sync_error
                }
            } finally {
                syncCompleted.value = true
                refreshTick.value += 1L
            }
        }
    }
}
