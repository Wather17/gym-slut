package com.gymslut.app.core.workout

import com.gymslut.app.core.locale.AppLocaleHelper
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.model.ExerciseHistoryRow
import java.util.Locale

enum class ExerciseHistoryMetric(
    val label: String,
    val unit: String,
    val higherIsBetter: Boolean = true,
    val isChartMetric: Boolean = false
) {
    MAX_LOAD("Carga máx.", "kg", isChartMetric = true),
    ESTIMATED_ONE_REP_MAX("e1RM", "kg", isChartMetric = true),
    MAX_SET_VOLUME("Maior volume em uma série", "kg"),
    SESSION_VOLUME("Volume da sessão", "kg", isChartMetric = true),
    MAX_REPS("Reps máx.", "reps", isChartMetric = true),
    TOTAL_REPS("Reps totais", "reps", isChartMetric = true),
    MAX_DURATION("Duração máx.", "seconds", isChartMetric = true),
    TOTAL_DURATION("Duração total", "seconds", isChartMetric = true),
    MAX_DISTANCE("Distância máx.", "km"),
    SESSION_DISTANCE("Distância", "km", isChartMetric = true),
    FASTEST_PACE("Melhor ritmo", "min/km", higherIsBetter = false);

    fun localizedLabel(locale: Locale = AppLocaleHelper.PT_BR): String =
        if (!AppLocaleHelper.isEnglish(locale)) label else when (this) {
            MAX_LOAD -> "Max weight"
            ESTIMATED_ONE_REP_MAX -> "e1RM"
            MAX_SET_VOLUME -> "Highest set volume"
            SESSION_VOLUME -> "Session volume"
            MAX_REPS -> "Max reps"
            TOTAL_REPS -> "Total reps"
            MAX_DURATION -> "Max duration"
            TOTAL_DURATION -> "Total duration"
            MAX_DISTANCE -> "Max distance"
            SESSION_DISTANCE -> "Distance"
            FASTEST_PACE -> "Best pace"
        }
}

data class ExercisePrRecord(
    val metric: ExerciseHistoryMetric,
    val value: Double,
    val sessionId: Long,
    val achievedAtEpochMs: Long
)

data class ExerciseProgressPoint(
    val sessionId: Long,
    val dateEpochMs: Long,
    val value: Double
)

data class ExercisePrAnalysis(
    val trackingType: ExerciseTrackingType?,
    val records: List<ExercisePrRecord>,
    val chartMetrics: List<ExerciseHistoryMetric>,
    val pointsByMetric: Map<ExerciseHistoryMetric, List<ExerciseProgressPoint>>,
    val personalRecordSessionIds: Set<Long>,
    val personalRecordCountBySessionId: Map<Long, Int>
) {
    fun pointsFor(metric: ExerciseHistoryMetric): List<ExerciseProgressPoint> =
        pointsByMetric[metric].orEmpty()

    fun recordFor(metric: ExerciseHistoryMetric): ExercisePrRecord? =
        records.firstOrNull { it.metric == metric }
}

/**
 * Calculates personal records and per-session progress from completed historical set snapshots.
 *
 * Inputs are sorted chronologically before processing, so DAO ordering does not affect PR results.
 * When an exercise's tracking mode changed, records are evaluated independently per snapshot mode;
 * the visible chart/record cards follow the most recently used mode.
 */
object ExercisePrCalculator {
    private data class Session(
        val id: Long,
        val startedAtEpochMs: Long,
        val finishedAtEpochMs: Long,
        val trackingType: ExerciseTrackingType,
        val rows: List<ExerciseHistoryRow>
    )

    fun calculate(rows: List<ExerciseHistoryRow>): ExercisePrAnalysis {
        val sessions = rows
            .asSequence()
            .filter {
                it.completed && it.setType == com.gymslut.app.data.local.entity.SessionSetType.WORKING
            }
            .groupBy { it.trackingTypeSnapshot to it.sessionId }
            .values
            .map { sessionRows ->
                val head = sessionRows.first()
                Session(
                    id = head.sessionId,
                    startedAtEpochMs = head.startedAtEpochMs,
                    finishedAtEpochMs = head.finishedAtEpochMs,
                    trackingType = head.trackingTypeSnapshot,
                    rows = sessionRows
                )
            }
            .sortedWith(compareBy<Session>({ it.startedAtEpochMs }, { it.id }))

        val latestType = sessions.lastOrNull()?.trackingType
        if (sessions.isEmpty() || latestType == null) {
            return ExercisePrAnalysis(
                trackingType = null,
                records = emptyList(),
                chartMetrics = emptyList(),
                pointsByMetric = emptyMap(),
                personalRecordSessionIds = emptySet(),
                personalRecordCountBySessionId = emptyMap()
            )
        }

        val latestModeMetrics = chartMetricsFor(latestType)
        val records = mutableMapOf<ExerciseHistoryMetric, ExercisePrRecord>()
        val prSessionIds = mutableSetOf<Long>()
        val prCountBySession = mutableMapOf<Long, Int>()
        val allPoints = mutableMapOf<ExerciseHistoryMetric, MutableList<ExerciseProgressPoint>>()

        sessions.forEach { session ->
            val metrics = calculateSessionMetrics(session)
            metrics.forEach { (metric, value) ->
                if (session.trackingType == latestType && metric.isChartMetric) {
                    allPoints.getOrPut(metric, ::mutableListOf).add(
                        ExerciseProgressPoint(session.id, session.startedAtEpochMs, value)
                    )
                }
                if (metric in personalRecordMetricsFor(session.trackingType)) {
                    val previous = records[metric]
                    if (previous == null || metric.isImprovement(value, previous.value)) {
                        records[metric] = ExercisePrRecord(
                            metric = metric,
                            value = value,
                            sessionId = session.id,
                            achievedAtEpochMs = session.startedAtEpochMs
                        )
                        prSessionIds += session.id
                        prCountBySession[session.id] = prCountBySession.getOrDefault(session.id, 0) + 1
                    }
                }
            }
        }

        return ExercisePrAnalysis(
            trackingType = latestType,
            records = records.values
                .filter { it.metric in personalRecordMetricsFor(latestType) }
                .sortedBy { personalRecordMetricsFor(latestType).indexOf(it.metric) },
            chartMetrics = latestModeMetrics,
            pointsByMetric = latestModeMetrics.associateWith { metric ->
                allPoints[metric].orEmpty().toList()
            },
            personalRecordSessionIds = prSessionIds,
            personalRecordCountBySessionId = prCountBySession
        )
    }

    private fun calculateSessionMetrics(session: Session): Map<ExerciseHistoryMetric, Double> {
        val validRows = session.rows.filter { row ->
            when (session.trackingType) {
                ExerciseTrackingType.WEIGHT_REPS -> row.reps > 0 && row.weightKg.isFinite() && row.weightKg >= 0.0
                ExerciseTrackingType.BODYWEIGHT_REPS -> row.reps > 0
                ExerciseTrackingType.DURATION -> (row.durationSeconds ?: 0) > 0
                ExerciseTrackingType.CARDIO_TIME_DISTANCE ->
                    (row.durationSeconds ?: 0) > 0 || (row.distanceKm ?: 0.0) > 0.0
            }
        }
        if (validRows.isEmpty()) return emptyMap()

        return when (session.trackingType) {
            ExerciseTrackingType.WEIGHT_REPS -> buildMap {
                put(ExerciseHistoryMetric.MAX_LOAD, validRows.maxOf { it.weightKg })
                put(ExerciseHistoryMetric.MAX_SET_VOLUME, validRows.maxOf { it.weightKg * it.reps })
                put(ExerciseHistoryMetric.SESSION_VOLUME, validRows.sumOf { it.weightKg * it.reps })
                validRows
                    .mapNotNull { row ->
                        if (row.rir != null) {
                            val effectiveReps = (row.reps + row.rir).coerceIn(1, 15)
                            row.weightKg * (1.0 + effectiveReps / 30.0)
                        } else if (row.reps in 1..15) {
                            row.weightKg * (1.0 + row.reps / 30.0)
                        } else {
                            null
                        }
                    }
                    .maxOrNull()
                    ?.let { put(ExerciseHistoryMetric.ESTIMATED_ONE_REP_MAX, it) }
            }
            ExerciseTrackingType.BODYWEIGHT_REPS -> buildMap {
                put(ExerciseHistoryMetric.MAX_REPS, validRows.maxOf { it.reps }.toDouble())
                put(ExerciseHistoryMetric.TOTAL_REPS, validRows.sumOf { it.reps }.toDouble())
            }
            ExerciseTrackingType.DURATION -> buildMap {
                val durations = validRows.mapNotNull { it.durationSeconds?.takeIf { seconds -> seconds > 0 } }
                durations.maxOrNull()?.let { put(ExerciseHistoryMetric.MAX_DURATION, it.toDouble()) }
                durations.sum().takeIf { it > 0 }?.let {
                    put(ExerciseHistoryMetric.TOTAL_DURATION, it.toDouble())
                }
            }
            ExerciseTrackingType.CARDIO_TIME_DISTANCE -> buildMap {
                val durations = validRows.mapNotNull { it.durationSeconds?.takeIf { seconds -> seconds > 0 } }
                val distances = validRows.mapNotNull { it.distanceKm?.takeIf { km -> km.isFinite() && km > 0.0 } }
                durations.maxOrNull()?.let { put(ExerciseHistoryMetric.MAX_DURATION, it.toDouble()) }
                durations.sum().takeIf { it > 0 }?.let {
                    put(ExerciseHistoryMetric.TOTAL_DURATION, it.toDouble())
                }
                distances.maxOrNull()?.let { put(ExerciseHistoryMetric.MAX_DISTANCE, it) }
                distances.sum().takeIf { it > 0.0 }?.let { put(ExerciseHistoryMetric.SESSION_DISTANCE, it) }
                validRows
                    .mapNotNull { row ->
                        val seconds = row.durationSeconds?.takeIf { it > 0 } ?: return@mapNotNull null
                        val distance = row.distanceKm?.takeIf { it.isFinite() && it > 0.0 }
                            ?: return@mapNotNull null
                        seconds / 60.0 / distance
                    }
                    .minOrNull()
                    ?.let { put(ExerciseHistoryMetric.FASTEST_PACE, it) }
            }
        }
    }

    private fun chartMetricsFor(trackingType: ExerciseTrackingType): List<ExerciseHistoryMetric> =
        metricsFor(trackingType).filter { it.isChartMetric }

    private fun metricsFor(trackingType: ExerciseTrackingType): List<ExerciseHistoryMetric> =
        when (trackingType) {
            ExerciseTrackingType.WEIGHT_REPS -> listOf(
                ExerciseHistoryMetric.MAX_LOAD,
                ExerciseHistoryMetric.ESTIMATED_ONE_REP_MAX,
                ExerciseHistoryMetric.MAX_SET_VOLUME,
                ExerciseHistoryMetric.SESSION_VOLUME
            )
            ExerciseTrackingType.BODYWEIGHT_REPS -> listOf(
                ExerciseHistoryMetric.MAX_REPS,
                ExerciseHistoryMetric.TOTAL_REPS
            )
            ExerciseTrackingType.DURATION -> listOf(
                ExerciseHistoryMetric.MAX_DURATION,
                ExerciseHistoryMetric.TOTAL_DURATION
            )
            ExerciseTrackingType.CARDIO_TIME_DISTANCE -> listOf(
                ExerciseHistoryMetric.SESSION_DISTANCE,
                ExerciseHistoryMetric.TOTAL_DURATION
            )
        }

    private fun personalRecordMetricsFor(trackingType: ExerciseTrackingType): List<ExerciseHistoryMetric> =
        when (trackingType) {
            ExerciseTrackingType.WEIGHT_REPS -> listOf(
                ExerciseHistoryMetric.MAX_LOAD,
                ExerciseHistoryMetric.ESTIMATED_ONE_REP_MAX,
                ExerciseHistoryMetric.MAX_SET_VOLUME,
                ExerciseHistoryMetric.SESSION_VOLUME
            )
            ExerciseTrackingType.BODYWEIGHT_REPS -> listOf(
                ExerciseHistoryMetric.MAX_REPS,
                ExerciseHistoryMetric.TOTAL_REPS
            )
            ExerciseTrackingType.DURATION -> listOf(
                ExerciseHistoryMetric.MAX_DURATION,
                ExerciseHistoryMetric.TOTAL_DURATION
            )
            ExerciseTrackingType.CARDIO_TIME_DISTANCE -> listOf(
                ExerciseHistoryMetric.MAX_DISTANCE,
                ExerciseHistoryMetric.MAX_DURATION,
                ExerciseHistoryMetric.FASTEST_PACE
            )
        }

    private fun ExerciseHistoryMetric.isImprovement(candidate: Double, previous: Double): Boolean =
        if (higherIsBetter) candidate > previous else candidate < previous
}
