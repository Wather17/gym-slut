package com.gymslut.app.feature.bodyweight

import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneOffset

class BodyWeightFormattersTest {

    @Test
    fun parseWeightKgInput_acceptsCommaAndDotAndRejectsInvalidValues() {
        val comma = BodyWeightFormatters.parseWeightKgInput("  78,5 ")
        assertTrue(comma is BodyWeightInputResult.Valid)
        assertEquals(78.5, (comma as BodyWeightInputResult.Valid).valueKg, 0.0001)

        val dot = BodyWeightFormatters.parseWeightKgInput("99.4")
        assertTrue(dot is BodyWeightInputResult.Valid)
        assertEquals(99.4, (dot as BodyWeightInputResult.Valid).valueKg, 0.0001)

        listOf("", "   ", "abc", "78,5.2", "0", "0,0", "-5", "NaN", "Infinity", "0,004", "0,9", "500,1", "1e308", "1E2").forEach { invalid ->
            val result = BodyWeightFormatters.parseWeightKgInput(invalid)
            assertTrue("Deveria rejeitar '$invalid'", result is BodyWeightInputResult.Invalid)
            assertTrue((result as BodyWeightInputResult.Invalid).errorMessage.isNotBlank())
        }
    }

    @Test
    fun formattingHelpers_renderExpectedPtBrStrings() {
        assertEquals("100 kg", BodyWeightFormatters.formatWeightKg(100.0))
        assertEquals("98,8 kg", BodyWeightFormatters.formatWeightKg(98.8))
        assertEquals("99,75 kg", BodyWeightFormatters.formatWeightKg(99.75))

        assertEquals("99,40 kg", BodyWeightFormatters.formatTrendKg(99.4))
        assertEquals("99,18 kg", BodyWeightFormatters.formatTrendKg(595.1 / 6.0))

        assertEquals("+0,5 kg", BodyWeightFormatters.formatDeltaKg(0.5))
        assertEquals("-0,2 kg", BodyWeightFormatters.formatDeltaKg(-0.2))
        assertEquals("0 kg", BodyWeightFormatters.formatDeltaKg(0.0))

        assertEquals("99,8", BodyWeightFormatters.formatInputWeight(99.8))
        assertEquals("100", BodyWeightFormatters.formatInputWeight(100.0))
        assertEquals("99,5", BodyWeightFormatters.formatAxisValue(99.5))

        val date = LocalDate.of(2026, 12, 4)
        val time = LocalTime.of(7, 5)
        assertEquals("04/12/2026", BodyWeightFormatters.formatDate(date))
        assertEquals("04/12", BodyWeightFormatters.formatShortDate(date))
        assertEquals("07:05", BodyWeightFormatters.formatTime(time))

        val epochMs = BodyWeightFormatters.combineDateAndTime(date, time, ZoneOffset.UTC)
        assertEquals("04/12/2026 • 07:05", BodyWeightFormatters.formatEpochDateTime(epochMs, ZoneOffset.UTC))

        assertNull(BodyWeightFormatters.formatCompactSummary(emptyList(), date, ZoneOffset.UTC))
        val day1 = BodyWeightEntity(1L, 100.0, BodyWeightFormatters.combineDateAndTime(date.minusDays(1), time, ZoneOffset.UTC))
        assertEquals("100 kg", BodyWeightFormatters.formatCompactSummary(listOf(day1), date, ZoneOffset.UTC))
        val day2 = BodyWeightEntity(2L, 99.6, BodyWeightFormatters.combineDateAndTime(date, time, ZoneOffset.UTC))
        assertEquals(
            "99,6 kg • Tendência 7d: 99,8 kg",
            BodyWeightFormatters.formatCompactSummary(listOf(day1, day2), date, ZoneOffset.UTC)
        )
        assertEquals(
            "99.6 kg • 7d trend: 99.8 kg",
            BodyWeightFormatters.formatCompactSummary(listOf(day1, day2), date, ZoneOffset.UTC, locale = java.util.Locale.US)
        )

        assertEquals("93,5 cm", BodyWeightFormatters.formatWaistCm(93.5))
        assertEquals("93,50 cm", BodyWeightFormatters.formatTrendCm(93.5))
        assertEquals("93,30 cm", BodyWeightFormatters.formatTrendCm(93.3))
        assertEquals("-0,2 cm", BodyWeightFormatters.formatDeltaCm(-0.2))
        assertEquals("+0,4 cm", BodyWeightFormatters.formatDeltaCm(0.4))
        assertEquals("0 cm", BodyWeightFormatters.formatDeltaCm(0.0))

        val waistComma = BodyWeightFormatters.parseWaistCmInput(" 93,5 ")
        assertTrue(waistComma is BodyWeightInputResult.Valid)
        assertEquals(93.5, (waistComma as BodyWeightInputResult.Valid).valueKg, 0.0001)
        listOf("", "  ", "abc", "93,5.1", "0", "-1", "9,9", "300,1", "1e308").forEach { bad ->
            assertTrue(BodyWeightFormatters.parseWaistCmInput(bad) is BodyWeightInputResult.Invalid)
        }

        // Eixo Y com variações pequenas não gera rótulos duplicados
        val smallSpanLabels = listOf(80.04, 80.0, 79.96).map {
            BodyWeightFormatters.formatAxisValue(it, span = 0.08)
        }
        assertEquals(3, smallSpanLabels.distinct().size)
        assertEquals(listOf("80,04", "80", "79,96"), smallSpanLabels)

        val w1 = WaistMeasurementEntity(1L, 94.0, BodyWeightFormatters.combineDateAndTime(date.minusDays(1), time, ZoneOffset.UTC))
        val w2 = WaistMeasurementEntity(2L, 93.6, BodyWeightFormatters.combineDateAndTime(date, time, ZoneOffset.UTC))
        assertEquals(
            "93,6 cm • Tendência 7d: 93,8 cm",
            BodyWeightFormatters.formatCompactWaistSummary(listOf(w1, w2), date, ZoneOffset.UTC)
        )
        assertEquals(
            "93.6 cm • 7d trend: 93.8 cm",
            BodyWeightFormatters.formatCompactWaistSummary(listOf(w1, w2), date, ZoneOffset.UTC, locale = java.util.Locale.US)
        )
        assertEquals(
            "Peso: 99,6 kg • Tendência 7d: 99,8 kg\nCintura: 93,6 cm • Tendência 7d: 93,8 cm",
            BodyWeightFormatters.formatBodyMeasurementsSubtitle(
                weightSummary = "99,6 kg • Tendência 7d: 99,8 kg",
                waistSummary = "93,6 cm • Tendência 7d: 93,8 cm",
                emptyFallback = "Vazio"
            )
        )
        assertEquals(
            "Weight: 99.6 kg • 7d trend: 99.8 kg\nWaist: 93.6 cm • 7d trend: 93.8 cm",
            BodyWeightFormatters.formatBodyMeasurementsSubtitle(
                weightSummary = "99.6 kg • 7d trend: 99.8 kg",
                waistSummary = "93.6 cm • 7d trend: 93.8 cm",
                emptyFallback = "Empty",
                locale = java.util.Locale.US
            )
        )
        assertEquals("Vazio", BodyWeightFormatters.formatBodyMeasurementsSubtitle(null, null, "Vazio"))
    }

    @Test
    fun formatMonthYearAndEntryCount_renderExpectedPtBrStrings() {
        assertEquals("Dezembro 2026", BodyWeightFormatters.formatMonthYear(YearMonth.of(2026, 12)))
        assertEquals("Janeiro 2026", BodyWeightFormatters.formatMonthYear(YearMonth.of(2026, 1)))
        assertEquals("Março 2025", BodyWeightFormatters.formatMonthYear(YearMonth.of(2025, 3)))

        assertEquals("0 registros", BodyWeightFormatters.formatEntryCount(0))
        assertEquals("1 registro", BodyWeightFormatters.formatEntryCount(1))
        assertEquals("2 registros", BodyWeightFormatters.formatEntryCount(2))
        assertEquals("12 registros", BodyWeightFormatters.formatEntryCount(12))
    }
}
