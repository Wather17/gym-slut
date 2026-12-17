package com.gymslut.app.feature.workout

import com.gymslut.app.core.notification.RestAlertNotifier
import com.gymslut.app.core.notification.RestTimerServiceController
import com.gymslut.app.core.preferences.PreferencesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Gerenciador singleton do timer de descanso, compartilhado entre a UI do treino ativo
 * e o Foreground Service para sobreviver à troca de telas e tela bloqueada.
 */
@Singleton
class RestTimerSessionManager internal constructor(
    elapsedTimeProvider: ElapsedTimeProvider,
    private val preferencesRepository: PreferencesRepository,
    private val restAlertNotifier: RestAlertNotifier,
    private val serviceController: RestTimerServiceController,
    scope: CoroutineScope
) {

    @Inject
    constructor(
        elapsedTimeProvider: ElapsedTimeProvider,
        preferencesRepository: PreferencesRepository,
        restAlertNotifier: RestAlertNotifier,
        serviceController: RestTimerServiceController
    ) : this(
        elapsedTimeProvider = elapsedTimeProvider,
        preferencesRepository = preferencesRepository,
        restAlertNotifier = restAlertNotifier,
        serviceController = serviceController,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    )

    private val controller = RestTimerController(scope, elapsedTimeProvider)

    val state: StateFlow<RestTimerState> = controller.state

    init {
        scope.launch {
            controller.finishedEvents.collect { exerciseName ->
                try {
                    val vibrate = preferencesRepository.workoutPreferences.first().restTimerVibrationEnabled
                    restAlertNotifier.notifyRestFinished(exerciseName, vibrate = vibrate)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    // Mantém o coletor vivo em falhas transitórias de alerta/preferência
                } finally {
                    runCatching { serviceController.start() }
                }
            }
        }
    }

    fun start(
        exerciseName: String,
        durationSeconds: Int,
        ownerSessionId: Long? = null,
        ownerExerciseOrderIndex: Int? = null
    ) {
        if (durationSeconds <= 0) return
        controller.start(exerciseName, durationSeconds, ownerSessionId, ownerExerciseOrderIndex)
        serviceController.start()
    }

    fun onSessionExerciseReplaced(sessionId: Long, exerciseOrderIndex: Int) {
        val current = state.value
        if (current.isActive &&
            current.ownerSessionId == sessionId &&
            current.ownerExerciseOrderIndex == exerciseOrderIndex
        ) {
            cancel()
        }
    }

    fun onSessionExerciseRemoved(sessionId: Long, removedOrderIndex: Int) {
        val current = state.value
        if (!current.isActive || current.ownerSessionId != sessionId) return
        if (current.ownerExerciseOrderIndex == removedOrderIndex) {
            cancel()
        } else {
            controller.updateOwnerOrderAfterRemoval(sessionId, removedOrderIndex)
        }
    }

    fun addSeconds(deltaSeconds: Int) {
        val wasActive = state.value.isActive
        controller.addSeconds(deltaSeconds)
        if (wasActive && !state.value.isActive) {
            serviceController.start()
        }
    }

    fun togglePause() {
        if (state.value.isPaused) {
            controller.resume()
        } else {
            controller.pause()
        }
    }

    fun skip() {
        controller.skip()
        serviceController.start()
    }

    fun cancel() {
        controller.cancel()
        serviceController.start()
        restAlertNotifier.cancelNotification()
    }

    fun onSessionClosed(sessionId: Long) {
        val current = state.value
        if (current.isActive && current.ownerSessionId == sessionId) {
            cancel()
        }
    }
}
