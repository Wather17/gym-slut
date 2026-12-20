package com.gymslut.app.feature.bodyweight

import com.gymslut.app.data.local.entity.BodyWeightEntity
import com.gymslut.app.data.local.entity.WaistMeasurementEntity
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

sealed interface BodyWeightInputResult {
    data class Valid(val valueKg: Double) : BodyWeightInputResult
    data class Invalid(val errorMessage: String) : BodyWeightInputResult
}

object BodyWeightFormatters {

    private val ptBrLocale: Locale = Locale.forLanguageTag("pt-BR")
    private val ptBrSymbols: DecimalFormatSymbols = DecimalFormatSymbols(ptBrLocale)

    private val fullDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd/MM/yyyy", ptBrLocale)
    private val shortDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd/MM", ptBrLocale)
    private val timeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", ptBrLocale)
    private val dateTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd/MM/yyyy • HH:mm", ptBrLocale)
    private val monthYearFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMMM yyyy", ptBrLocale)

    fun parseWeightKgInput(rawInput: String): BodyWeightInputResult = parsePositiveMeasurement(
        rawInput = rawInput,
        emptyMessage = "Informe o peso em kg.",
        separatorMessage = "Use apenas vírgula ou ponto como separador decimal (ex.: 78,5).",
        invalidNumberMessage = "Informe um peso numérico válido (ex.: 78,5).",
        nonPositiveMessage = "O peso deve ser maior que zero.",
        minValue = MIN_WEIGHT_KG,
        maxValue = MAX_WEIGHT_KG,
        outOfRangeMessage = "Informe um peso entre 1 kg e 500 kg."
    )

    fun parseWaistCmInput(rawInput: String): BodyWeightInputResult = parsePositiveMeasurement(
        rawInput = rawInput,
        emptyMessage = "Informe a medida da cintura em cm.",
        separatorMessage = "Use apenas vírgula ou ponto como separador decimal (ex.: 93,5).",
        invalidNumberMessage = "Informe uma medida numérica válida (ex.: 93,5).",
        nonPositiveMessage = "A medida da cintura deve ser maior que zero.",
        minValue = MIN_WAIST_CM,
        maxValue = MAX_WAIST_CM,
        outOfRangeMessage = "Informe uma medida entre 10 cm e 300 cm."
    )

    private fun parsePositiveMeasurement(
        rawInput: String,
        emptyMessage: String,
        separatorMessage: String,
        invalidNumberMessage: String,
        nonPositiveMessage: String,
        minValue: Double,
        maxValue: Double,
        outOfRangeMessage: String
    ): BodyWeightInputResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return BodyWeightInputResult.Invalid(emptyMessage)
        }
        if (trimmed.contains(',') && trimmed.contains('.')) {
            return BodyWeightInputResult.Invalid(separatorMessage)
        }
        if (trimmed.contains('e', ignoreCase = true) || !PLAIN_DECIMAL_REGEX.matches(trimmed)) {
            return BodyWeightInputResult.Invalid(invalidNumberMessage)
        }
        val normalized = trimmed.replace(',', '.')
        val parsed = normalized.toDoubleOrNull()
        if (parsed == null || !parsed.isFinite()) {
            return BodyWeightInputResult.Invalid(invalidNumberMessage)
        }
        if (parsed <= 0.0) {
            return BodyWeightInputResult.Invalid(nonPositiveMessage)
        }
        if (parsed < minValue || parsed > maxValue) {
            return BodyWeightInputResult.Invalid(outOfRangeMessage)
        }
        return BodyWeightInputResult.Valid(parsed)
    }

    private const val MIN_WEIGHT_KG = 1.0
    private const val MAX_WEIGHT_KG = 500.0
    private const val MIN_WAIST_CM = 10.0
    private const val MAX_WAIST_CM = 300.0
    private val PLAIN_DECIMAL_REGEX = Regex("^[+-]?[0-9]+([.,][0-9]+)?$")

    fun formatWeightKg(weightKg: Double): String = formatValueWithUnit(weightKg, "kg")

    fun formatWaistCm(circumferenceCm: Double): String = formatValueWithUnit(circumferenceCm, "cm")

    fun formatTrendKg(movingAverageKg: Double): String = formatTrendWithUnit(movingAverageKg, "kg")

    fun formatTrendCm(movingAverageCm: Double): String = formatTrendWithUnit(movingAverageCm, "cm")

    fun formatDeltaKg(deltaKg: Double): String = formatDeltaWithUnit(deltaKg, "kg")

    fun formatDeltaCm(deltaCm: Double): String = formatDeltaWithUnit(deltaCm, "cm")

    private fun formatValueWithUnit(value: Double, unit: String): String {
        val decimalFormat = DecimalFormat("0.##", ptBrSymbols)
        return "${decimalFormat.format(value)} $unit"
    }

    private fun formatTrendWithUnit(movingAverage: Double, unit: String): String =
        String.format(ptBrLocale, "%.2f %s", movingAverage, unit)

    private fun formatDeltaWithUnit(delta: Double, unit: String): String {
        val decimalFormat = DecimalFormat("0.##", ptBrSymbols)
        val formatted = decimalFormat.format(abs(delta))
        return when {
            formatted == "0" -> "0 $unit"
            delta > 0.0 -> "+$formatted $unit"
            else -> "-$formatted $unit"
        }
    }

    fun formatInputWeight(weightKg: Double): String =
        DecimalFormat("0.##", ptBrSymbols).format(weightKg)

    fun formatAxisValue(value: Double, span: Double = 1.0): String {
        val pattern = if (span < 0.4) "0.##" else "0.#"
        return DecimalFormat(pattern, ptBrSymbols).format(value)
    }

    fun formatDate(date: LocalDate): String = date.format(fullDateFormatter)

    fun formatShortDate(date: LocalDate): String = date.format(shortDateFormatter)

    fun formatTime(time: LocalTime): String = time.format(timeFormatter)

    fun formatMonthYear(yearMonth: YearMonth): String {
        val raw = yearMonth.format(monthYearFormatter)
        return raw.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(ptBrLocale) else ch.toString()
        }
    }

    fun formatEntryCount(count: Int): String =
        if (count == 1) "1 registro" else "$count registros"

    fun formatEpochDateTime(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        return Instant.ofEpochMilli(epochMs).atZone(zoneId).format(dateTimeFormatter)
    }

    fun combineDateAndTime(
        date: LocalDate,
        time: LocalTime,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        return LocalDateTime.of(date, time).atZone(zoneId).toInstant().toEpochMilli()
    }

    fun formatCompactSummary(
        entries: List<BodyWeightEntity>,
        referenceDate: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String? {
        val latest = BodyWeightTrendCalculator.calculate(entries, referenceDate, zoneId).latestDailyPoint
            ?: return null
        return formatMetricSummary(
            valueText = formatWeightKg(latest.weightKg),
            trendText = latest.movingAverageKg?.let(::formatTrendKg)
        )
    }

    fun formatCompactWaistSummary(
        entries: List<WaistMeasurementEntity>,
        referenceDate: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String? {
        val latest = MeasurementTrendCalculator.calculate(
            entries = entries,
            referenceDate = referenceDate,
            zoneId = zoneId,
            idSelector = { it.id },
            valueSelector = { it.circumferenceCm },
            measuredAtSelector = { it.measuredAtEpochMs }
        ).latestDailyPoint ?: return null
        return formatMetricSummary(
            valueText = formatWaistCm(latest.value),
            trendText = latest.movingAverage?.let(::formatTrendCm)
        )
    }

    fun formatBodyMeasurementsSubtitle(
        weightSummary: String?,
        waistSummary: String?,
        emptyFallback: String
    ): String = when {
        weightSummary != null && waistSummary != null ->
            "Peso: $weightSummary\nCintura: $waistSummary"
        weightSummary != null -> "Peso: $weightSummary"
        waistSummary != null -> "Cintura: $waistSummary"
        else -> emptyFallback
    }

    private fun formatMetricSummary(valueText: String, trendText: String?): String {
        val trendPart = trendText?.let { " • Tendência 7d: $it" }.orEmpty()
        return "$valueText$trendPart"
    }
}
