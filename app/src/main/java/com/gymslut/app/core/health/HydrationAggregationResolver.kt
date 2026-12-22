package com.gymslut.app.core.health

import com.gymslut.app.data.local.entity.HydrationEntryEntity
import com.gymslut.app.data.local.entity.HydrationEntrySource

data class ResolvedDailyHydration(
    val volumeMl: Int?,
    val dominantSource: HydrationEntrySource?,
    val entryCount: Int
)

/**
 * Resolve o total diário de hidratação (`daily_health_metrics.hydrationMl`) a partir das
 * entradas granulares do dia aplicando a precedência estrita:
 *
 * 1. [HydrationEntrySource.IMPORTED_SAMSUNG_HEALTH] → soma das entradas importadas.
 * 2. [HydrationEntrySource.MANUAL_DAILY_TOTAL] → entrada mais recente (`createdAtEpochMs`, desempate `id`).
 * 3. [HydrationEntrySource.MANUAL_LOG] → soma dos lançamentos manuais pontuais.
 * 4. [HydrationEntrySource.HEALTH_CONNECT] → soma das entradas HC ou [fallbackHealthConnectMl].
 */
object HydrationAggregationResolver {

    fun resolve(
        entries: List<HydrationEntryEntity>,
        fallbackHealthConnectMl: Int? = null
    ): ResolvedDailyHydration {
        val imported = entries.filter { it.source == HydrationEntrySource.IMPORTED_SAMSUNG_HEALTH }
        if (imported.isNotEmpty()) {
            return ResolvedDailyHydration(
                volumeMl = sumClamped(imported),
                dominantSource = HydrationEntrySource.IMPORTED_SAMSUNG_HEALTH,
                entryCount = imported.size
            )
        }

        val dailyTotals = entries.filter { it.source == HydrationEntrySource.MANUAL_DAILY_TOTAL }
        if (dailyTotals.isNotEmpty()) {
            val latest = dailyTotals.maxWith(
                compareBy<HydrationEntryEntity> { it.createdAtEpochMs }.thenBy { it.id }
            )
            return ResolvedDailyHydration(
                volumeMl = latest.volumeMl.coerceIn(0, HydrationEntrySource.MAX_VOLUME_ML),
                dominantSource = HydrationEntrySource.MANUAL_DAILY_TOTAL,
                entryCount = 1
            )
        }

        val manualLogs = entries.filter { it.source == HydrationEntrySource.MANUAL_LOG }
        if (manualLogs.isNotEmpty()) {
            return ResolvedDailyHydration(
                volumeMl = sumClamped(manualLogs),
                dominantSource = HydrationEntrySource.MANUAL_LOG,
                entryCount = manualLogs.size
            )
        }

        val hcEntries = entries.filter { it.source == HydrationEntrySource.HEALTH_CONNECT }
        if (hcEntries.isNotEmpty()) {
            return ResolvedDailyHydration(
                volumeMl = sumClamped(hcEntries),
                dominantSource = HydrationEntrySource.HEALTH_CONNECT,
                entryCount = hcEntries.size
            )
        }

        return if (fallbackHealthConnectMl != null) {
            ResolvedDailyHydration(
                volumeMl = fallbackHealthConnectMl.coerceIn(0, HydrationEntrySource.MAX_VOLUME_ML),
                dominantSource = HydrationEntrySource.HEALTH_CONNECT,
                entryCount = 0
            )
        } else {
            ResolvedDailyHydration(volumeMl = null, dominantSource = null, entryCount = 0)
        }
    }

    fun hasHigherPrioritySourceThanHealthConnect(entries: List<HydrationEntryEntity>): Boolean =
        entries.any { it.source != HydrationEntrySource.HEALTH_CONNECT }

    private fun sumClamped(entries: List<HydrationEntryEntity>): Int =
        entries.sumOf { it.volumeMl.toLong() }
            .coerceIn(0L, HydrationEntrySource.MAX_VOLUME_ML.toLong())
            .toInt()
}
