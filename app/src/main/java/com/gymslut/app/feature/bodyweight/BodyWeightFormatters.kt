package com.gymslut.app.feature.bodyweight

import com.gymslut.app.data.local.entity.BodyWeightEntity
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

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

    fun parseWeightKgInput(rawInput: String): BodyWeightInputResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return BodyWeightInputResult.Invalid("Informe o peso em kg.")
        }
        if (trimmed.contains(',') && trimmed.contains('.')) {
            return BodyWeightInputResult.Invalid(
                "Use apenas vírgula ou ponto como separador decimal (ex.: 78,5)."
            )
        }
        val normalized = trimmed.replace(',', '.')
        val parsed = normalized.toDoubleOrNull()
        if (parsed == null || !parsed.isFinite()) {
            return BodyWeightInputResult.Invalid("Informe um peso numérico válido (ex.: 78,5).")
        }
        if (parsed <= 0.0) {
            return BodyWeightInputResult.Invalid("O peso deve ser maior que zero.")
        }
        return BodyWeightInputResult.Valid(parsed)
    }

    fun formatWeightKg(weightKg: Double): String {
        val decimalFormat = DecimalFormat("0.##", ptBrSymbols)
        return "${decimalFormat.format(weightKg)} kg"
    }

    fun formatTrendKg(movingAverageKg: Double): String {
        return String.format(ptBrLocale, "%.2f kg", movingAverageKg)
    }

    fun formatDeltaKg(deltaKg: Double): String {
        val decimalFormat = DecimalFormat("0.##", ptBrSymbols)
        val formatted = decimalFormat.format(kotlin.math.abs(deltaKg))
        return when {
            formatted == "0" -> "0 kg"
            deltaKg > 0.0 -> "+$formatted kg"
            else -> "-$formatted kg"
        }
    }

    fun formatInputWeight(weightKg: Double): String {
        return DecimalFormat("0.##", ptBrSymbols).format(weightKg)
    }

    fun formatAxisValue(value: Double): String {
        return DecimalFormat("0.#", ptBrSymbols).format(value)
    }

    fun formatDate(date: LocalDate): String = date.format(fullDateFormatter)

    fun formatShortDate(date: LocalDate): String = date.format(shortDateFormatter)

    fun formatTime(time: LocalTime): String = time.format(timeFormatter)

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
        val base = formatWeightKg(latest.weightKg)
        val trend = latest.movingAverageKg?.let { avg ->
            " • Tendência 7d: ${formatTrendKg(avg)}"
        }.orEmpty()
        return "$base$trend"
    }
}
