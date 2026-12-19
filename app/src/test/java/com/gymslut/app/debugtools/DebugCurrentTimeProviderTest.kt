package com.gymslut.app.debugtools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class DebugCurrentTimeProviderTest {

    @Test
    fun withoutOverride_returnsExactSystemClockInstant() {
        val zone = ZoneId.of("America/Sao_Paulo")
        val fixedInstant = ZonedDateTime.of(2026, 5, 10, 18, 45, 30, 0, zone).toInstant()
        val store = DebugDateOverrideStore.inMemory(
            systemDateProvider = { LocalDate.of(2026, 5, 10) }
        )
        val provider = DebugCurrentTimeProvider(
            dateOverrideStore = store,
            systemClock = Clock.fixed(fixedInstant, zone)
        )

        assertEquals(fixedInstant, provider.nowInstant())
        assertEquals(fixedInstant.toEpochMilli(), provider.nowEpochMs())
    }

    @Test
    fun withTimeTravelOverride_shiftsDatePreservingWallClockTime() {
        val zone = ZoneId.of("America/Sao_Paulo")
        val fixedInstant = ZonedDateTime.of(2026, 5, 10, 18, 45, 30, 0, zone).toInstant()
        val store = DebugDateOverrideStore.inMemory(
            systemDateProvider = { LocalDate.of(2026, 5, 10) }
        )
        val provider = DebugCurrentTimeProvider(
            dateOverrideStore = store,
            systemClock = Clock.fixed(fixedInstant, zone)
        )

        val shiftedDate = LocalDate.of(2026, 5, 15)
        store.setDate(shiftedDate)

        val shiftedZdt = provider.nowInstant().atZone(zone)
        assertEquals(shiftedDate, shiftedZdt.toLocalDate())
        assertEquals(LocalTime.of(18, 45, 30), shiftedZdt.toLocalTime())

        store.clear()
        assertEquals(fixedInstant, provider.nowInstant())
    }

    @Test
    fun defaultConstructor_usesSystemClock() {
        val store = DebugDateOverrideStore.inMemory()
        val provider = DebugCurrentTimeProvider(store)
        assertTrue(provider.nowEpochMs() > 0L)
    }
}
