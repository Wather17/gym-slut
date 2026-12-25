package com.gymslut.app.feature.history

import com.gymslut.app.core.locale.AppLocaleHelper
import com.gymslut.app.core.workout.ExerciseMetricsFormatter
import com.gymslut.app.core.workout.ExerciseHistoryMetric
import com.gymslut.app.core.workout.ExercisePrRecord
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.model.ExerciseHistoryRow
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object HistoryFormatters {

    private val ptBrLocale: Locale = AppLocaleHelper.PT_BR

    private fun resolveLocale(locale: Locale): Locale =
        if (AppLocaleHelper.isEnglish(locale)) AppLocaleHelper.EN else ptBrLocale

    private fun dateTimeFormatter(locale: Locale): DateTimeFormatter =
        if (AppLocaleHelper.isEnglish(locale)) {
            DateTimeFormatter.ofPattern("MM/dd/yyyy • HH:mm", AppLocaleHelper.EN)
        } else {
            DateTimeFormatter.ofPattern("dd/MM/yyyy • HH:mm", ptBrLocale)
        }

    fun formatEpochMs(
        epochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = ptBrLocale
    ): String {
        return Instant.ofEpochMilli(epochMs).atZone(zoneId).format(dateTimeFormatter(locale))
    }

    fun formatDuration(startedAtEpochMs: Long, finishedAtEpochMs: Long): String {
        val totalMinutes = ((finishedAtEpochMs - startedAtEpochMs).coerceAtLeast(0L) / 60_000L).toInt()
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours > 0 -> "${hours}h ${minutes}min"
            totalMinutes > 0 -> "${totalMinutes} min"
            else -> "< 1 min"
        }
    }

    fun calculateTotalVolumeKg(sets: List<SessionSetEntity>): Double {
        return sets
            .filter { it.completed && it.trackingTypeSnapshot == ExerciseTrackingType.WEIGHT_REPS }
            .sumOf { it.weightKg * it.reps }
    }

    fun hasWeightedSets(sets: List<SessionSetEntity>): Boolean {
        return sets.any { it.completed && it.trackingTypeSnapshot == ExerciseTrackingType.WEIGHT_REPS }
    }

    fun formatCardioSessionSummary(sets: List<SessionSetEntity>): String? {
        val cardioSets = sets.filter {
            it.completed && it.trackingTypeSnapshot == ExerciseTrackingType.CARDIO_TIME_DISTANCE
        }
        if (cardioSets.isEmpty()) return null
        val totalSeconds = cardioSets.sumOf { it.durationSeconds ?: 0 }
        val totalDistance = cardioSets.sumOf { it.distanceKm ?: 0.0 }
        return ExerciseMetricsFormatter.formatCardioSummary(
            durationSeconds = totalSeconds,
            distanceKm = totalDistance.takeIf { it > 0.0 }
        )
    }

    fun formatSetSummary(set: SessionSetEntity, locale: Locale = ptBrLocale): String =
        ExerciseMetricsFormatter.formatSetSummary(set) { formatKg(it, locale) }

    fun formatSetSummary(row: ExerciseHistoryRow, locale: Locale = ptBrLocale): String =
        ExerciseMetricsFormatter.formatSetSummary(row) { formatKg(it, locale) }

    fun formatExerciseSessionSummary(
        rows: List<ExerciseHistoryRow>,
        locale: Locale = ptBrLocale
    ): String? {
        val completed = rows.filter { it.completed }
        val type = completed.firstOrNull()?.trackingTypeSnapshot ?: return null
        return when (type) {
            ExerciseTrackingType.WEIGHT_REPS -> {
                val volume = completed
                    .filter { it.reps > 0 && it.weightKg.isFinite() && it.weightKg >= 0.0 }
                    .sumOf { it.weightKg * it.reps }
                "Volume ${formatKg(volume, locale)}"
            }
            ExerciseTrackingType.BODYWEIGHT_REPS -> {
                val reps = completed.sumOf { it.reps.coerceAtLeast(0) }
                "Total $reps reps"
            }
            ExerciseTrackingType.DURATION -> {
                val seconds = completed.sumOf { it.durationSeconds?.coerceAtLeast(0) ?: 0 }
                "Total ${ExerciseMetricsFormatter.formatIsometricDuration(seconds)}"
            }
            ExerciseTrackingType.CARDIO_TIME_DISTANCE -> {
                val seconds = completed.sumOf { it.durationSeconds?.coerceAtLeast(0) ?: 0 }
                val distance = completed.sumOf { it.distanceKm?.takeIf(Double::isFinite)?.coerceAtLeast(0.0) ?: 0.0 }
                ExerciseMetricsFormatter.formatCardioSummary(
                    durationSeconds = seconds,
                    distanceKm = distance.takeIf { it > 0.0 }
                )
            }
        }
    }

    fun formatPrValue(record: ExercisePrRecord, locale: Locale = ptBrLocale): String = when (record.metric) {
        ExerciseHistoryMetric.MAX_LOAD,
        ExerciseHistoryMetric.ESTIMATED_ONE_REP_MAX -> formatKg(record.value, locale)
        ExerciseHistoryMetric.MAX_SET_VOLUME,
        ExerciseHistoryMetric.SESSION_VOLUME -> formatKg(record.value, locale)
        ExerciseHistoryMetric.MAX_REPS,
        ExerciseHistoryMetric.TOTAL_REPS -> "${record.value.toInt()} reps"
        ExerciseHistoryMetric.MAX_DURATION,
        ExerciseHistoryMetric.TOTAL_DURATION ->
            ExerciseMetricsFormatter.formatIsometricDuration(record.value.toInt())
        ExerciseHistoryMetric.MAX_DISTANCE,
        ExerciseHistoryMetric.SESSION_DISTANCE ->
            ExerciseMetricsFormatter.formatDistanceKm(record.value)
        ExerciseHistoryMetric.FASTEST_PACE ->
            String.format(resolveLocale(locale), "%.2f min/km", record.value)
    }

    fun formatKg(value: Double): String = formatKg(value, ptBrLocale)

    fun formatKg(value: Double, locale: Locale): String {
        val normalized = if (value == 0.0) 0.0 else value
        val isWhole = normalized % 1.0 == 0.0
        val formatter = NumberFormat.getNumberInstance(resolveLocale(locale)).apply {
            isGroupingUsed = true
            minimumFractionDigits = if (isWhole) 0 else 1
            maximumFractionDigits = if (isWhole) 0 else 1
        }
        return "${formatter.format(normalized)} kg"
    }
}
