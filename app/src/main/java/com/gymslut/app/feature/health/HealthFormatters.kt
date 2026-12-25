package com.gymslut.app.feature.health

import com.gymslut.app.core.locale.AppLocaleHelper
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Formatadores determinísticos para métricas de Saúde (Sono, Passos e Hidratação).
 */
object HealthFormatters {
    private val PT_BR: Locale = AppLocaleHelper.PT_BR
    private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", PT_BR)

    private fun resolveLocale(locale: Locale): Locale =
        if (AppLocaleHelper.isEnglish(locale)) AppLocaleHelper.EN else PT_BR

    private fun integerFormat(locale: Locale): NumberFormat =
        NumberFormat.getIntegerInstance(resolveLocale(locale))

    private fun dateTimeFormatter(locale: Locale): DateTimeFormatter =
        if (AppLocaleHelper.isEnglish(locale)) {
            DateTimeFormatter.ofPattern("MM/dd HH:mm", AppLocaleHelper.EN)
        } else {
            DateTimeFormatter.ofPattern("dd/MM HH:mm", PT_BR)
        }

    private fun shortDateFormatter(locale: Locale): DateTimeFormatter =
        if (AppLocaleHelper.isEnglish(locale)) {
            DateTimeFormatter.ofPattern("MM/dd", AppLocaleHelper.EN)
        } else {
            DateTimeFormatter.ofPattern("dd/MM", PT_BR)
        }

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

    fun formatSteps(steps: Int?, locale: Locale = PT_BR): String {
        if (steps == null) return "—"
        return integerFormat(locale).format(steps.coerceAtLeast(0))
    }

    fun formatHydrationLiters(ml: Int?, locale: Locale = PT_BR): String {
        if (ml == null) return "—"
        val liters = ml.coerceAtLeast(0) / 1000.0
        return String.format(resolveLocale(locale), "%.1f L", liters)
    }

    fun formatHydrationLiters(ml: Double?, locale: Locale = PT_BR): String {
        if (ml == null || !ml.isFinite()) return "—"
        return String.format(resolveLocale(locale), "%.1f L", ml.coerceAtLeast(0.0) / 1000.0)
    }

    fun formatHydrationMl(ml: Int?, locale: Locale = PT_BR): String {
        if (ml == null) return "—"
        return "${integerFormat(locale).format(ml.coerceAtLeast(0))} mL"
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

    fun formatSignedKg(value: Double?, locale: Locale = PT_BR): String {
        if (value == null || !value.isFinite()) return "—"
        val sign = if (value > 0.005) "+" else if (value < -0.005) "-" else ""
        return sign + String.format(resolveLocale(locale), "%.2f kg", abs(value))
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

    fun formatLastSync(
        epochMs: Long?,
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = PT_BR
    ): String {
        if (epochMs == null) {
            return if (AppLocaleHelper.isEnglish(locale)) "Never synced" else "Nunca sincronizado"
        }
        return Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDateTime()
            .format(dateTimeFormatter(locale))
    }

    fun formatShortDate(epochDay: Long, locale: Locale = PT_BR): String =
        LocalDate.ofEpochDay(epochDay).format(shortDateFormatter(locale))

    fun formatKcal(kcal: Double?, locale: Locale = PT_BR): String {
        if (kcal == null || !kcal.isFinite()) return "—"
        return "${integerFormat(locale).format(kcal.coerceAtLeast(0.0).roundToInt())} kcal"
    }

    fun formatBpm(bpm: Int?): String {
        if (bpm == null) return "—"
        return "$bpm bpm"
    }
}
