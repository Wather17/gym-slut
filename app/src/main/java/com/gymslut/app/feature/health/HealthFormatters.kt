package com.gymslut.app.feature.health

import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Formatadores PT-BR determinísticos para métricas de Saúde (Sono, Passos e Hidratação).
 */
object HealthFormatters {
    private val PT_BR: Locale = Locale.forLanguageTag("pt-BR")
    private val INTEGER_FORMAT: NumberFormat = NumberFormat.getIntegerInstance(PT_BR)
    private val DATE_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM HH:mm", PT_BR)
    private val SHORT_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM", PT_BR)
    private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", PT_BR)

    fun formatDurationMinutes(minutes: Int?): String {
        if (minutes == null) return "—"
        val safe = minutes.coerceAtLeast(0)
        val hours = safe / 60
        val rem = safe % 60
        return when {
            hours == 0 -> "${rem}min"
            rem == 0 -> "${hours}h"
            else -> "${hours}h ${rem.toString().padStart(2, '0')}min"
        }
    }

    fun formatSteps(steps: Int?): String {
        if (steps == null) return "—"
        return INTEGER_FORMAT.format(steps.coerceAtLeast(0))
    }

    fun formatHydrationLiters(ml: Int?): String {
        if (ml == null) return "—"
        val liters = ml.coerceAtLeast(0) / 1000.0
        return String.format(PT_BR, "%.1f L", liters)
    }

    fun formatHydrationLiters(ml: Double?): String {
        if (ml == null || !ml.isFinite()) return "—"
        return String.format(PT_BR, "%.1f L", ml.coerceAtLeast(0.0) / 1000.0)
    }

    fun formatHydrationMl(ml: Int?): String {
        if (ml == null) return "—"
        return "${INTEGER_FORMAT.format(ml.coerceAtLeast(0))} mL"
    }

    fun formatSignedPercent(value: Double?): String {
        if (value == null || !value.isFinite()) return "—"
        val rounded = value.roundToInt()
        return if (rounded > 0) "+$rounded%" else "$rounded%"
    }

    fun formatPercent(value: Double?): String {
        if (value == null || !value.isFinite()) return "—"
        return "${value.roundToInt()}%"
    }

    fun formatSignedKg(value: Double?): String {
        if (value == null || !value.isFinite()) return "—"
        val sign = if (value > 0.005) "+" else if (value < -0.005) "-" else ""
        return sign + String.format(PT_BR, "%.2f kg", abs(value))
    }

    fun formatMinuteOfDay(minuteOfDay: Int?): String {
        if (minuteOfDay == null) return "—"
        val normalized = ((minuteOfDay % 1440) + 1440) % 1440
        val h = normalized / 60
        val m = normalized % 60
        return "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}"
    }

    fun formatTime(epochMs: Long?, zoneId: ZoneId = ZoneId.systemDefault()): String {
        if (epochMs == null) return "—"
        return Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalTime().format(TIME_FORMATTER)
    }

    fun formatLastSync(epochMs: Long?, zoneId: ZoneId = ZoneId.systemDefault()): String {
        if (epochMs == null) return "Nunca sincronizado"
        return Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDateTime().format(DATE_TIME_FORMATTER)
    }

    fun formatShortDate(epochDay: Long): String =
        LocalDate.ofEpochDay(epochDay).format(SHORT_DATE_FORMATTER)

    fun formatKcal(kcal: Double?): String {
        if (kcal == null || !kcal.isFinite()) return "—"
        return "${INTEGER_FORMAT.format(kcal.coerceAtLeast(0.0).roundToInt())} kcal"
    }

    fun formatBpm(bpm: Int?): String {
        if (bpm == null) return "—"
        return "$bpm bpm"
    }
}
