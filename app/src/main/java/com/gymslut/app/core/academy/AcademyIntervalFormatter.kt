package com.gymslut.app.core.academy

import com.gymslut.app.core.academy.fsrs.FsrsIntervalPrediction
import com.gymslut.app.core.locale.AppLocaleHelper
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Formatador puro (PT-BR e EN) para intervalos previstos pelo FSRS-6 e métricas percentuais da Academy.
 */
object AcademyIntervalFormatter {

    private const val MILLIS_PER_MINUTE: Long = 60_000L
    private const val MILLIS_PER_HOUR: Long = 3_600_000L
    private const val MILLIS_PER_DAY: Long = 86_400_000L
    private val PT_BR_LOCALE: Locale = Locale.forLanguageTag("pt-BR")

    fun formatPrediction(
        prediction: FsrsIntervalPrediction,
        locale: Locale = PT_BR_LOCALE
    ): String = formatDurationMillis(prediction.scheduledMillis, locale)

    fun formatDurationMillis(
        durationMillis: Long,
        locale: Locale = PT_BR_LOCALE
    ): String {
        val en = AppLocaleHelper.isEnglish(locale)
        val safeMs = durationMillis.coerceAtLeast(0L)
        return when {
            safeMs < MILLIS_PER_MINUTE -> "< 1 min"
            safeMs < MILLIS_PER_HOUR -> {
                val minutes = (safeMs.toDouble() / MILLIS_PER_MINUTE).roundToInt().coerceAtLeast(1)
                if (minutes >= 60) "1 h" else "$minutes min"
            }

            safeMs < MILLIS_PER_DAY -> {
                val hours = (safeMs.toDouble() / MILLIS_PER_HOUR).roundToInt().coerceAtLeast(1)
                if (hours >= 24) if (en) "1 day" else "1 dia" else "$hours h"
            }

            else -> {
                val days = (safeMs.toDouble() / MILLIS_PER_DAY).roundToInt().coerceAtLeast(1)
                formatDays(days, locale)
            }
        }
    }

    fun formatDays(
        days: Int,
        locale: Locale = PT_BR_LOCALE
    ): String {
        val en = AppLocaleHelper.isEnglish(locale)
        val safeDays = days.coerceAtLeast(1)
        return when {
            safeDays == 1 -> if (en) "1 day" else "1 dia"
            safeDays < 30 -> if (en) "$safeDays days" else "$safeDays dias"
            safeDays < 365 -> {
                val months = (safeDays / 30.0).roundToInt().coerceAtLeast(1)
                when {
                    months >= 12 -> if (en) "1 year" else "1 ano"
                    months == 1 -> if (en) "1 month" else "1 mês"
                    else -> if (en) "$months months" else "$months meses"
                }
            }

            else -> {
                val years = safeDays / 365.0
                val roundedTenths = (years * 10.0).roundToInt() / 10.0
                if (roundedTenths == roundedTenths.toInt().toDouble()) {
                    val wholeYears = roundedTenths.toInt()
                    if (wholeYears == 1) {
                        if (en) "1 year" else "1 ano"
                    } else {
                        if (en) "$wholeYears years" else "$wholeYears anos"
                    }
                } else {
                    if (en) {
                        String.format(Locale.US, "%.1f years", roundedTenths)
                    } else {
                        String.format(PT_BR_LOCALE, "%.1f anos", roundedTenths)
                    }
                }
            }
        }
    }

    fun formatPercentage(fraction: Double): String {
        val clamped = fraction.coerceIn(0.0, 1.0)
        return "${(clamped * 100.0).roundToInt()}%"
    }
}
