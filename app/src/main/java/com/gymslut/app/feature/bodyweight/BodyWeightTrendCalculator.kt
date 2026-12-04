package com.gymslut.app.feature.bodyweight

import com.gymslut.app.data.local.entity.BodyWeightEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DailyMeasurementPoint(
    val date: LocalDate,
    val entryId: Long,
    val value: Double,
    val measuredAtEpochMs: Long,
    val movingAverage: Double?,
    val windowValidDaysCount: Int
)

data class MeasurementTrendAnalysis<T>(
    val visibleEntries: List<T> = emptyList(),
    val representativeEntryIds: Set<Long> = emptySet(),
    val dayEntryCounts: Map<LocalDate, Int> = emptyMap(),
    val dailyPoints: List<DailyMeasurementPoint> = emptyList(),
    val latestDailyPoint: DailyMeasurementPoint? = null,
    val previousDailyPoint: DailyMeasurementPoint? = null,
    val deltaFromPreviousDay: Double? = null,
    val deltaFromStart: Double? = null
)

data class BodyWeightDailyPoint(
    val date: LocalDate,
    val entryId: Long,
    val weightKg: Double,
    val measuredAtEpochMs: Long,
    val movingAverageKg: Double?,
    val windowValidDaysCount: Int
)

data class BodyWeightTrendAnalysis(
    val visibleEntries: List<BodyWeightEntity> = emptyList(),
    val representativeEntryIds: Set<Long> = emptySet(),
    val dayEntryCounts: Map<LocalDate, Int> = emptyMap(),
    val dailyPoints: List<BodyWeightDailyPoint> = emptyList(),
    val latestDailyPoint: BodyWeightDailyPoint? = null,
    val previousDailyPoint: BodyWeightDailyPoint? = null,
    val deltaFromPreviousDayKg: Double? = null
)

/**
 * Calculador puro da série diária (1ª medição cronológica do dia) e média móvel de 7 dias.
 *
 * Regras:
 * - Considera apenas registros cuja data local seja <= [referenceDate].
 * - Todas as medições válidas permanecem em [visibleEntries], ordenadas da mais recente para a mais antiga.
 * - Apenas a primeira medição cronológica de cada dia representa o dia na série diária.
 * - Para cada dia D, a média móvel considera os dias válidos na janela [D - 6 dias .. D],
 *   sem preencher lacunas com valores interpolados, sendo exposta a partir de 2 dias válidos.
 */
object MeasurementTrendCalculator {

    private const val WINDOW_LOOKBACK_DAYS = 6L
    private const val MIN_VALID_DAYS_FOR_TREND = 2

    fun <T> calculate(
        entries: List<T>,
        referenceDate: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault(),
        idSelector: (T) -> Long,
        valueSelector: (T) -> Double,
        measuredAtSelector: (T) -> Long
    ): MeasurementTrendAnalysis<T> {
        if (entries.isEmpty()) return MeasurementTrendAnalysis()

        val entriesWithDate = entries.mapNotNull { entry ->
            val date = Instant.ofEpochMilli(measuredAtSelector(entry))
                .atZone(zoneId)
                .toLocalDate()
            if (date.isAfter(referenceDate)) null else entry to date
        }

        if (entriesWithDate.isEmpty()) return MeasurementTrendAnalysis()

        val visibleEntries = entriesWithDate
            .map { it.first }
            .sortedWith(
                compareByDescending<T> { measuredAtSelector(it) }
                    .thenByDescending { idSelector(it) }
            )

        val groupedByDate = entriesWithDate.groupBy(
            keySelector = { it.second },
            valueTransform = { it.first }
        )
        val dayEntryCounts = groupedByDate.mapValues { it.value.size }

        val representativesAsc = groupedByDate.entries
            .sortedBy { it.key }
            .map { (date, dayEntries) ->
                val earliest = dayEntries.minWith(
                    compareBy<T> { measuredAtSelector(it) }
                        .thenBy { idSelector(it) }
                )
                date to earliest
            }

        val representativeIds = representativesAsc.map { idSelector(it.second) }.toSet()

        val dailyPoints = representativesAsc.mapIndexed { index, (date, representative) ->
            val windowStart = date.minusDays(WINDOW_LOOKBACK_DAYS)
            var sum = 0.0
            var count = 0
            for (cursor in index downTo 0) {
                val candidate = representativesAsc[cursor]
                if (candidate.first.isBefore(windowStart)) break
                sum += valueSelector(candidate.second)
                count++
            }
            val movingAverage = if (count >= MIN_VALID_DAYS_FOR_TREND) {
                sum / count
            } else {
                null
            }
            DailyMeasurementPoint(
                date = date,
                entryId = idSelector(representative),
                value = valueSelector(representative),
                measuredAtEpochMs = measuredAtSelector(representative),
                movingAverage = movingAverage,
                windowValidDaysCount = count
            )
        }

        val latest = dailyPoints.lastOrNull()
        val previous = if (dailyPoints.size >= 2) dailyPoints[dailyPoints.lastIndex - 1] else null
        val first = if (dailyPoints.size >= 2) dailyPoints.first() else null

        return MeasurementTrendAnalysis(
            visibleEntries = visibleEntries,
            representativeEntryIds = representativeIds,
            dayEntryCounts = dayEntryCounts,
            dailyPoints = dailyPoints,
            latestDailyPoint = latest,
            previousDailyPoint = previous,
            deltaFromPreviousDay = if (latest != null && previous != null) latest.value - previous.value else null,
            deltaFromStart = if (latest != null && first != null) latest.value - first.value else null
        )
    }
}

object BodyWeightTrendCalculator {

    fun calculate(
        entries: List<BodyWeightEntity>,
        referenceDate: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): BodyWeightTrendAnalysis {
        val generic = MeasurementTrendCalculator.calculate(
            entries = entries,
            referenceDate = referenceDate,
            zoneId = zoneId,
            idSelector = { it.id },
            valueSelector = { it.weightKg },
            measuredAtSelector = { it.measuredAtEpochMs }
        )
        val mappedPoints = generic.dailyPoints.map { point ->
            BodyWeightDailyPoint(
                date = point.date,
                entryId = point.entryId,
                weightKg = point.value,
                measuredAtEpochMs = point.measuredAtEpochMs,
                movingAverageKg = point.movingAverage,
                windowValidDaysCount = point.windowValidDaysCount
            )
        }
        return BodyWeightTrendAnalysis(
            visibleEntries = generic.visibleEntries,
            representativeEntryIds = generic.representativeEntryIds,
            dayEntryCounts = generic.dayEntryCounts,
            dailyPoints = mappedPoints,
            latestDailyPoint = mappedPoints.lastOrNull(),
            previousDailyPoint = if (mappedPoints.size >= 2) mappedPoints[mappedPoints.lastIndex - 1] else null,
            deltaFromPreviousDayKg = generic.deltaFromPreviousDay
        )
    }
}
