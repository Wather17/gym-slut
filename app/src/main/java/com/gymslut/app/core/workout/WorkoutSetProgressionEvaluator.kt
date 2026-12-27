package com.gymslut.app.core.workout

import com.gymslut.app.core.locale.AppLocaleHelper
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.model.ExerciseHistoryRow
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Compares completed sets in an active workout to the latest completed session and older PRs.
 */
object WorkoutSetProgressionEvaluator {
    data class SetProgression(
        val previousSummary: String?,
        val deltaLabel: String?,
        val isPr: Boolean,
        val prReasonLabel: String?
    )

    fun evaluate(
        currentSessionId: Long,
        trackingType: ExerciseTrackingType,
        currentSets: List<SessionSetEntity>,
        history: List<ExerciseHistoryRow>,
        locale: Locale = AppLocaleHelper.PT_BR
    ): Map<Long, SetProgression> {
        val eligibleHistory = history
            .asSequence()
            .filter {
                it.sessionId != currentSessionId &&
                    it.completed &&
                    it.setType == com.gymslut.app.data.local.entity.SessionSetType.WORKING &&
                    it.trackingTypeSnapshot == trackingType
            }
            .sortedWith(compareByDescending<ExerciseHistoryRow> { it.finishedAtEpochMs }.thenByDescending { it.sessionId })
            .toList()
        val latestSessionId = eligibleHistory.firstOrNull()?.sessionId
        val previousBySetNumber = eligibleHistory
            .asSequence()
            .filter { it.sessionId == latestSessionId }
            .groupBy { it.setNumber }
            .mapValues { (_, rows) -> rows.first() }

        val currentCompleted = currentSets.filter {
            it.completed && it.setType == com.gymslut.app.data.local.entity.SessionSetType.WORKING
        }
        val historicalMaxima = metricValuesForHistory(eligibleHistory, trackingType)
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, values) -> values.maxOrNull() ?: Double.NEGATIVE_INFINITY }
        val currentBestSetByMetric = currentCompleted
            .flatMap { set -> metricValuesForSets(listOf(set), trackingType).map { (metric, value) -> metric to (set to value) } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, candidates) ->
                candidates.maxWithOrNull(compareBy<Pair<SessionSetEntity, Double>> { it.second }.thenByDescending { it.first.setNumber })!!
            }

        val labels = if (AppLocaleHelper.isEnglish(locale)) metricLabelsEn else metricLabels
        return currentSets.associate { set ->
            if (set.setType == com.gymslut.app.data.local.entity.SessionSetType.WARMUP) {
                return@associate set.id to SetProgression(
                    previousSummary = null,
                    deltaLabel = null,
                    isPr = false,
                    prReasonLabel = null
                )
            }
            val previous = previousBySetNumber[set.setNumber]
            val deltas = if (set.completed) positiveDeltas(set, previous, trackingType) else emptyList()
            val prReasons = if (set.completed) {
                currentBestSetByMetric
                    .filter { (metric, best) ->
                        val (bestSet, value) = best
                        bestSet.id == set.id && value > (historicalMaxima[metric] ?: Double.NEGATIVE_INFINITY)
                    }
                    .keys
                    .mapNotNull { labels[it] }
            } else {
                emptyList()
            }
            set.id to SetProgression(
                previousSummary = previous?.let(::formatSummary),
                deltaLabel = deltas.takeIf { it.isNotEmpty() }?.joinToString(" • "),
                isPr = prReasons.isNotEmpty(),
                prReasonLabel = prReasons.distinct().takeIf { it.isNotEmpty() }?.joinToString(", ")
            )
        }
    }

    private fun positiveDeltas(
        current: SessionSetEntity,
        previous: ExerciseHistoryRow?,
        trackingType: ExerciseTrackingType
    ): List<String> {
        if (previous == null) return emptyList()
        return when (trackingType) {
            ExerciseTrackingType.WEIGHT_REPS -> buildList {
                if (current.weightKg > previous.weightKg) {
                    add("+${formatDecimal(current.weightKg - previous.weightKg)} kg")
                }
                if (current.reps > previous.reps) add("+${current.reps - previous.reps} reps")
            }
            ExerciseTrackingType.BODYWEIGHT_REPS ->
                if (current.reps > previous.reps) listOf("+${current.reps - previous.reps} reps") else emptyList()
            ExerciseTrackingType.DURATION -> {
                val currentSeconds = current.durationSeconds ?: 0
                val previousSeconds = previous.durationSeconds ?: 0
                if (currentSeconds > previousSeconds) {
                    listOf("+${ExerciseMetricsFormatter.formatIsometricDuration(currentSeconds - previousSeconds)}")
                } else {
                    emptyList()
                }
            }
            ExerciseTrackingType.CARDIO_TIME_DISTANCE -> buildList {
                val currentDistance = current.distanceKm ?: 0.0
                val previousDistance = previous.distanceKm ?: 0.0
                if (currentDistance > previousDistance) {
                    add("+${formatDecimal(currentDistance - previousDistance)} km")
                }
                val currentSeconds = current.durationSeconds ?: 0
                val previousSeconds = previous.durationSeconds ?: 0
                if (currentSeconds > previousSeconds) {
                    add("+${ExerciseMetricsFormatter.formatCardioMinutes(currentSeconds - previousSeconds)}")
                }
            }
        }
    }

    private fun metricValuesForSets(
        sets: List<SessionSetEntity>,
        trackingType: ExerciseTrackingType
    ): List<Pair<String, Double>> = sets.flatMap { set ->
        metricValues(set.weightKg, set.reps, set.durationSeconds, set.distanceKm, trackingType, set.rir)
    }

    private fun metricValuesForHistory(
        rows: List<ExerciseHistoryRow>,
        trackingType: ExerciseTrackingType
    ): List<Pair<String, Double>> = rows.flatMap { row ->
        metricValues(row.weightKg, row.reps, row.durationSeconds, row.distanceKm, trackingType, row.rir)
    }

    private fun metricValues(
        weightKg: Double,
        reps: Int,
        durationSeconds: Int?,
        distanceKm: Double?,
        trackingType: ExerciseTrackingType,
        rir: Int? = null
    ): List<Pair<String, Double>> = when (trackingType) {
        ExerciseTrackingType.WEIGHT_REPS -> buildList {
            if (weightKg > 0.0 && reps > 0) {
                add("weight" to weightKg)
                add("volume" to weightKg * reps)
                val e1rm = if (rir != null) {
                    val effectiveReps = (reps + rir).coerceIn(1, 15)
                    weightKg * (1.0 + effectiveReps / 30.0)
                } else if (reps in 1..15) {
                    weightKg * (1.0 + reps / 30.0)
                } else {
                    null
                }
                e1rm?.let { add("e1rm" to it) }
            }
        }
        ExerciseTrackingType.BODYWEIGHT_REPS ->
            if (reps > 0) listOf("reps" to reps.toDouble()) else emptyList()
        ExerciseTrackingType.DURATION ->
            durationSeconds?.takeIf { it > 0 }?.let { listOf("duration" to it.toDouble()) }.orEmpty()
        ExerciseTrackingType.CARDIO_TIME_DISTANCE -> buildList {
            distanceKm?.takeIf { it > 0.0 }?.let { add("distance" to it) }
            durationSeconds?.takeIf { it > 0 }?.let { add("duration" to it.toDouble()) }
        }
    }

    private fun formatSummary(row: ExerciseHistoryRow): String =
        ExerciseMetricsFormatter.formatSetSummary(row) { "${formatDecimal(it)} kg" }

    private fun formatDecimal(value: Double): String =
        DecimalFormat("0.##", DecimalFormatSymbols(Locale.forLanguageTag("pt-BR"))).format(value)

    private val metricLabels = mapOf(
        "weight" to "carga",
        "e1rm" to "1RM estimado",
        "volume" to "volume",
        "reps" to "repetições",
        "duration" to "duração",
        "distance" to "distância"
    )

    private val metricLabelsEn = mapOf(
        "weight" to "weight",
        "e1rm" to "estimated 1RM",
        "volume" to "volume",
        "reps" to "reps",
        "duration" to "duration",
        "distance" to "distance"
    )
}
