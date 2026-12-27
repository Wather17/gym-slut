package com.gymslut.app.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gymslut.app.R
import com.gymslut.app.core.academy.AcademyQueueBuilder
import com.gymslut.app.core.academy.fsrs.AcademyCardState
import com.gymslut.app.core.gamification.GamificationEngine
import com.gymslut.app.core.gamification.GamificationInput
import com.gymslut.app.core.health.HealthConnectAvailability
import com.gymslut.app.core.health.HealthConnectGateway
import com.gymslut.app.core.health.HealthSyncManager
import com.gymslut.app.core.health.HealthSyncResult
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.core.time.WeekdayLabels
import com.gymslut.app.data.local.entity.AcademyReviewLogEntity
import com.gymslut.app.data.local.entity.MealCheckInEntity
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.local.entity.WeeklyScheduleEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity
import com.gymslut.app.data.model.WorkoutExerciseDetail
import com.gymslut.app.data.repository.AcademyRepository
import com.gymslut.app.data.repository.BodyWeightRepository
import com.gymslut.app.data.repository.CatalogRepository
import com.gymslut.app.data.repository.HealthMetricRepository
import com.gymslut.app.data.repository.HydrationEntryRepository
import com.gymslut.app.data.repository.MealPlanRepository
import com.gymslut.app.data.repository.PlanRepository
import com.gymslut.app.data.repository.SessionRepository
import com.gymslut.app.data.repository.WaistMeasurementRepository
import com.gymslut.app.feature.bodyweight.BodyWeightFormatters
import com.gymslut.app.feature.gamification.GamificationSummaryFormatter
import com.gymslut.app.feature.gamification.GamificationTodayCardState
import com.gymslut.app.feature.health.HealthTodayCardState
import com.gymslut.app.feature.workout.RestTimerSessionManager
import java.time.ZoneId
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodayViewModel @Inject constructor(
    private val planRepository: PlanRepository,
    private val sessionRepository: SessionRepository,
    private val bodyWeightRepository: BodyWeightRepository,
    private val waistMeasurementRepository: WaistMeasurementRepository,
    private val currentDateProvider: CurrentDateProvider,
    private val restTimerSessionManager: RestTimerSessionManager? = null,
    private val academyRepository: AcademyRepository? = null,
    private val catalogRepository: CatalogRepository? = null,
    private val currentTimeProvider: CurrentTimeProvider? = null,
    private val mealPlanRepository: MealPlanRepository? = null,
    private val preferencesRepository: PreferencesRepository? = null,
    private val healthMetricRepository: HealthMetricRepository? = null,
    private val healthConnectGateway: HealthConnectGateway? = null,
    private val healthSyncManager: HealthSyncManager? = null,
    private val hydrationEntryRepository: HydrationEntryRepository? = null,
    private val usageTelemetry: com.gymslut.app.core.telemetry.UsageTelemetry = com.gymslut.app.core.telemetry.NoOpUsageTelemetry
) : ViewModel() {

    private data class TodayCoreSnapshot(
        val bundle: PlanBundle,
        val exercises: List<WorkoutExerciseDetail>,
        val inProgress: com.gymslut.app.data.local.entity.WorkoutSessionEntity?,
        val today: java.time.LocalDate,
        val selectedDayOfWeek: Int
    )

    private data class PlanBundle(
        val plan: TrainingPlanEntity?,
        val templates: List<WorkoutTemplateEntity>,
        val schedule: List<WeeklyScheduleEntity>
    )

    private val currentDate = MutableStateFlow(currentDateProvider.today())
    private val selectedDayOverride = MutableStateFlow<Int?>(null)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val errorMessageRes = MutableStateFlow<Int?>(null)
    private val academyRefreshTick = MutableStateFlow(0L)
    private val healthConnectedFlow = MutableStateFlow(false)
    private val selectedDayOfWeek = combine(currentDate, selectedDayOverride) { date, override ->
        override ?: date.dayOfWeek.value
    }.distinctUntilChanged()

    private val academyDueCountFlow: Flow<Int> =
        if (academyRepository == null || catalogRepository == null || currentTimeProvider == null) {
            flowOf(0)
        } else {
            combine(
                academyRepository.observeActiveCards(),
                catalogRepository.observeEquipment(),
                catalogRepository.observeExercisesWithEquipment(),
                academyRefreshTick
            ) { cards, equipment, exercises, _ ->
                val equipmentById = equipment.associateBy { it.id }
                val exercisesById = exercises.associateBy { it.exercise.id }
                val nowEpochMs = currentTimeProvider.nowEpochMs()
                cards.count { card ->
                    card.state != AcademyCardState.NEW &&
                        card.dueEpochMs <= nowEpochMs &&
                        AcademyQueueBuilder.hasValidCatalogSource(card, equipmentById, exercisesById)
                }
            }
        }

    private val activePlanBundle: Flow<PlanBundle> =
        planRepository.observeActivePlan().flatMapLatest { activePlan ->
            if (activePlan == null) {
                flowOf(PlanBundle(null, emptyList(), emptyList()))
            } else {
                combine(
                    planRepository.observeTemplatesForPlan(activePlan.id),
                    planRepository.observeScheduleForPlan(activePlan.id)
                ) { templates, schedule ->
                    PlanBundle(activePlan, templates, schedule)
                }
            }
        }

    private val scheduledExercisesFlow: Flow<List<WorkoutExerciseDetail>> =
        combine(activePlanBundle, selectedDayOfWeek) { bundle, selectedDay ->
            bundle.schedule.firstOrNull { it.dayOfWeek == selectedDay }?.workoutTemplateId
        }.flatMapLatest { templateId ->
            if (templateId == null) {
                flowOf(emptyList())
            } else {
                planRepository.observeWorkoutExercises(templateId)
            }
        }

    private val templateExerciseCountsFlow: Flow<Map<Long, Int>> =
        activePlanBundle.flatMapLatest { bundle ->
            if (bundle.templates.isEmpty()) {
                flowOf(emptyMap())
            } else {
                combine(
                    bundle.templates.map { template ->
                        planRepository.observeWorkoutExercises(template.id)
                            .map { template.id to it.size }
                    }
                ) { pairs -> pairs.toMap() }
            }
        }

    private data class GamificationExtras(
        val enabled: Boolean,
        val completedSessions: List<WorkoutSessionEntity>,
        val mealCheckIns: List<MealCheckInEntity>,
        val reviewLogs: List<AcademyReviewLogEntity>
    )

    private val gamificationExtrasFlow: Flow<GamificationExtras> =
        if (preferencesRepository == null) {
            flowOf(GamificationExtras(enabled = false, emptyList(), emptyList(), emptyList()))
        } else {
            combine(
                preferencesRepository.gamificationEnabled,
                sessionRepository.observeCompletedSessions(),
                mealPlanRepository?.observeAllMealCheckIns() ?: flowOf(emptyList()),
                academyRepository?.observeAllReviewLogs() ?: flowOf(emptyList())
            ) { enabled, sessions, checkIns, reviewLogs ->
                GamificationExtras(enabled, sessions, checkIns, reviewLogs)
            }
        }

    private val coreSnapshotFlow: Flow<TodayCoreSnapshot> = combine(
        activePlanBundle,
        scheduledExercisesFlow,
        sessionRepository.observeInProgressSession(),
        currentDate,
        selectedDayOfWeek
    ) { bundle, exercises, inProgress, date, selectedDay ->
        TodayCoreSnapshot(bundle, exercises, inProgress, date, selectedDay)
    }

    private val baseUiStateFlow: Flow<TodayUiState> = combine(
        coreSnapshotFlow,
        templateExerciseCountsFlow,
        bodyWeightRepository.observeWeights(),
        waistMeasurementRepository.observeMeasurements(),
        combine(academyDueCountFlow, errorMessage, errorMessageRes) { dueCount, error, errRes ->
            Triple(dueCount, error, errRes)
        }
    ) { core, exerciseCounts, weights, waists, academyAndError ->
        val (academyDueCount, error, errRes) = academyAndError
        val bundle = core.bundle
        val exercises = core.exercises
        val inProgress = core.inProgress
        val date = core.today
        val todayDay = date.dayOfWeek.value
        val selectedDay = core.selectedDayOfWeek
        val templatesById = bundle.templates.associateBy { it.id }
        val scheduleByDay = bundle.schedule.associateBy { it.dayOfWeek }
        val selectedTemplateId = scheduleByDay[selectedDay]?.workoutTemplateId
        val scheduledTemplate = selectedTemplateId?.let { templatesById[it] }

        val weekDays = (1..7).map { day ->
            val assignedTemplateId = scheduleByDay[day]?.workoutTemplateId
            WeekDaySummary(
                dayOfWeek = day,
                shortLabel = WeekdayLabels.shortName(day),
                isToday = day == todayDay,
                workoutName = assignedTemplateId?.let { templatesById[it]?.name },
                isSelected = day == selectedDay
            )
        }

        val weightSummary = BodyWeightFormatters.formatCompactSummary(weights, date)
        val waistSummary = BodyWeightFormatters.formatCompactWaistSummary(waists, date)

        TodayUiState(
            activePlan = bundle.plan,
            todayDayOfWeek = todayDay,
            selectedDayOfWeek = selectedDay,
            weekDays = weekDays,
            scheduledTemplate = scheduledTemplate,
            scheduledExercises = exercises,
            allTemplates = bundle.templates,
            templateExerciseCounts = exerciseCounts,
            inProgressSession = inProgress,
            bodyWeightSummary = weightSummary,
            waistSummary = waistSummary,
            bodyWeights = weights,
            waistMeasurements = waists,
            effectiveToday = date,
            academyDueCount = academyDueCount,
            isLoading = false,
            errorMessage = error,
            errorMessageRes = errRes
        )
    }

    private val healthMetricsFlow = healthMetricRepository?.observeAll() ?: flowOf(emptyList())
    private val hydrationEntriesFlow = hydrationEntryRepository?.observeAll() ?: flowOf(emptyList())

    private val healthCardStateFlow: Flow<HealthTodayCardState?> = combine(
        healthMetricsFlow,
        hydrationEntriesFlow,
        healthConnectedFlow,
        currentDate
    ) { metrics, hydrationEntries, connected, today ->
        if (!connected && metrics.isEmpty() && hydrationEntries.isEmpty()) return@combine null
        val todayEpochDay = today.toEpochDay()
        val todayMetric = metrics.firstOrNull { it.dateEpochDay == todayEpochDay }
        val latestSleep = todayMetric?.sleepDurationMinutes
            ?: metrics.firstOrNull { it.dateEpochDay <= todayEpochDay && it.sleepDurationMinutes != null }
                ?.sleepDurationMinutes
        HealthTodayCardState(
            sleepMinutes = latestSleep,
            stepsCount = todayMetric?.stepsCount,
            hydrationMl = todayMetric?.hydrationMl
        )
    }

    val uiState: StateFlow<TodayUiState> = combine(
        baseUiStateFlow,
        gamificationExtrasFlow,
        activePlanBundle,
        combine(
            bodyWeightRepository.observeWeights(),
            waistMeasurementRepository.observeMeasurements(),
            healthCardStateFlow
        ) { weights, waists, healthCard -> Triple(weights, waists, healthCard) }
    ) { state, extras, bundle, extrasTriple ->
        val (weights, waists, healthCard) = extrasTriple
        val cardState: GamificationTodayCardState? = if (!state.isLoading && extras.enabled) {
            val snapshot = GamificationEngine.calculate(
                GamificationInput(
                    today = currentDate.value,
                    zoneId = ZoneId.systemDefault(),
                    workoutSessions = extras.completedSessions,
                    mealCheckIns = extras.mealCheckIns,
                    bodyWeights = weights,
                    waistMeasurements = waists,
                    academyReviewLogs = extras.reviewLogs,
                    activeWeeklySchedule = bundle.schedule
                )
            )
            GamificationSummaryFormatter.toTodayCardState(snapshot)
        } else {
            null
        }
        state.copy(
            gamificationEnabled = extras.enabled,
            gamificationCardState = cardState,
            healthCardState = healthCard
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TodayUiState(isLoading = true)
    )

    fun refreshDate() {
        val latest = currentDateProvider.today()
        if (currentDate.value != latest) {
            currentDate.value = latest
        }
        academyRefreshTick.value += 1L
        refreshHealthAndSyncIfConnected()
    }

    private fun refreshHealthAndSyncIfConnected() {
        val gateway = healthConnectGateway ?: return
        viewModelScope.launch {
            val available = gateway.getAvailability() == HealthConnectAvailability.AVAILABLE
            val granted = if (available) gateway.getGrantedPermissions() else null
            val connected = granted?.hasAnyDataPermission == true
            healthConnectedFlow.value = connected
            if (connected) {
                val result = healthSyncManager?.syncIfNeeded(force = false)
                if (result == HealthSyncResult.MissingPermissions || result is HealthSyncResult.Unavailable) {
                    healthConnectedFlow.value = false
                }
            }
        }
    }

    fun addQuickHydration(volumeMl: Int) {
        val repo = hydrationEntryRepository ?: return
        viewModelScope.launch {
            val today = currentDateProvider.today()
            val nowMs = (currentTimeProvider?.nowEpochMs())
                ?: today.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            repo.addManualLog(
                dateEpochDay = today.toEpochDay(),
                volumeMl = volumeMl,
                recordedAtEpochMs = nowMs,
                createdAtEpochMs = nowMs
            )
            usageTelemetry.record(com.gymslut.app.core.telemetry.UsageEventType.HYDRATION_QUICK_ADDED)
        }
    }

    fun selectDayOfWeek(dayOfWeek: Int) {
        if (dayOfWeek !in 1..7) return
        selectedDayOverride.value = dayOfWeek.takeUnless {
            it == currentDate.value.dayOfWeek.value
        }
    }

    fun resetToToday() {
        selectedDayOverride.value = null
    }

    fun clearError() {
        errorMessage.value = null
        errorMessageRes.value = null
    }

    private var isStartingSession = false

    fun startWorkout(workoutTemplateId: Long, onSessionStarted: (Long) -> Unit) {
        if (isStartingSession) return
        isStartingSession = true
        viewModelScope.launch {
            try {
                val sessionId = sessionRepository.startWorkoutSession(workoutTemplateId)
                errorMessage.value = null
                errorMessageRes.value = null
                onSessionStarted(sessionId)
            } catch (e: IllegalArgumentException) {
                val msg = e.message?.takeIf { it.isNotBlank() }
                errorMessage.value = msg ?: "Não foi possível iniciar o treino." // i18n-ignore: JVM test fallback when appContext is null
                errorMessageRes.value = if (msg == null) R.string.today_error_start_workout else null
            } finally {
                isStartingSession = false
            }
        }
    }

    fun discardAndStartWorkout(
        existingSessionId: Long,
        newWorkoutTemplateId: Long,
        onSessionStarted: (Long) -> Unit
    ) {
        if (isStartingSession) return
        isStartingSession = true
        viewModelScope.launch {
            try {
                val sessionId = sessionRepository.replaceInProgressSessionWithNewWorkout(
                    existingSessionId = existingSessionId,
                    newWorkoutTemplateId = newWorkoutTemplateId
                )
                restTimerSessionManager?.onSessionClosed(existingSessionId)
                errorMessage.value = null
                errorMessageRes.value = null
                onSessionStarted(sessionId)
            } catch (e: IllegalArgumentException) {
                val msg = e.message?.takeIf { it.isNotBlank() }
                errorMessage.value = msg ?: "Não foi possível iniciar o treino." // i18n-ignore: JVM test fallback when appContext is null
                errorMessageRes.value = if (msg == null) R.string.today_error_start_workout else null
            } finally {
                isStartingSession = false
            }
        }
    }

    fun discardInProgressSession(sessionId: Long) {
        viewModelScope.launch {
            restTimerSessionManager?.onSessionClosed(sessionId)
            sessionRepository.discardSession(sessionId)
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                preferencesRepository?.clearDismissedProgressionForSession(sessionId)
            }
        }
    }
}
