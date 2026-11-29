package com.gymslut.app.debugtools

import com.gymslut.app.core.workout.RestTimerDurationResolver
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementação Debug de [RestTimerDurationResolver] que aplica o override de [DebugTimerOverrideStore]
 * quando a duração original do exercício é positiva.
 */
@Singleton
class DebugRestTimerDurationResolver @Inject constructor(
    private val timerOverrideStore: DebugTimerOverrideStore
) : RestTimerDurationResolver {

    override fun resolve(defaultSeconds: Int): Int {
        if (defaultSeconds <= 0) return defaultSeconds
        return timerOverrideStore.overrideSeconds.value ?: defaultSeconds
    }
}
