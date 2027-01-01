package com.gymslut.app.core.notification

import com.gymslut.app.core.locale.AppLocaleHelper
import com.gymslut.app.core.preferences.PreferencesRepository
import java.util.Locale
import com.gymslut.app.core.workout.DefaultRestTimerDurationResolver
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.WorkoutSessionEntity
import com.gymslut.app.data.repository.SessionRepository
import com.gymslut.app.feature.workout.RestTimerSessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.CompletableDeferred
import javax.inject.Inject
import javax.inject.Singleton

/** Estado e ações serializadas do controle de treino na notificação. */
@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
class ActiveWorkoutNotificationController internal constructor(
    private val sessionRepository: SessionRepository,
    private val preferencesRepository: PreferencesRepository,
    private val restTimerSessionManager: RestTimerSessionManager,
    private val completionHandler: WorkoutSetCompletionHandler,
    private val serviceController: RestTimerServiceController,
    private val scope: CoroutineScope,
    private val repostGuard: WorkoutNotificationRepostGuard? = null
) {
    data class ServiceDiagnostics(
        val isServiceRunning: Boolean = false,
        val startAttempts: Int = 0,
        val startFailures: Int = 0,
        val repostCount: Int = 0,
        val lastFailureReason: String? = null
    )

    @Inject
    constructor(
        sessionRepository: SessionRepository,
        preferencesRepository: PreferencesRepository,
        restTimerSessionManager: RestTimerSessionManager,
        completionHandler: WorkoutSetCompletionHandler,
        serviceController: RestTimerServiceController,
        repostGuard: WorkoutNotificationRepostGuard
    ) : this(
        sessionRepository,
        preferencesRepository,
        restTimerSessionManager,
        completionHandler,
        serviceController,
        CoroutineScope(SupervisorJob() + Dispatchers.Default),
        repostGuard
    )

    private data class Inputs(
        val session: WorkoutSessionEntity?,
        val preferences: com.gymslut.app.core.preferences.WorkoutPreferences,
        val timer: com.gymslut.app.feature.workout.RestTimerState,
        val focusedOrderIndex: Int?,
        val lastError: Pair<Long, String>?
    )

    private val mutex = Mutex()
    private val serviceStartMutex = Mutex()
    private val initialStateReady = CompletableDeferred<Unit>()
    private val focusedExerciseOrderIndex = kotlinx.coroutines.flow.MutableStateFlow<Pair<Long, Int>?>(null)
    private val lastInputError = kotlinx.coroutines.flow.MutableStateFlow<Pair<Long, String>?>(null)
    private var serviceObservation: Job? = null
    @Volatile private var serviceStartAccepted = false
    private val mutableServiceDiagnostics = MutableStateFlow(ServiceDiagnostics())
    val serviceDiagnostics: StateFlow<ServiceDiagnostics> = mutableServiceDiagnostics

    private val inputFlow = combine(
        sessionRepository.observeInProgressSession(),
        preferencesRepository.workoutPreferences,
        restTimerSessionManager.state,
        focusedExerciseOrderIndex,
        lastInputError
    ) { session, preferences, timer, focus, error ->
        Inputs(
            session = session,
            preferences = preferences,
            timer = timer,
            focusedOrderIndex = focus?.takeIf { it.first == session?.id }?.second,
            lastError = error
        )
    }

    val renderState: StateFlow<WorkoutNotificationRenderState> = inputFlow
        .flatMapLatest { input ->
            val setsFlow: Flow<List<SessionSetEntity>> = input.session?.let {
                sessionRepository.observeSetsForSession(it.id)
            } ?: flowOf(emptyList())
            setsFlow.map { sets ->
                val state = WorkoutNotificationStateResolver.resolve(
                    session = input.session,
                    sets = sets,
                    timer = input.timer,
                    preferences = input.preferences,
                    focusedExerciseOrderIndex = input.focusedOrderIndex,
                    lastInputError = null
                )
                val error = input.lastError?.takeIf {
                    it.first == (state as? WorkoutNotificationRenderState.PendingSet)?.set?.id
                }?.second
                if (error == null) state else WorkoutNotificationStateResolver.resolve(
                    session = input.session,
                    sets = sets,
                    timer = input.timer,
                    preferences = input.preferences,
                    focusedExerciseOrderIndex = input.focusedOrderIndex,
                    lastInputError = error
                )
            }
        }
        .onEach { initialStateReady.complete(Unit) }
        .stateIn(scope, SharingStarted.Eagerly, WorkoutNotificationRenderState.Inactive)

    val isInitialStateReady: Boolean
        get() = initialStateReady.isCompleted

    /** Inicia uma única observação da sessão e sincroniza o ciclo de vida do serviço. */
    fun start() {
        if (serviceObservation?.isActive == true) return
        serviceObservation = scope.launch {
            initialStateReady.await()
            renderState
                .map { it !is WorkoutNotificationRenderState.Inactive }
                .distinctUntilChanged()
                .collectLatest { shouldRun ->
                    if (shouldRun) tryStartWithRetry() else {
                        serviceController.stop()
                        serviceStartAccepted = false
                        mutableServiceDiagnostics.update { it.copy(isServiceRunning = false) }
                    }
                }
        }
    }

    /** Reavalia a publicação após retorno ao foreground ou concessão tardia da permissão. */
    fun ensureActiveNotification() {
        start()
        scope.launch { ensureActiveNotificationNow() }
    }

    suspend fun ensureActiveNotificationNow(): Boolean {
        repostGuard?.guard?.reset()
        initialStateReady.await()
        if (renderState.value is WorkoutNotificationRenderState.Inactive) return false
        return tryStartWithRetry()
    }

    fun recordNotificationRepost() {
        val guardCount = repostGuard?.guard?.repostCount()
        mutableServiceDiagnostics.update { current ->
            current.copy(repostCount = guardCount ?: (current.repostCount + 1))
        }
    }

    fun markServiceRunning(isRunning: Boolean) {
        serviceStartAccepted = isRunning
        mutableServiceDiagnostics.update { it.copy(isServiceRunning = isRunning) }
    }

    private suspend fun tryStartWithRetry(): Boolean = serviceStartMutex.withLock {
        if (renderState.value is WorkoutNotificationRenderState.Inactive) return@withLock false
        if (serviceStartAccepted || mutableServiceDiagnostics.value.isServiceRunning) return@withLock true
        repeat(3) { attempt ->
            if (renderState.value is WorkoutNotificationRenderState.Inactive) return@withLock false
            mutableServiceDiagnostics.update { it.copy(startAttempts = it.startAttempts + 1) }
            if (serviceController.tryStart()) {
                serviceStartAccepted = true
                val guardCount = repostGuard?.guard?.repostCount() ?: 0
                mutableServiceDiagnostics.update {
                    it.copy(
                        lastFailureReason = null,
                        repostCount = guardCount
                    )
                }
                return@withLock true
            }
            mutableServiceDiagnostics.update {
                it.copy(
                    isServiceRunning = false,
                    startFailures = it.startFailures + 1,
                    lastFailureReason = "startForegroundService foi bloqueado pelo sistema"
                )
            }
            serviceStartAccepted = false
            if (attempt < 2) delay(500L * (attempt + 1))
        }
        false
    }

    suspend fun awaitInitialState() {
        initialStateReady.await()
    }

    suspend fun completeFocusedSet(sessionId: Long, setId: Long): Boolean = mutex.withLock {
        val state = renderState.value as? WorkoutNotificationRenderState.PendingSet
            ?: return@withLock false
        if (state.sessionId != sessionId || state.set.id != setId) return@withLock false
        repostGuard?.guard?.reset()
        lastInputError.value = null
        val completed = completionHandler.complete(sessionId, setId)
        if (completed) advanceFocusAfterCompletion(state)
        completed
    }

    suspend fun submitQuickReply(
        sessionId: Long,
        setId: Long,
        reply: String?,
        locale: Locale = AppLocaleHelper.PT_BR
    ): Boolean = mutex.withLock {
        val state = renderState.value as? WorkoutNotificationRenderState.PendingSet
            ?: return@withLock false
        if (state.sessionId != sessionId || state.set.id != setId) return@withLock false
        repostGuard?.guard?.reset()
        when (val result = WorkoutNotificationQuickReplyParser.parse(state.set.trackingTypeSnapshot, reply, locale)) {
            is WorkoutQuickReplyResult.Invalid -> {
                lastInputError.value = setId to result.message
                false
            }
            is WorkoutQuickReplyResult.Valid -> {
                val completed = completionHandler.complete(sessionId, setId, result.metrics)
                if (completed) {
                    lastInputError.value = null
                    advanceFocusAfterCompletion(state)
                }
                completed
            }
        }
    }

    suspend fun nextExercise(sessionId: Long): Boolean = mutex.withLock {
        val state = renderState.value as? WorkoutNotificationRenderState.PendingSet
            ?: return@withLock false
        if (state.sessionId != sessionId || state.pendingExerciseOrderIndexes.size < 2) return@withLock false
        repostGuard?.guard?.reset()
        val currentIndex = state.set.exerciseOrderIndex
        val currentPosition = state.pendingExerciseOrderIndexes.indexOf(currentIndex).coerceAtLeast(0)
        val nextPosition = (currentPosition + 1) % state.pendingExerciseOrderIndexes.size
        focusedExerciseOrderIndex.value = sessionId to state.pendingExerciseOrderIndexes[nextPosition]
        lastInputError.value = null
        true
    }

    fun addRestSeconds(deltaSeconds: Int) {
        if (renderState.value is WorkoutNotificationRenderState.RestTimer) {
            repostGuard?.guard?.reset()
            restTimerSessionManager.addSeconds(deltaSeconds)
        }
    }

    fun skipRest() {
        if (renderState.value is WorkoutNotificationRenderState.RestTimer) {
            repostGuard?.guard?.reset()
            restTimerSessionManager.skip()
        }
    }

    private suspend fun advanceFocusAfterCompletion(previous: WorkoutNotificationRenderState.PendingSet) {
        val remaining = sessionRepository.observeSetsForSession(previous.sessionId).first()
            .filterNot { it.completed }
        val remainingIndexes = remaining.map { it.exerciseOrderIndex }.distinct().sorted()
        val sameExerciseStillPending = previous.set.exerciseOrderIndex in remainingIndexes
        val nextFocus = if (sameExerciseStillPending) {
            previous.set.exerciseOrderIndex
        } else {
            remainingIndexes.firstOrNull { it > previous.set.exerciseOrderIndex }
                ?: remainingIndexes.firstOrNull()
        }
        focusedExerciseOrderIndex.value = nextFocus?.let { previous.sessionId to it }
    }
}
