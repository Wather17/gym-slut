package com.gymslut.app.core.workout

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resolve a duração efetiva do timer de descanso em segundos.
 * Em `release`, sempre retorna o valor configurado na ficha; em `debug`, permite override rápido para QA.
 */
fun interface RestTimerDurationResolver {
    fun resolve(defaultSeconds: Int): Int
}

@Singleton
class DefaultRestTimerDurationResolver @Inject constructor() : RestTimerDurationResolver {
    override fun resolve(defaultSeconds: Int): Int = defaultSeconds
}
