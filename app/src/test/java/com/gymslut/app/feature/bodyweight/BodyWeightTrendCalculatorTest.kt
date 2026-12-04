package com.gymslut.app.feature.bodyweight

import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

class BodyWeightTrendCalculatorTest {

    private val utc: ZoneId = ZoneOffset.UTC

    private fun weight(id: Long, date: LocalDate, hour: Int, minute: Int = 0, kg: Double, zone: ZoneId = utc): BodyWeightEntity {
        val epochMs = date.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()
        return BodyWeightEntity(id = id, weightKg = kg, measuredAtEpochMs = epochMs)
    }

    @Test
    fun emptyInput_returnsEmptyAnalysis() {
        val analysis = BodyWeightTrendCalculator.calculate(
            entries = emptyList(),
            referenceDate = LocalDate.of(2026, 12, 7),
            zoneId = utc
        )
        assertTrue(analysis.visibleEntries.isEmpty())
        assertTrue(analysis.dailyPoints.isEmpty())
        assertNull(analysis.latestDailyPoint)
        assertNull(analysis.deltaFromPreviousDayKg)
    }

    @Test
    fun singleDay_exposesDailyPointWithoutMovingAverage() {
        val d1 = LocalDate.of(2026, 12, 1)
        val analysis = BodyWeightTrendCalculator.calculate(
            entries = listOf(weight(1L, d1, 7, 30, 100.0)),
            referenceDate = d1,
            zoneId = utc
        )
        assertEquals(1, analysis.dailyPoints.size)
        assertEquals(100.0, analysis.latestDailyPoint!!.weightKg, 0.001)
        assertNull(analysis.latestDailyPoint!!.movingAverageKg)
        assertEquals(1, analysis.latestDailyPoint!!.windowValidDaysCount)
        assertNull(analysis.deltaFromPreviousDayKg)
    }

    @Test
    fun sevenConsecutiveDays_matchesAcceptedWorkedExample() {
        val start = LocalDate.of(2026, 12, 1)
        val weights = listOf(100.0, 99.8, 99.6, 99.4, 99.2, 99.0, 98.8)
        val entries = weights.mapIndexed { idx, kg ->
            weight((idx + 1).toLong(), start.plusDays(idx.toLong()), 7, 0, kg)
        }

        val analysis = BodyWeightTrendCalculator.calculate(
            entries = entries,
            referenceDate = start.plusDays(6),
            zoneId = utc
        )

        assertEquals(7, analysis.dailyPoints.size)
        assertNull(analysis.dailyPoints[0].movingAverageKg)
        assertEquals(99.9, analysis.dailyPoints[1].movingAverageKg!!, 0.0001)
        assertEquals(98.8, analysis.latestDailyPoint!!.weightKg, 0.0001)
        assertEquals(99.4, analysis.latestDailyPoint!!.movingAverageKg!!, 0.0001)
        assertEquals(7, analysis.latestDailyPoint!!.windowValidDaysCount)
        assertEquals(-0.2, analysis.deltaFromPreviousDayKg!!, 0.0001)
    }

    @Test
    fun multipleEntriesSameDay_gaps_andFutureReferenceDateCutoff_workCorrectly() {
        val d1 = LocalDate.of(2026, 12, 1)
        val entries = listOf(
            weight(1L, d1, 7, 0, 100.0),
            weight(2L, d1.plusDays(1), 7, 10, 99.8),
            weight(3L, d1.plusDays(1), 20, 0, 99.4), // mesma data, posterior -> só histórico
            // Dia 3 sem pesagem
            weight(4L, d1.plusDays(3), 7, 15, 99.5),
            weight(5L, d1.plusDays(4), 7, 20, 99.2),
            weight(6L, d1.plusDays(5), 7, 5, 99.0),
            weight(7L, d1.plusDays(6), 7, 0, 98.9),
            weight(8L, d1.plusDays(7), 7, 0, 98.7)
        )

        // Na data de referência = Dia 7, Dia 8 é futuro e NÃO entra
        val day7Analysis = BodyWeightTrendCalculator.calculate(
            entries = entries,
            referenceDate = d1.plusDays(6),
            zoneId = utc
        )
        assertEquals(7, day7Analysis.visibleEntries.size) // 2 no Dia 2, sem Dia 8
        assertEquals(6, day7Analysis.dailyPoints.size) // Dias 1,2,4,5,6,7
        assertTrue(2L in day7Analysis.representativeEntryIds)
        assertTrue(3L !in day7Analysis.representativeEntryIds)
        assertEquals(2, day7Analysis.dayEntryCounts[d1.plusDays(1)])
        assertEquals(98.9, day7Analysis.latestDailyPoint!!.weightKg, 0.0001)
        assertEquals(99.40, day7Analysis.latestDailyPoint!!.movingAverageKg!!, 0.0001)

        // Avançando para o Dia 8, Dia 1 sai da janela [Dia 2 .. Dia 8]
        val day8Analysis = BodyWeightTrendCalculator.calculate(
            entries = entries,
            referenceDate = d1.plusDays(7),
            zoneId = utc
        )
        assertEquals(8, day8Analysis.visibleEntries.size)
        assertEquals(7, day8Analysis.dailyPoints.size)
        assertEquals(98.7, day8Analysis.latestDailyPoint!!.weightKg, 0.0001)
        assertEquals(6, day8Analysis.latestDailyPoint!!.windowValidDaysCount)
        assertEquals(595.1 / 6.0, day8Analysis.latestDailyPoint!!.movingAverageKg!!, 0.0001)
    }

    @Test
    fun gapGreaterThanSevenDays_requiresTwoValidDaysInsideNewWindow() {
        val d1 = LocalDate.of(2026, 12, 1)
        val entries = listOf(
            weight(1L, d1, 7, 0, 100.0),
            weight(2L, d1.plusDays(1), 7, 0, 99.8),
            weight(3L, d1.plusDays(15), 7, 0, 97.0),
            weight(4L, d1.plusDays(16), 7, 0, 96.8)
        )

        val analysis = BodyWeightTrendCalculator.calculate(
            entries = entries,
            referenceDate = d1.plusDays(20),
            zoneId = utc
        )

        assertEquals(4, analysis.dailyPoints.size)
        assertNull(analysis.dailyPoints[0].movingAverageKg)
        assertEquals(99.9, analysis.dailyPoints[1].movingAverageKg!!, 0.0001)
        // Dia +15 está isolado na janela [Dia+9 .. Dia+15]
        assertNull(analysis.dailyPoints[2].movingAverageKg)
        assertEquals(1, analysis.dailyPoints[2].windowValidDaysCount)
        // Dia +16 tem 2 dias válidos na janela
        assertEquals(96.9, analysis.dailyPoints[3].movingAverageKg!!, 0.0001)
        assertEquals(2, analysis.dailyPoints[3].windowValidDaysCount)
    }

    @Test
    fun timezoneBoundaryAndEqualTimestampTieBreaker_areDeterministic() {
        val saoPaulo = ZoneId.of("America/Sao_Paulo")
        // 2026-12-01T01:00Z = 2026-11-30 22:00 em São Paulo (UTC-3)
        val nearMidnightUtc = LocalDate.of(2026, 12, 1).atTime(1, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val entries = listOf(
            BodyWeightEntity(id = 10L, weightKg = 81.5, measuredAtEpochMs = nearMidnightUtc),
            BodyWeightEntity(id = 5L, weightKg = 80.5, measuredAtEpochMs = nearMidnightUtc)
        )

        val analysis = BodyWeightTrendCalculator.calculate(
            entries = entries,
            referenceDate = LocalDate.of(2026, 11, 30),
            zoneId = saoPaulo
        )

        assertEquals(2, analysis.visibleEntries.size)
        assertEquals(1, analysis.dailyPoints.size)
        assertEquals(LocalDate.of(2026, 11, 30), analysis.dailyPoints.first().date)
        // Em timestamps idênticos, menor ID desempata determinísticamente
        assertEquals(5L, analysis.dailyPoints.first().entryId)
        assertEquals(80.5, analysis.dailyPoints.first().weightKg, 0.0001)
    }

    @Test
    fun genericMeasurementCalculator_computesWaistSevenDayTrendAndSeriesDelta() {
        val d1 = LocalDate.of(2026, 12, 1)
        fun waist(id: Long, date: LocalDate, hour: Int, cm: Double) = WaistMeasurementEntity(
            id = id,
            circumferenceCm = cm,
            measuredAtEpochMs = date.atTime(LocalTime.of(hour, 0)).atZone(utc).toInstant().toEpochMilli()
        )
        val entries = listOf(
            waist(1L, d1, 7, 94.0),
            waist(2L, d1.plusDays(1), 7, 93.8),
            waist(3L, d1.plusDays(1), 19, 94.3), // extra mesmo dia -> fora da série diária
            waist(4L, d1.plusDays(3), 7, 93.6),
            waist(5L, d1.plusDays(4), 7, 93.4),
            waist(6L, d1.plusDays(5), 7, 93.2),
            waist(7L, d1.plusDays(6), 7, 93.0),
            waist(8L, d1.plusDays(7), 7, 92.8)
        )

        val day7Analysis = MeasurementTrendCalculator.calculate(
            entries = entries,
            referenceDate = d1.plusDays(6),
            zoneId = utc,
            idSelector = { it.id },
            valueSelector = { it.circumferenceCm },
            measuredAtSelector = { it.measuredAtEpochMs }
        )
        assertEquals(7, day7Analysis.visibleEntries.size)
        assertEquals(6, day7Analysis.dailyPoints.size)
        assertEquals(93.5, day7Analysis.latestDailyPoint!!.movingAverage!!, 0.0001)
        assertEquals(-0.2, day7Analysis.deltaFromPreviousDay!!, 0.0001)
        assertEquals(-1.0, day7Analysis.deltaFromStart!!, 0.0001)

        val day8Analysis = MeasurementTrendCalculator.calculate(
            entries = entries,
            referenceDate = d1.plusDays(7),
            zoneId = utc,
            idSelector = { it.id },
            valueSelector = { it.circumferenceCm },
            measuredAtSelector = { it.measuredAtEpochMs }
        )
        assertEquals(8, day8Analysis.visibleEntries.size)
        assertEquals(6, day8Analysis.latestDailyPoint!!.windowValidDaysCount)
        assertEquals(93.3, day8Analysis.latestDailyPoint!!.movingAverage!!, 0.0001)
        assertEquals(-1.2, day8Analysis.deltaFromStart!!, 0.0001)
    }
}
