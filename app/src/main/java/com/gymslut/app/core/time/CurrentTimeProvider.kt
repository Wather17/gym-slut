package com.gymslut.app.core.time

import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Provedor de instante atual injetável para suportar intervalos intradiários (ex.: FSRS-6)
 * e testes determinísticos sem depender de `System.currentTimeMillis()`.
 */
interface CurrentTimeProvider {
    fun nowInstant(): Instant

    fun nowEpochMs(): Long = nowInstant().toEpochMilli()
}

@Singleton
class SystemCurrentTimeProvider internal constructor(
    private val clock: Clock
) : CurrentTimeProvider {

    @Inject
    constructor() : this(Clock.systemDefaultZone())

    override fun nowInstant(): Instant = Instant.now(clock)
}
