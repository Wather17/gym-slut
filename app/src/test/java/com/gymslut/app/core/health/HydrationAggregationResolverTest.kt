package com.gymslut.app.core.health

import com.gymslut.app.data.local.entity.HydrationEntryEntity
import com.gymslut.app.data.local.entity.HydrationEntrySource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HydrationAggregationResolverTest {

    private val day = 20_500L

    @Test
    fun emptyEntries_usesFallbackHealthConnectOrNull() {
        val empty = HydrationAggregationResolver.resolve(emptyList(), fallbackHealthConnectMl = null)
        assertNull(empty.volumeMl)
        assertNull(empty.dominantSource)
        assertEquals(0, empty.entryCount)

        val fallback = HydrationAggregationResolver.resolve(emptyList(), fallbackHealthConnectMl = 1_800)
        assertEquals(1_800, fallback.volumeMl)
        assertEquals(HydrationEntrySource.HEALTH_CONNECT, fallback.dominantSource)
        assertFalse(HydrationAggregationResolver.hasHigherPrioritySourceThanHealthConnect(emptyList()))
    }

    @Test
    fun manualLog_sumsEntriesAndBeatsHealthConnect() {
        val entries = listOf(
            entry(id = 1, volumeMl = 250, source = HydrationEntrySource.MANUAL_LOG, createdAt = 10),
            entry(id = 2, volumeMl = 500, source = HydrationEntrySource.MANUAL_LOG, createdAt = 20),
            entry(id = 3, volumeMl = 1_200, source = HydrationEntrySource.HEALTH_CONNECT, createdAt = 30)
        )
        val resolved = HydrationAggregationResolver.resolve(entries, fallbackHealthConnectMl = 1_500)
        assertEquals(750, resolved.volumeMl)
        assertEquals(HydrationEntrySource.MANUAL_LOG, resolved.dominantSource)
        assertEquals(2, resolved.entryCount)
        assertTrue(HydrationAggregationResolver.hasHigherPrioritySourceThanHealthConnect(entries))
    }

    @Test
    fun manualDailyTotal_picksMostRecentAndBeatsManualLog() {
        val entries = listOf(
            entry(id = 1, volumeMl = 500, source = HydrationEntrySource.MANUAL_LOG, createdAt = 10),
            entry(id = 2, volumeMl = 2_000, source = HydrationEntrySource.MANUAL_DAILY_TOTAL, createdAt = 20),
            entry(id = 3, volumeMl = 2_400, source = HydrationEntrySource.MANUAL_DAILY_TOTAL, createdAt = 20),
            entry(id = 4, volumeMl = 1_900, source = HydrationEntrySource.MANUAL_DAILY_TOTAL, createdAt = 15)
        )
        val resolved = HydrationAggregationResolver.resolve(entries)
        assertEquals(2_400, resolved.volumeMl)
        assertEquals(HydrationEntrySource.MANUAL_DAILY_TOTAL, resolved.dominantSource)
        assertEquals(1, resolved.entryCount)
    }

    @Test
    fun importedSamsungHealth_sumsAndBeatsAllOtherSources() {
        val entries = listOf(
            entry(id = 1, volumeMl = 400, source = HydrationEntrySource.IMPORTED_SAMSUNG_HEALTH, createdAt = 5, ext = "uuid-1"),
            entry(id = 2, volumeMl = 600, source = HydrationEntrySource.IMPORTED_SAMSUNG_HEALTH, createdAt = 5, ext = "uuid-2"),
            entry(id = 3, volumeMl = 2_000, source = HydrationEntrySource.MANUAL_DAILY_TOTAL, createdAt = 100),
            entry(id = 4, volumeMl = 500, source = HydrationEntrySource.MANUAL_LOG, createdAt = 200),
            entry(id = 5, volumeMl = 1_000, source = HydrationEntrySource.HEALTH_CONNECT, createdAt = 300)
        )
        val resolved = HydrationAggregationResolver.resolve(entries, fallbackHealthConnectMl = 999)
        assertEquals(1_000, resolved.volumeMl)
        assertEquals(HydrationEntrySource.IMPORTED_SAMSUNG_HEALTH, resolved.dominantSource)
        assertEquals(2, resolved.entryCount)
    }

    @Test
    fun clampsOverflowToMaxAllowedVolume() {
        val entries = listOf(
            entry(id = 1, volumeMl = 25_000, source = HydrationEntrySource.MANUAL_LOG, createdAt = 10),
            entry(id = 2, volumeMl = 10_000, source = HydrationEntrySource.MANUAL_LOG, createdAt = 20)
        )
        val resolved = HydrationAggregationResolver.resolve(entries)
        assertEquals(HydrationEntrySource.MAX_VOLUME_ML, resolved.volumeMl)
    }

    private fun entry(
        id: Long,
        volumeMl: Int,
        source: HydrationEntrySource,
        createdAt: Long,
        ext: String? = null
    ) = HydrationEntryEntity(
        id = id,
        dateEpochDay = day,
        volumeMl = volumeMl,
        recordedAtEpochMs = createdAt,
        source = source,
        externalId = ext,
        createdAtEpochMs = createdAt
    )
}
