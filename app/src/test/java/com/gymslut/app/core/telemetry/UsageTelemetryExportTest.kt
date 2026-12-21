package com.gymslut.app.core.telemetry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class UsageTelemetryExportTest {

    @Test
    fun jsonAndCsvIncludeIndividualUtcEventsAndMonthlyEventTotals() {
        val events = listOf(
            UsageEvent(UsageEventType.SCREEN_TODAY_OPENED, Instant.parse("2026-02-01T00:30:00Z").toEpochMilli()),
            UsageEvent(UsageEventType.SCREEN_TODAY_OPENED, Instant.parse("2026-02-28T23:00:00Z").toEpochMilli()),
            UsageEvent(UsageEventType.WORKOUT_FINISHED, Instant.parse("2026-03-01T00:00:00Z").toEpochMilli())
        )

        val json = UsageTelemetryExport.toJson(events)
        assertTrue(json.contains("\"exportSchemaVersion\": 1"))
        assertTrue(json.contains("\"eventId\": \"${UsageEventType.SCREEN_TODAY_OPENED.storageKey}\""))
        assertTrue(json.contains("\"occurredAtUtc\": \"2026-02-01T00:30:00Z\""))
        assertTrue(json.contains("\"monthUtc\": \"2026-02\""))
        assertTrue(json.contains("\"count\": 2"))

        val csv = UsageTelemetryExport.toCsv(events)
        assertTrue(csv.startsWith("record_type,event_id,occurred_at_utc,month_utc,count\n"))
        assertTrue(csv.contains("event,${UsageEventType.SCREEN_TODAY_OPENED.storageKey},2026-02-01T00:30:00Z,,"))
        assertTrue(csv.contains("monthly_total,${UsageEventType.SCREEN_TODAY_OPENED.storageKey},,2026-02,2"))
        assertTrue(csv.contains("monthly_total,${UsageEventType.WORKOUT_FINISHED.storageKey},,2026-03,1"))
    }

    @Test
    fun emptyExportsKeepStableHeadersAndArrays() {
        val json = UsageTelemetryExport.toJson(emptyList())
        assertTrue(json.contains("\"events\": []"))
        assertTrue(json.contains("\"monthlyCounts\": []"))
        assertEquals("record_type,event_id,occurred_at_utc,month_utc,count\n", UsageTelemetryExport.toCsv(emptyList()))
    }
}
