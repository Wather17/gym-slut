package com.gymslut.app.feature.bodyweight

import com.gymslut.app.core.locale.AppLocaleHelper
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

    private val ptBrLocale: Locale = AppLocaleHelper.PT_BR
    private val ptBrSymbols: DecimalFormatSymbols = DecimalFormatSymbols(ptBrLocale)

    private fun resolveLocale(locale: Locale): Locale =
        if (AppLocaleHelper.isEnglish(locale)) AppLocaleHelper.EN else ptBrLocale

    private fun symbolsFor(locale: Locale): DecimalFormatSymbols =
        if (AppLocaleHelper.isEnglish(locale)) DecimalFormatSymbols(AppLocaleHelper.EN) else ptBrSymbols

    private fun fullDateFormatter(locale: Locale): DateTimeFormatter =
        if (AppLocaleHelper.isEnglish(locale)) {
            DateTimeFormatter.ofPattern("MM/dd/yyyy", AppLocaleHelper.EN)
        } else {
            DateTimeFormatter.ofPattern("dd/MM/yyyy", ptBrLocale)
        }

    private fun shortDateFormatter(locale: Locale): DateTimeFormatter =
        if (AppLocaleHelper.isEnglish(locale)) {
            DateTimeFormatter.ofPattern("MM/dd", AppLocaleHelper.EN)
        } else {
            DateTimeFormatter.ofPattern("dd/MM", ptBrLocale)
        }

    private val timeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", ptBrLocale)

    private fun dateTimeFormatter(locale: Locale): DateTimeFormatter =
        if (AppLocaleHelper.isEnglish(locale)) {
            DateTimeFormatter.ofPattern("MM/dd/yyyy • HH:mm", AppLocaleHelper.EN)
        } else {
            DateTimeFormatter.ofPattern("dd/MM/yyyy • HH:mm", ptBrLocale)
        }

    private fun monthYearFormatter(locale: Locale): DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMMM yyyy", resolveLocale(locale))

    fun parseWeightKgInput(
        rawInput: String,
        locale: Locale = ptBrLocale
    ): BodyWeightInputResult {
        val en = AppLocaleHelper.isEnglish(locale)
        return parsePositiveMeasurement(
            rawInput = rawInput,
            emptyMessage = if (en) "Enter weight in kg." else "Informe o peso em kg.",
            separatorMessage = if (en) {
                "Use only a comma or period as the decimal separator (e.g. 78.5)."
            } else {
                "Use apenas vírgula ou ponto como separador decimal (ex.: 78,5)." // i18n-ignore: JVM PT-BR formatter fallback
            },
            invalidNumberMessage = if (en) {
                "Enter a valid numeric weight (e.g. 78.5)."
            } else {
                "Informe um peso numérico válido (ex.: 78,5)." // i18n-ignore: JVM PT-BR formatter fallback
            },
            nonPositiveMessage = if (en) {
                "Weight must be greater than zero."
            } else {
                "O peso deve ser maior que zero."
            },
            minValue = MIN_WEIGHT_KG,
            maxValue = MAX_WEIGHT_KG,
            outOfRangeMessage = if (en) {
                "Enter a weight between 1 kg and 500 kg."
            } else {
                "Informe um peso entre 1 kg e 500 kg."
            }
        )
    }

    fun parseWaistCmInput(
        rawInput: String,
        locale: Locale = ptBrLocale
    ): BodyWeightInputResult {
        val en = AppLocaleHelper.isEnglish(locale)
        return parsePositiveMeasurement(
            rawInput = rawInput,
            emptyMessage = if (en) "Enter waist measurement in cm." else "Informe a medida da cintura em cm.",
            separatorMessage = if (en) {
                "Use only a comma or period as the decimal separator (e.g. 93.5)."
            } else {
                "Use apenas vírgula ou ponto como separador decimal (ex.: 93,5)." // i18n-ignore: JVM PT-BR formatter fallback
            },
            invalidNumberMessage = if (en) {
                "Enter a valid numeric measurement (e.g. 93.5)."
            } else {
                "Informe uma medida numérica válida (ex.: 93,5)." // i18n-ignore: JVM PT-BR formatter fallback
            },
            nonPositiveMessage = if (en) {
                "Waist measurement must be greater than zero."
            } else {
                "A medida da cintura deve ser maior que zero."
            },
            minValue = MIN_WAIST_CM,
            maxValue = MAX_WAIST_CM,
            outOfRangeMessage = if (en) {
                "Enter a measurement between 10 cm and 300 cm."
            } else {
                "Informe uma medida entre 10 cm e 300 cm."
            }
        )
    }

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

    fun formatWeightKg(weightKg: Double, locale: Locale = ptBrLocale): String =
        formatValueWithUnit(weightKg, "kg", locale)

    fun formatWaistCm(circumferenceCm: Double, locale: Locale = ptBrLocale): String =
        formatValueWithUnit(circumferenceCm, "cm", locale)

    fun formatTrendKg(movingAverageKg: Double, locale: Locale = ptBrLocale): String =
        formatTrendWithUnit(movingAverageKg, "kg", locale)

    fun formatTrendCm(movingAverageCm: Double, locale: Locale = ptBrLocale): String =
        formatTrendWithUnit(movingAverageCm, "cm", locale)

    fun formatDeltaKg(deltaKg: Double, locale: Locale = ptBrLocale): String =
        formatDeltaWithUnit(deltaKg, "kg", locale)

    fun formatDeltaCm(deltaCm: Double, locale: Locale = ptBrLocale): String =
        formatDeltaWithUnit(deltaCm, "cm", locale)

    private fun formatValueWithUnit(value: Double, unit: String, locale: Locale): String {
        val decimalFormat = DecimalFormat("0.##", symbolsFor(locale))
        return "${decimalFormat.format(value)} $unit"
    }

    private fun formatTrendWithUnit(movingAverage: Double, unit: String, locale: Locale): String =
        String.format(resolveLocale(locale), "%.2f %s", movingAverage, unit)

    private fun formatCompactTrendWithUnit(movingAverage: Double, unit: String, locale: Locale): String {
        val decimalFormat = DecimalFormat("0.#", symbolsFor(locale))
        return "${decimalFormat.format(movingAverage)} $unit"
    }

    private fun formatDeltaWithUnit(delta: Double, unit: String, locale: Locale): String {
        val decimalFormat = DecimalFormat("0.##", symbolsFor(locale))
        val formatted = decimalFormat.format(abs(delta))
        return when {
            formatted == "0" -> "0 $unit"
            delta > 0.0 -> "+$formatted $unit"
            else -> "-$formatted $unit"
        }
    }

    fun formatInputWeight(weightKg: Double, locale: Locale = ptBrLocale): String =
        DecimalFormat("0.##", symbolsFor(locale)).format(weightKg)

    fun formatAxisValue(value: Double, span: Double = 1.0, locale: Locale = ptBrLocale): String {
        val pattern = if (span < 0.4) "0.##" else "0.#"
        return DecimalFormat(pattern, symbolsFor(locale)).format(value)
    }

    fun formatDate(date: LocalDate, locale: Locale = ptBrLocale): String =
        date.format(fullDateFormatter(locale))

    fun formatShortDate(date: LocalDate, locale: Locale = ptBrLocale): String =
        date.format(shortDateFormatter(locale))

    fun formatTime(time: LocalTime): String = time.format(timeFormatter)

    fun formatMonthYear(yearMonth: YearMonth, locale: Locale = ptBrLocale): String {
        val resolved = resolveLocale(locale)
        val raw = yearMonth.format(monthYearFormatter(resolved))
        return raw.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(resolved) else ch.toString()
        }
    }

    fun formatEntryCount(count: Int, locale: Locale = ptBrLocale): String =
        if (AppLocaleHelper.isEnglish(locale)) {
            if (count == 1) "1 record" else "$count records"
        } else {
            if (count == 1) "1 registro" else "$count registros"
        }

    fun formatEpochDateTime(
        epochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = ptBrLocale
    ): String {
        return Instant.ofEpochMilli(epochMs).atZone(zoneId).format(dateTimeFormatter(locale))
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
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = ptBrLocale
    ): String? {
        val latest = BodyWeightTrendCalculator.calculate(entries, referenceDate, zoneId).latestDailyPoint
            ?: return null
        return formatMetricSummary(
            valueText = formatWeightKg(latest.weightKg, locale),
            trendText = latest.movingAverageKg?.let { formatCompactTrendWithUnit(it, "kg", locale) },
            locale = locale
        )
    }

    fun formatCompactWaistSummary(
        entries: List<WaistMeasurementEntity>,
        referenceDate: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = ptBrLocale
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
            valueText = formatWaistCm(latest.value, locale),
            trendText = latest.movingAverage?.let { formatCompactTrendWithUnit(it, "cm", locale) },
            locale = locale
        )
    }

    fun formatBodyMeasurementsSubtitle(
        weightSummary: String?,
        waistSummary: String?,
        emptyFallback: String,
        locale: Locale = ptBrLocale
    ): String {
        val en = AppLocaleHelper.isEnglish(locale)
        val weightLabel = if (en) "Weight" else "Peso"
        val waistLabel = if (en) "Waist" else "Cintura"
        return when {
            weightSummary != null && waistSummary != null ->
                "$weightLabel: $weightSummary\n$waistLabel: $waistSummary"
            weightSummary != null -> "$weightLabel: $weightSummary"
            waistSummary != null -> "$waistLabel: $waistSummary"
            else -> emptyFallback
        }
    }

    private fun formatMetricSummary(
        valueText: String,
        trendText: String?,
        locale: Locale
    ): String {
        val prefix = if (AppLocaleHelper.isEnglish(locale)) " • 7d trend: " else " • Tendência 7d: " // i18n-ignore: JVM PT-BR formatter fallback
        val trendPart = trendText?.let { "$prefix$it" }.orEmpty()
        return "$valueText$trendPart"
    }
}
