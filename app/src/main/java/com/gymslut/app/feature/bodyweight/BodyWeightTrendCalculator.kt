package com.gymslut.app.feature.bodyweight

import com.gymslut.app.data.local.entity.BodyWeightEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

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
 * Calculador puro da série diária (1ª pesagem cronológica do dia) e média móvel de 7 dias.
 *
 * Regras:
 * - Considera apenas registros cuja data local seja <= [referenceDate].
 * - Todas as medições válidas permanecem em [visibleEntries], ordenadas da mais recente para a mais antiga.
 * - Apenas a primeira pesagem cronológica de cada dia representa o dia na série diária.
 * - Para cada dia D, a média móvel considera os dias válidos na janela [D - 6 dias .. D],
 *   sem preencher lacunas com valores interpolados, sendo exposta a partir de 2 dias válidos.
 */
object BodyWeightTrendCalculator {

    private const val WINDOW_LOOKBACK_DAYS = 6L
    private const val MIN_VALID_DAYS_FOR_TREND = 2

    fun calculate(
        entries: List<BodyWeightEntity>,
        referenceDate: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): BodyWeightTrendAnalysis {
        if (entries.isEmpty()) return BodyWeightTrendAnalysis()

        val entriesWithDate = entries.mapNotNull { entry ->
            val date = Instant.ofEpochMilli(entry.measuredAtEpochMs)
                .atZone(zoneId)
                .toLocalDate()
            if (date.isAfter(referenceDate)) null else entry to date
        }

        if (entriesWithDate.isEmpty()) return BodyWeightTrendAnalysis()

        val visibleEntries = entriesWithDate
            .map { it.first }
            .sortedWith(
                compareByDescending<BodyWeightEntity> { it.measuredAtEpochMs }
                    .thenByDescending { it.id }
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
                    compareBy<BodyWeightEntity> { it.measuredAtEpochMs }
                        .thenBy { it.id }
                )
                date to earliest
            }

        val representativeIds = representativesAsc.map { it.second.id }.toSet()

        val dailyPoints = representativesAsc.mapIndexed { index, (date, representative) ->
            val windowStart = date.minusDays(WINDOW_LOOKBACK_DAYS)
            var sum = 0.0
            var count = 0
            for (cursor in index downTo 0) {
                val candidate = representativesAsc[cursor]
                if (candidate.first.isBefore(windowStart)) break
                sum += candidate.second.weightKg
                count++
            }
            val movingAverage = if (count >= MIN_VALID_DAYS_FOR_TREND) {
                sum / count
            } else {
                null
            }
            BodyWeightDailyPoint(
                date = date,
                entryId = representative.id,
                weightKg = representative.weightKg,
                measuredAtEpochMs = representative.measuredAtEpochMs,
                movingAverageKg = movingAverage,
                windowValidDaysCount = count
            )
        }

        val latest = dailyPoints.lastOrNull()
        val previous = if (dailyPoints.size >= 2) dailyPoints[dailyPoints.lastIndex - 1] else null
        val delta = if (latest != null && previous != null) {
            latest.weightKg - previous.weightKg
        } else {
            null
        }

        return BodyWeightTrendAnalysis(
            visibleEntries = visibleEntries,
            representativeEntryIds = representativeIds,
            dayEntryCounts = dayEntryCounts,
            dailyPoints = dailyPoints,
            latestDailyPoint = latest,
            previousDailyPoint = previous,
            deltaFromPreviousDayKg = delta
        )
    }
}
