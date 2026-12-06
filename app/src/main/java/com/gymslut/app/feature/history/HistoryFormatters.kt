package com.gymslut.app.feature.history

import com.gymslut.app.core.workout.ExerciseMetricsFormatter
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.model.ExerciseHistoryRow
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object HistoryFormatters {

    private val ptBrLocale: Locale = Locale.forLanguageTag("pt-BR")

    private val dateTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd/MM/yyyy • HH:mm", ptBrLocale)

    fun formatEpochMs(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        return Instant.ofEpochMilli(epochMs).atZone(zoneId).format(dateTimeFormatter)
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

    fun formatSetSummary(set: SessionSetEntity): String =
        ExerciseMetricsFormatter.formatSetSummary(set, ::formatKg)

    fun formatSetSummary(row: ExerciseHistoryRow): String =
        ExerciseMetricsFormatter.formatSetSummary(row, ::formatKg)

    fun formatKg(value: Double): String {
        return if (value % 1.0 == 0.0) {
            "${value.toLong()} kg"
        } else {
            String.format(ptBrLocale, "%.1f kg", value)
        }
    }
}
