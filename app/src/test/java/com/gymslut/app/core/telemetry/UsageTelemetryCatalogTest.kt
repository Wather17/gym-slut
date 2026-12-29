package com.gymslut.app.core.telemetry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class UsageTelemetryCatalogTest {

    @Test
    fun allUsageEventTypesHaveUniqueMetadata() {
        val declaredEvents = UsageTelemetryCatalog.allMetadata.map { it.eventType }
        assertEquals(
            "Duplicate entries found in UsageTelemetryCatalog.allMetadata",
            declaredEvents.size,
            declaredEvents.toSet().size
        )
        assertEquals(
            "Every UsageEventType must have metadata in UsageTelemetryCatalog",
            UsageEventType.entries.toSet(),
            declaredEvents.toSet()
        )
    }

    @Test
    fun allStorageKeysAreUniqueAndNonBlank() {
        val keys = UsageEventType.entries.map { it.storageKey }
        assertTrue(keys.all { it.isNotBlank() && it == it.trim() })
        assertEquals(keys.size, keys.toSet().size)
        UsageEventType.entries.forEach { event ->
            assertEquals(event, UsageEventType.fromStorageKey(event.storageKey))
        }
    }

    @Test
    fun trackedSinceDatesAreValidIsoDatesWhenPresent() {
        UsageTelemetryCatalog.allMetadata.forEach { metadata ->
            val dateStr = metadata.trackedSinceIsoDate ?: return@forEach
            val parsed = LocalDate.parse(dateStr)
            assertEquals(dateStr, parsed.toString())
        }
    }

    @Test
    fun metadataForAndEventsInGroupReturnConsistentEntries() {
        assertEquals(3, UsageTelemetryCatalog.CATALOG_VERSION)
        assertEquals(
            "2026-12-27",
            UsageTelemetryCatalog.metadataFor(UsageEventType.APP_FOREGROUND_OPENED).trackedSinceIsoDate
        )
        assertEquals(
            "2026-12-29",
            UsageTelemetryCatalog.metadataFor(UsageEventType.SCREEN_MEAL_OVERVIEW_OPENED).trackedSinceIsoDate
        )
        val workoutMeta = UsageTelemetryCatalog.metadataFor(UsageEventType.WORKOUT_FINISHED)
        assertEquals(TelemetryFeatureGroup.ACTIVE_WORKOUT, workoutMeta.featureGroup)
        assertEquals(TelemetryEventKind.ACTION, workoutMeta.kind)
        assertTrue(
            UsageTelemetryCatalog.eventsInGroup(TelemetryFeatureGroup.BACKUP_CLOUD)
                .map { it.eventType }
                .containsAll(
                    listOf(
                        UsageEventType.BACKUP_EXPORTED,
                        UsageEventType.BACKUP_RESTORED,
                        UsageEventType.R2_BACKUP_COMPLETED
                    )
                )
        )
    }
}
