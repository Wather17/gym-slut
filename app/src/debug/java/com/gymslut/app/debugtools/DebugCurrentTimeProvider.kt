package com.gymslut.app.debugtools

import com.gymslut.app.core.time.CurrentTimeProvider
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementação Debug de [CurrentTimeProvider] conectada ao [DebugDateOverrideStore].
 * Quando o Time Travel está ativo, desloca a data preservando o horário civil atual do relógio.
 */
@Singleton
class DebugCurrentTimeProvider internal constructor(
    private val dateOverrideStore: DebugDateOverrideStore,
    private val systemClock: Clock
) : CurrentTimeProvider {

    @Inject
    constructor(dateOverrideStore: DebugDateOverrideStore) : this(
        dateOverrideStore = dateOverrideStore,
        systemClock = Clock.systemDefaultZone()
    )

    override fun nowInstant(): Instant {
        val nowZdt = Instant.now(systemClock).atZone(systemClock.zone)
        val overrideDate = dateOverrideStore.overrideDate.value ?: return nowZdt.toInstant()
        return overrideDate
            .atTime(nowZdt.toLocalTime())
            .atZone(systemClock.zone)
            .toInstant()
    }
}
