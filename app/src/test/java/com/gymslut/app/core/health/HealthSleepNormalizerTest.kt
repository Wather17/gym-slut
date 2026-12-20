package com.gymslut.app.core.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class HealthSleepNormalizerTest {

    private val spZone = ZoneId.of("America/Sao_Paulo")
    private val utcZone = ZoneId.of("UTC")

    private fun ms(year: Int, month: Int, day: Int, hour: Int, minute: Int, zone: ZoneId = spZone): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun emptyAndInvalidSessions_returnEmptyMap() {
        assertTrue(HealthSleepNormalizer.normalize(emptyList(), spZone).isEmpty())
        val zeroDuration = RawSleepSession(
            startEpochMs = ms(2026, 5, 10, 7, 0),
            endEpochMs = ms(2026, 5, 10, 7, 0)
        )
        assertTrue(HealthSleepNormalizer.normalize(listOf(zeroDuration), spZone).isEmpty())
    }

    @Test
    fun sessionCrossingMidnight_isAssignedToWakeUpLocalDay_withoutStages() {
        val start = ms(2026, 5, 9, 23, 30)
        val end = ms(2026, 5, 10, 6, 45)

        val result = HealthSleepNormalizer.normalize(
            sessions = listOf(RawSleepSession(startEpochMs = start, endEpochMs = end)),
            zoneId = spZone
        )

        val expectedDay = LocalDate.of(2026, 5, 10).toEpochDay()
        assertEquals(setOf(expectedDay), result.keys)
        val day = result.getValue(expectedDay)
        assertEquals(435, day.sleepDurationMinutes)
        assertEquals(start, day.sleepStartEpochMs)
        assertEquals(end, day.sleepEndEpochMs)
        assertNull(day.sleepDeepMinutes)
        assertNull(day.sleepRemMinutes)
        assertNull(day.sleepLightMinutes)
        assertNull(day.sleepAwakeMinutes)
    }

    @Test
    fun sessionWithStages_excludesAwakeAndOutOfBedFromDuration() {
        val session = RawSleepSession(
            startEpochMs = ms(2026, 5, 9, 23, 0),
            endEpochMs = ms(2026, 5, 10, 7, 0), // 480 min total na cama
            stages = listOf(
                RawSleepStage(ms(2026, 5, 9, 23, 0), ms(2026, 5, 10, 0, 30), HealthSleepStageType.LIGHT), // 90
                RawSleepStage(ms(2026, 5, 10, 0, 30), ms(2026, 5, 10, 2, 0), HealthSleepStageType.DEEP), // 90
                RawSleepStage(ms(2026, 5, 10, 2, 0), ms(2026, 5, 10, 2, 30), HealthSleepStageType.AWAKE), // 30
                RawSleepStage(ms(2026, 5, 10, 2, 30), ms(2026, 5, 10, 4, 0), HealthSleepStageType.REM), // 90
                RawSleepStage(ms(2026, 5, 10, 4, 0), ms(2026, 5, 10, 4, 15), HealthSleepStageType.OUT_OF_BED), // 15
                RawSleepStage(ms(2026, 5, 10, 4, 15), ms(2026, 5, 10, 6, 45), HealthSleepStageType.LIGHT), // 150
                RawSleepStage(ms(2026, 5, 10, 6, 45), ms(2026, 5, 10, 7, 0), HealthSleepStageType.AWAKE_IN_BED) // 15
            )
        )

        val result = HealthSleepNormalizer.normalize(listOf(session), spZone)
        val day = result.getValue(LocalDate.of(2026, 5, 10).toEpochDay())

        assertEquals(420, day.sleepDurationMinutes) // 90 + 90 + 90 + 150
        assertEquals(90, day.sleepDeepMinutes)
        assertEquals(90, day.sleepRemMinutes)
        assertEquals(240, day.sleepLightMinutes)
        assertEquals(45, day.sleepAwakeMinutes) // 30 + 15
    }

    @Test
    fun overlappingSessionsAndNapSameDay_deduplicatesAndKeepsLongestWindow() {
        val mainNight = RawSleepSession(
            startEpochMs = ms(2026, 5, 9, 23, 0),
            endEpochMs = ms(2026, 5, 10, 6, 0), // 420 min
            stages = listOf(
                RawSleepStage(ms(2026, 5, 9, 23, 0), ms(2026, 5, 10, 1, 0), HealthSleepStageType.DEEP),
                RawSleepStage(ms(2026, 5, 10, 1, 0), ms(2026, 5, 10, 6, 0), HealthSleepStageType.LIGHT)
            )
        )
        val overlappingDuplicate = RawSleepSession(
            startEpochMs = ms(2026, 5, 10, 5, 0),
            endEpochMs = ms(2026, 5, 10, 7, 0) // 1h sobreposta + 1h nova
        )
        val afternoonNap = RawSleepSession(
            startEpochMs = ms(2026, 5, 10, 14, 0),
            endEpochMs = ms(2026, 5, 10, 14, 30) // 30 min
        )

        val result = HealthSleepNormalizer.normalize(
            sessions = listOf(afternoonNap, overlappingDuplicate, mainNight),
            zoneId = spZone
        )
        val day = result.getValue(LocalDate.of(2026, 5, 10).toEpochDay())

        assertEquals(510, day.sleepDurationMinutes) // 420 + 60 (não sobreposto) + 30
        assertEquals(mainNight.startEpochMs, day.sleepStartEpochMs)
        assertEquals(mainNight.endEpochMs, day.sleepEndEpochMs)
        assertEquals(120, day.sleepDeepMinutes)
        assertEquals(300, day.sleepLightMinutes)
        assertEquals(0, day.sleepRemMinutes)
        assertEquals(0, day.sleepAwakeMinutes)
    }

    @Test
    fun timezoneChange_assignsSessionToCorrespondingCivilDate() {
        // 2026-05-10 01:00 UTC = 2026-05-09 22:00 America/Sao_Paulo
        val start = ms(2026, 5, 9, 17, 0, utcZone)
        val end = ms(2026, 5, 10, 1, 0, utcZone)
        val session = RawSleepSession(startEpochMs = start, endEpochMs = end)

        val inUtc = HealthSleepNormalizer.normalize(listOf(session), utcZone)
        val inSp = HealthSleepNormalizer.normalize(listOf(session), spZone)

        assertTrue(inUtc.containsKey(LocalDate.of(2026, 5, 10).toEpochDay()))
        assertTrue(inSp.containsKey(LocalDate.of(2026, 5, 9).toEpochDay()))
    }

    @Test
    fun sessionWithOnlyAwakeStages_subtractsAwakeInterval() {
        val session = RawSleepSession(
            startEpochMs = ms(2026, 5, 10, 0, 0),
            endEpochMs = ms(2026, 5, 10, 6, 0), // 360 min
            stages = listOf(
                RawSleepStage(ms(2026, 5, 10, 2, 0), ms(2026, 5, 10, 2, 40), HealthSleepStageType.AWAKE)
            )
        )

        val day = HealthSleepNormalizer.normalize(listOf(session), spZone)
            .getValue(LocalDate.of(2026, 5, 10).toEpochDay())

        assertEquals(320, day.sleepDurationMinutes)
        assertEquals(40, day.sleepAwakeMinutes)
    }
}
