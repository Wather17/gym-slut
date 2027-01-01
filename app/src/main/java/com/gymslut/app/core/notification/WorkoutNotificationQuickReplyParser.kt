package com.gymslut.app.core.notification

import com.gymslut.app.core.locale.AppLocaleHelper
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import java.util.Locale

data class WorkoutSetMetrics(
    val weightKg: Double? = null,
    val reps: Int? = null,
    val durationSeconds: Int? = null,
    val distanceKm: Double? = null
)

sealed interface WorkoutQuickReplyResult {
    data class Valid(val metrics: WorkoutSetMetrics) : WorkoutQuickReplyResult
    data class Invalid(val message: String) : WorkoutQuickReplyResult
}

/** Parser puro para as respostas rápidas da notificação de treino. */
object WorkoutNotificationQuickReplyParser {
    private const val DECIMAL = "\\d+(?:[.,]\\d+)?"

    fun parse(
        trackingType: ExerciseTrackingType,
        raw: String?,
        locale: Locale = AppLocaleHelper.PT_BR
    ): WorkoutQuickReplyResult {
        val input = raw?.trim().orEmpty()
        if (input.isEmpty()) return invalid(trackingType, locale)
        return when (trackingType) {
            ExerciseTrackingType.WEIGHT_REPS -> parseWeightReps(input, locale)
            ExerciseTrackingType.BODYWEIGHT_REPS -> parseBodyweight(input, locale)
            ExerciseTrackingType.DURATION -> parseDuration(input, locale)
            ExerciseTrackingType.CARDIO_TIME_DISTANCE -> parseCardio(input, locale)
        }
    }

    private fun parseWeightReps(input: String, locale: Locale): WorkoutQuickReplyResult {
        val pair = Regex("^($DECIMAL)\\s*(?:x|\\*)\\s*(\\d+)$", RegexOption.IGNORE_CASE)
            .matchEntire(input)
            ?: Regex("^($DECIMAL)\\s+(\\d+)$").matchEntire(input)
        if (pair != null) {
            val weight = parseBoundedDecimal(pair.groupValues[1], 10_000.0) ?: return invalid(ExerciseTrackingType.WEIGHT_REPS, locale)
            val reps = pair.groupValues[2].toIntOrNull() ?: return invalid(ExerciseTrackingType.WEIGHT_REPS, locale)
            return WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(weightKg = weight, reps = reps))
        }

        val weightOnly = Regex("^($DECIMAL)\\s*(kg)?$", RegexOption.IGNORE_CASE).matchEntire(input)
        if (weightOnly != null) {
            val number = weightOnly.groupValues[1]
            if (weightOnly.groupValues[2].isNotEmpty() || number.contains('.') || number.contains(',')) {
                val weight = parseBoundedDecimal(number, 10_000.0)
                    ?: return invalid(ExerciseTrackingType.WEIGHT_REPS, locale)
                return WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(weightKg = weight))
            }
            val reps = number.toIntOrNull() ?: return invalid(ExerciseTrackingType.WEIGHT_REPS, locale)
            return WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(reps = reps))
        }
        return invalid(ExerciseTrackingType.WEIGHT_REPS, locale)
    }

    private fun parseBodyweight(input: String, locale: Locale): WorkoutQuickReplyResult {
        val match = Regex("^(\\d+)\\s*(?:reps?)?$", RegexOption.IGNORE_CASE).matchEntire(input)
            ?: return invalid(ExerciseTrackingType.BODYWEIGHT_REPS, locale)
        val reps = match.groupValues[1].toIntOrNull() ?: return invalid(ExerciseTrackingType.BODYWEIGHT_REPS, locale)
        return WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(reps = reps))
    }

    private fun parseDuration(input: String, locale: Locale): WorkoutQuickReplyResult {
        val seconds = when {
            Regex("^\\d+$").matches(input) -> input.toIntOrNull()
            Regex("^\\d{1,5}:\\d{1,2}$").matches(input) -> {
                val (minutesText, secondsText) = input.split(':')
                val minutes = minutesText.toLongOrNull()
                val remainder = secondsText.toLongOrNull()
                if (minutes == null || remainder == null || remainder >= 60) null
                else (minutes * 60 + remainder).takeIf { it <= 86_400 }?.toInt()
            }
            else -> parseDurationUnits(input)
        } ?: return invalid(ExerciseTrackingType.DURATION, locale)
        if (seconds !in 0..86_400) return invalid(ExerciseTrackingType.DURATION, locale)
        return WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(durationSeconds = seconds))
    }

    private fun parseDurationUnits(input: String): Int? {
        val match = Regex("^(?:(\\d+)\\s*m)?\\s*(?:(\\d+)\\s*s)?$", RegexOption.IGNORE_CASE)
            .matchEntire(input) ?: return null
        val minutesText = match.groupValues[1]
        val secondsText = match.groupValues[2]
        if (minutesText.isEmpty() && secondsText.isEmpty()) return null
        val minutes = if (minutesText.isEmpty()) 0L else minutesText.toLongOrNull() ?: return null
        val seconds = if (secondsText.isEmpty()) 0L else secondsText.toLongOrNull() ?: return null
        if (minutesText.isNotEmpty() && secondsText.isNotEmpty() && seconds >= 60) return null
        if (minutes > 1_440) return null
        return (minutes * 60 + seconds).takeIf { it <= 86_400 }?.toInt()
    }

    private fun parseCardio(input: String, locale: Locale): WorkoutQuickReplyResult {
        val distanceOnly = Regex("^($DECIMAL)\\s*km$", RegexOption.IGNORE_CASE).matchEntire(input)
        if (distanceOnly != null) {
            val distance = parseBoundedDecimal(distanceOnly.groupValues[1], 1_000.0)
                ?: return invalid(ExerciseTrackingType.CARDIO_TIME_DISTANCE, locale)
            return WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(distanceKm = distance))
        }

        val pair = Regex("^($DECIMAL)(?:\\s*(?:min|m))?(?:\\s+|/)($DECIMAL)\\s*(?:km)?$", RegexOption.IGNORE_CASE)
            .matchEntire(input)
        if (pair != null) {
            val minutes = parseBoundedDecimal(pair.groupValues[1], 1_440.0)
                ?: return invalid(ExerciseTrackingType.CARDIO_TIME_DISTANCE, locale)
            val distance = parseBoundedDecimal(pair.groupValues[2], 1_000.0)
                ?: return invalid(ExerciseTrackingType.CARDIO_TIME_DISTANCE, locale)
            val duration = kotlin.math.round(minutes * 60.0).toInt()
            if (duration !in 0..86_400) return invalid(ExerciseTrackingType.CARDIO_TIME_DISTANCE, locale)
            return WorkoutQuickReplyResult.Valid(
                WorkoutSetMetrics(durationSeconds = duration, distanceKm = distance)
            )
        }

        val minutesOnly = Regex("^($DECIMAL)\\s*(?:min|m)?$", RegexOption.IGNORE_CASE).matchEntire(input)
            ?: return invalid(ExerciseTrackingType.CARDIO_TIME_DISTANCE, locale)
        val minutes = parseBoundedDecimal(minutesOnly.groupValues[1], 1_440.0)
            ?: return invalid(ExerciseTrackingType.CARDIO_TIME_DISTANCE, locale)
        val duration = kotlin.math.round(minutes * 60.0).toInt()
        if (duration !in 0..86_400) return invalid(ExerciseTrackingType.CARDIO_TIME_DISTANCE, locale)
        return WorkoutQuickReplyResult.Valid(WorkoutSetMetrics(durationSeconds = duration))
    }

    private fun parseBoundedDecimal(raw: String, max: Double): Double? {
        val value = raw.replace(',', '.').toDoubleOrNull() ?: return null
        return value.takeIf { it.isFinite() && it in 0.0..max }
    }

    private fun invalid(type: ExerciseTrackingType, locale: Locale): WorkoutQuickReplyResult.Invalid {
        val en = AppLocaleHelper.isEnglish(locale)
        val example = when (type) {
            ExerciseTrackingType.WEIGHT_REPS -> "80x10"
            ExerciseTrackingType.BODYWEIGHT_REPS -> "12"
            ExerciseTrackingType.DURATION -> if (en) "45s or 1m30s" else "45s ou 1m30s"
            ExerciseTrackingType.CARDIO_TIME_DISTANCE -> if (en) "20 or 20 3.5" else "20 ou 20 3,5"
        }
        return WorkoutQuickReplyResult.Invalid(
            if (en) "Invalid format — e.g. $example" else "Formato inválido — ex: $example" // i18n-ignore: JVM test fallback default locale
        )
    }
}
