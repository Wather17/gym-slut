package com.gymslut.app.core.workout

import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.model.ExerciseHistoryRow
import com.gymslut.app.data.model.WorkoutExerciseDetail
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Formatação e conversão PT-BR de prescrições e métricas por [ExerciseTrackingType].
 */
object ExerciseMetricsFormatter {
    private val ptBrLocale: Locale = Locale.forLanguageTag("pt-BR")

    private fun decimalFormat(maxDecimals: Int): DecimalFormat =
        DecimalFormat("0.${"#".repeat(maxDecimals)}", DecimalFormatSymbols(ptBrLocale)).apply {
            roundingMode = RoundingMode.HALF_UP
        }

    fun formatDistanceNumber(distanceKm: Double): String {
        return decimalFormat(2).format(distanceKm)
    }

    fun formatWeightKg(weightKg: Double): String = decimalFormat(2).format(weightKg)

    fun formatDistanceKm(distanceKm: Double): String = "${formatDistanceNumber(distanceKm)} km"

    /**
     * Formata duração em segundos para `45s` ou `1m 30s` (quando >= 60s).
     */
    fun formatIsometricDuration(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        if (safe < 60) return "${safe}s"
        val mins = safe / 60
        val rem = safe % 60
        return if (rem == 0) "${mins}m" else "${mins}m ${rem}s"
    }

    /**
     * Formata duração de cardio em minutos (`20 min`, ou `1,5 min` se não for múltiplo exato de 60s).
     */
    fun formatCardioMinutes(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        if (safe % 60 == 0) {
            return "${safe / 60} min"
        }
        val minutes = safe / 60.0
        return "${decimalFormat(1).format(minutes)} min"
    }

    fun formatCardioSummary(durationSeconds: Int, distanceKm: Double?): String {
        val minText = formatCardioMinutes(durationSeconds)
        return if (distanceKm != null && distanceKm > 0.0) {
            "$minText • ${formatDistanceKm(distanceKm)}"
        } else {
            minText
        }
    }

    fun formatPrescription(detail: WorkoutExerciseDetail, includeRest: Boolean): String =
        formatPrescription(
            trackingType = detail.trackingType,
            targetSets = detail.targetSets,
            targetReps = detail.targetReps,
            targetRepsMin = detail.targetRepsMin,
            restSeconds = detail.restSeconds,
            targetDurationSeconds = detail.targetDurationSeconds,
            targetDistanceKm = detail.targetDistanceKm,
            includeRest = includeRest
        )

    fun formatPrescription(
        trackingType: ExerciseTrackingType,
        targetSets: Int,
        targetReps: Int,
        restSeconds: Int,
        targetDurationSeconds: Int?,
        targetDistanceKm: Double?,
        includeRest: Boolean,
        targetRepsMin: Int? = null
    ): String {
        val core = when (trackingType) {
            ExerciseTrackingType.WEIGHT_REPS,
            ExerciseTrackingType.BODYWEIGHT_REPS -> {
                val min = targetRepsMin?.takeIf { it in 1 until targetReps }
                if (min == null) "${targetSets}×$targetReps" else "${targetSets}×$min–$targetReps"
            }

            ExerciseTrackingType.DURATION -> {
                val secs = targetDurationSeconds ?: 45
                "${targetSets}×${formatIsometricDuration(secs)}"
            }

            ExerciseTrackingType.CARDIO_TIME_DISTANCE -> {
                val secs = targetDurationSeconds ?: 1200
                val summary = formatCardioSummary(secs, targetDistanceKm)
                if (targetSets > 1) "${targetSets}×$summary" else summary
            }
        }
        if (!includeRest) return core
        if (trackingType == ExerciseTrackingType.CARDIO_TIME_DISTANCE && restSeconds == 0) {
            return core
        }
        return "$core • ${restSeconds}s"
    }

    fun formatSetSummary(set: SessionSetEntity, formatKg: (Double) -> String): String =
        formatSetSummary(
            trackingType = set.trackingTypeSnapshot,
            weightKg = set.weightKg,
            reps = set.reps,
            durationSeconds = set.durationSeconds,
            distanceKm = set.distanceKm,
            formatKg = formatKg
        )

    fun formatSetSummary(row: ExerciseHistoryRow, formatKg: (Double) -> String): String =
        formatSetSummary(
            trackingType = row.trackingTypeSnapshot,
            weightKg = row.weightKg,
            reps = row.reps,
            durationSeconds = row.durationSeconds,
            distanceKm = row.distanceKm,
            formatKg = formatKg
        )

    fun formatSetSummary(
        trackingType: ExerciseTrackingType,
        weightKg: Double,
        reps: Int,
        durationSeconds: Int?,
        distanceKm: Double?,
        formatKg: (Double) -> String
    ): String = when (trackingType) {
        ExerciseTrackingType.WEIGHT_REPS -> "${formatKg(weightKg)} × $reps"
        ExerciseTrackingType.BODYWEIGHT_REPS -> "$reps reps (Peso Corporal)"
        ExerciseTrackingType.DURATION -> formatIsometricDuration(durationSeconds ?: 0)
        ExerciseTrackingType.CARDIO_TIME_DISTANCE -> formatCardioSummary(durationSeconds ?: 0, distanceKm)
    }

    fun secondsToMinutesInput(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        return if (safe % 60 == 0) {
            (safe / 60).toString()
        } else {
            DecimalFormat("0.#", DecimalFormatSymbols(Locale.US)).apply {
                roundingMode = RoundingMode.HALF_UP
            }.format(safe / 60.0)
        }
    }

    fun distanceToInput(distanceKm: Double?): String {
        if (distanceKm == null) return ""
        return DecimalFormat("0.##", DecimalFormatSymbols(Locale.US)).apply {
            roundingMode = RoundingMode.HALF_UP
        }.format(distanceKm)
    }

    fun parseDecimalInput(raw: String): Double? {
        val normalized = raw.trim().replace(',', '.')
        if (normalized.isEmpty()) return null
        return normalized.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    fun parseMinutesToSeconds(raw: String): Int? {
        val mins = parseDecimalInput(raw) ?: return null
        if (mins <= 0.0) return null
        return (mins * 60.0).roundToInt().coerceAtLeast(1)
    }
}
