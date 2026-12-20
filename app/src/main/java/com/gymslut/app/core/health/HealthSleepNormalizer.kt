package com.gymslut.app.core.health

import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Normaliza sessões brutas de sono (sem dependência do SDK Android) em 1 resumo por dia civil local.
 *
 * Regras:
 * - Cada sessão é atribuída ao dia civil local do término (`endEpochMs` / hora de acordar).
 * - Quando há estágios de sono efetivo (`DEEP`, `REM`, `LIGHT`, `SLEEPING`), `sleepDurationMinutes`
 *   considera a união desses intervalos (excluindo `AWAKE`, `AWAKE_IN_BED` e `OUT_OF_BED`).
 * - Quando uma sessão não traz estágios de sono efetivo, usa a duração `[startEpochMs, endEpochMs]`.
 * - Múltiplas sessões no mesmo dia são mescladas via união de intervalos para evitar dupla contagem;
 *   `sleepStartEpochMs`/`sleepEndEpochMs` preservam a sessão mais longa (noite principal).
 */
object HealthSleepNormalizer {

    private const val MS_PER_MINUTE = 60_000.0
    private const val MAX_DAY_MINUTES = 1440

    private val ASLEEP_STAGE_TYPES = setOf(
        HealthSleepStageType.DEEP,
        HealthSleepStageType.REM,
        HealthSleepStageType.LIGHT,
        HealthSleepStageType.SLEEPING
    )

    private val AWAKE_STAGE_TYPES = setOf(
        HealthSleepStageType.AWAKE,
        HealthSleepStageType.AWAKE_IN_BED
    )

    private val DETAILED_STAGE_TYPES = setOf(
        HealthSleepStageType.DEEP,
        HealthSleepStageType.REM,
        HealthSleepStageType.LIGHT,
        HealthSleepStageType.AWAKE,
        HealthSleepStageType.AWAKE_IN_BED
    )

    fun normalize(
        sessions: List<RawSleepSession>,
        zoneId: ZoneId
    ): Map<Long, NormalizedSleepDay> {
        if (sessions.isEmpty()) return emptyMap()

        val validSessions = sessions.filter { it.endEpochMs > it.startEpochMs }
        if (validSessions.isEmpty()) return emptyMap()

        return validSessions
            .groupBy { session ->
                Instant.ofEpochMilli(session.endEpochMs).atZone(zoneId).toLocalDate().toEpochDay()
            }
            .mapValues { (dateEpochDay, daySessions) ->
                normalizeDay(dateEpochDay, daySessions)
            }
    }

    private fun normalizeDay(
        dateEpochDay: Long,
        daySessions: List<RawSleepSession>
    ): NormalizedSleepDay {
        // Noite principal: sessão mais longa; em empate, a que começou antes.
        val mainSession = daySessions.minWith(
            compareByDescending<RawSleepSession> { it.endEpochMs - it.startEpochMs }
                .thenBy { it.startEpochMs }
                .thenBy { it.endEpochMs }
        )

        val asleepIntervals = mutableListOf<TimeInterval>()
        val deepIntervals = mutableListOf<TimeInterval>()
        val remIntervals = mutableListOf<TimeInterval>()
        val lightIntervals = mutableListOf<TimeInterval>()
        val awakeIntervals = mutableListOf<TimeInterval>()
        var hasAnyDetailedStage = false

        for (session in daySessions) {
            val validStages = session.stages.filter { stage ->
                stage.endEpochMs > stage.startEpochMs &&
                    stage.startEpochMs < session.endEpochMs &&
                    stage.endEpochMs > session.startEpochMs
            }.map { stage ->
                stage.copy(
                    startEpochMs = maxOf(stage.startEpochMs, session.startEpochMs),
                    endEpochMs = minOf(stage.endEpochMs, session.endEpochMs)
                )
            }

            if (validStages.any { it.type in DETAILED_STAGE_TYPES }) {
                hasAnyDetailedStage = true
            }

            val sessionAsleepStages = validStages.filter { it.type in ASLEEP_STAGE_TYPES }
            if (sessionAsleepStages.isNotEmpty()) {
                sessionAsleepStages.forEach { stage ->
                    asleepIntervals += TimeInterval(stage.startEpochMs, stage.endEpochMs)
                }
            } else {
                // Sem estágios de sono efetivo: exclui períodos explicitamente acordados/fora da cama
                val awakeOrOut = validStages
                    .filter { it.type in AWAKE_STAGE_TYPES || it.type == HealthSleepStageType.OUT_OF_BED }
                    .map { TimeInterval(it.startEpochMs, it.endEpochMs) }
                if (awakeOrOut.isEmpty()) {
                    asleepIntervals += TimeInterval(session.startEpochMs, session.endEpochMs)
                } else {
                    asleepIntervals += subtractIntervals(
                        base = TimeInterval(session.startEpochMs, session.endEpochMs),
                        excluded = mergeIntervals(awakeOrOut)
                    )
                }
            }

            validStages.forEach { stage ->
                when (stage.type) {
                    HealthSleepStageType.DEEP -> deepIntervals += TimeInterval(stage.startEpochMs, stage.endEpochMs)
                    HealthSleepStageType.REM -> remIntervals += TimeInterval(stage.startEpochMs, stage.endEpochMs)
                    HealthSleepStageType.LIGHT -> lightIntervals += TimeInterval(stage.startEpochMs, stage.endEpochMs)
                    HealthSleepStageType.AWAKE, HealthSleepStageType.AWAKE_IN_BED ->
                        awakeIntervals += TimeInterval(stage.startEpochMs, stage.endEpochMs)
                    HealthSleepStageType.SLEEPING,
                    HealthSleepStageType.OUT_OF_BED,
                    HealthSleepStageType.UNKNOWN -> Unit
                }
            }
        }

        val totalSleepMinutes = totalMinutes(asleepIntervals)
        return NormalizedSleepDay(
            dateEpochDay = dateEpochDay,
            sleepDurationMinutes = totalSleepMinutes,
            sleepStartEpochMs = mainSession.startEpochMs,
            sleepEndEpochMs = mainSession.endEpochMs,
            sleepDeepMinutes = if (hasAnyDetailedStage) totalMinutes(deepIntervals) else null,
            sleepRemMinutes = if (hasAnyDetailedStage) totalMinutes(remIntervals) else null,
            sleepLightMinutes = if (hasAnyDetailedStage) totalMinutes(lightIntervals) else null,
            sleepAwakeMinutes = if (hasAnyDetailedStage) totalMinutes(awakeIntervals) else null
        )
    }

    private data class TimeInterval(
        val startMs: Long,
        val endMs: Long
    )

    private fun mergeIntervals(intervals: List<TimeInterval>): List<TimeInterval> {
        if (intervals.isEmpty()) return emptyList()
        val sorted = intervals.sortedWith(compareBy<TimeInterval> { it.startMs }.thenBy { it.endMs })
        val merged = mutableListOf<TimeInterval>()
        var current = sorted.first()
        for (index in 1 until sorted.size) {
            val next = sorted[index]
            if (next.startMs <= current.endMs) {
                current = TimeInterval(current.startMs, maxOf(current.endMs, next.endMs))
            } else {
                merged += current
                current = next
            }
        }
        merged += current
        return merged
    }

    private fun subtractIntervals(
        base: TimeInterval,
        excluded: List<TimeInterval>
    ): List<TimeInterval> {
        if (excluded.isEmpty()) return listOf(base)
        val result = mutableListOf<TimeInterval>()
        var cursor = base.startMs
        for (cut in excluded) {
            if (cut.endMs <= cursor) continue
            if (cut.startMs >= base.endMs) break
            if (cut.startMs > cursor) {
                result += TimeInterval(cursor, minOf(cut.startMs, base.endMs))
            }
            cursor = maxOf(cursor, cut.endMs)
            if (cursor >= base.endMs) break
        }
        if (cursor < base.endMs) {
            result += TimeInterval(cursor, base.endMs)
        }
        return result
    }

    private fun totalMinutes(intervals: List<TimeInterval>): Int {
        if (intervals.isEmpty()) return 0
        val totalMs = mergeIntervals(intervals).sumOf { (it.endMs - it.startMs).coerceAtLeast(0L) }
        return (totalMs / MS_PER_MINUTE).roundToInt().coerceIn(0, MAX_DAY_MINUTES)
    }
}
