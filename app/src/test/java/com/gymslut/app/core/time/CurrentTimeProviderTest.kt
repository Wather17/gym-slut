package com.gymslut.app.core.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class CurrentTimeProviderTest {

    @Test
    fun systemCurrentTimeProvider_returnsClockInstantAndEpochMs() {
        val fixedInstant = Instant.parse("2026-06-15T14:30:45.123Z")
        val provider = SystemCurrentTimeProvider(Clock.fixed(fixedInstant, ZoneOffset.UTC))

        assertEquals(fixedInstant, provider.nowInstant())
        assertEquals(fixedInstant.toEpochMilli(), provider.nowEpochMs())

        val defaultProvider = SystemCurrentTimeProvider()
        assertTrue(defaultProvider.nowEpochMs() > 0L)
    }
}
