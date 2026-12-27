package com.gymslut.app.core.telemetry

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset

@Serializable
data class UsageTelemetryExportPayload(
    val exportSchemaVersion: Int = 1,
    val events: List<UsageTelemetryExportEvent>,
    val monthlyCounts: List<UsageTelemetryMonthlyCount>
)

@Serializable
data class UsageTelemetryExportEvent(
    val eventId: String,
    val occurredAtUtc: String
)

@Serializable
data class UsageTelemetryMonthlyCount(
    val monthUtc: String,
    val eventId: String,
    val count: Int
)

@Serializable
data class UsageTelemetryLocalMonthlyCountDto(
    val monthLocal: String,
    val eventId: String,
    val count: Int
)

@Serializable
data class UsageTelemetryEventSummaryDto(
    val eventId: String,
    val featureGroup: String,
    val kind: String,
    val trackedSinceIsoDate: String? = null,
    val count: Int,
    val distinctActiveDays: Int,
    val lastOccurredAtUtc: String? = null,
    val daysSinceLastUse: Long? = null,
    val previousWindowCount: Int? = null,
    val trendDelta: Int? = null,
    val usageRateVsForegroundDays: Double? = null,
    val status: String
)

@Serializable
data class UsageTelemetryFeatureSummaryDto(
    val featureGroup: String,
    val count: Int,
    val distinctActiveDays: Int,
    val lastOccurredAtUtc: String? = null,
    val daysSinceLastUse: Long? = null,
    val previousWindowCount: Int? = null,
    val trendDelta: Int? = null,
    val usageRateVsForegroundDays: Double? = null,
    val status: String
)

@Serializable
data class UsageTelemetryWindowSummaryDto(
    val windowKey: String,
    val windowDays: Int? = null,
    val referenceDateLocal: String,
    val totalEvents: Int,
    val totalActiveDays: Int,
    val foregroundActiveDays: Int,
    val unusedFeatureCount: Int,
    val unusedEventCount: Int,
    val tooEarlyEventCount: Int,
    val featureSummaries: List<UsageTelemetryFeatureSummaryDto>,
    val eventSummaries: List<UsageTelemetryEventSummaryDto>
)

@Serializable
data class UsageTelemetryExportV2Payload(
    val exportSchemaVersion: Int = 2,
    val catalogVersion: Int,
    val generatedAtUtc: String,
    val firstEventAtUtc: String? = null,
    val timeZoneId: String,
    val events: List<UsageTelemetryExportEvent>,
    val monthlyCounts: List<UsageTelemetryMonthlyCount>,
    val monthlyCountsLocal: List<UsageTelemetryLocalMonthlyCountDto>,
    val windowSummaries: List<UsageTelemetryWindowSummaryDto>
)

object UsageTelemetryExport {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    fun toJson(events: List<UsageEvent>): String =
        json.encodeToString(createPayload(events))

    fun toJsonV2(
        events: List<UsageEvent>,
        nowInstant: Instant,
        zoneId: ZoneId
    ): String {
        val firstEpoch = events.minOfOrNull(UsageEvent::occurredAtEpochMs)
        val windowSummaries = TelemetryWindow.entries.map { window ->
            val report = UsageTelemetryAnalytics.analyze(
                events = events,
                nowInstant = nowInstant,
                zoneId = zoneId,
                window = window
            )
            UsageTelemetryWindowSummaryDto(
                windowKey = window.days?.toString() ?: "all",
                windowDays = window.days,
                referenceDateLocal = report.referenceDateLocal,
                totalEvents = report.totalEvents,
                totalActiveDays = report.totalActiveDays,
                foregroundActiveDays = report.foregroundActiveDays,
                unusedFeatureCount = report.unusedFeatureCount,
                unusedEventCount = report.unusedEventCount,
                tooEarlyEventCount = report.tooEarlyEventCount,
                featureSummaries = report.featureSummaries.map { feature ->
                    UsageTelemetryFeatureSummaryDto(
                        featureGroup = feature.featureGroup.name,
                        count = feature.count,
                        distinctActiveDays = feature.distinctActiveDays,
                        lastOccurredAtUtc = feature.lastOccurredAtEpochMs?.let { Instant.ofEpochMilli(it).toString() },
                        daysSinceLastUse = feature.daysSinceLastUse,
                        previousWindowCount = feature.previousWindowCount,
                        trendDelta = feature.trendDelta,
                        usageRateVsForegroundDays = feature.usageRateVsForegroundDays,
                        status = feature.status.name
                    )
                },
                eventSummaries = report.eventSummaries.map { event ->
                    UsageTelemetryEventSummaryDto(
                        eventId = event.eventType.storageKey,
                        featureGroup = event.featureGroup.name,
                        kind = event.kind.name,
                        trackedSinceIsoDate = event.trackedSinceIsoDate,
                        count = event.count,
                        distinctActiveDays = event.distinctActiveDays,
                        lastOccurredAtUtc = event.lastOccurredAtEpochMs?.let { Instant.ofEpochMilli(it).toString() },
                        daysSinceLastUse = event.daysSinceLastUse,
                        previousWindowCount = event.previousWindowCount,
                        trendDelta = event.trendDelta,
                        usageRateVsForegroundDays = event.usageRateVsForegroundDays,
                        status = event.status.name
                    )
                }
            )
        }
        val payload = UsageTelemetryExportV2Payload(
            catalogVersion = UsageTelemetryCatalog.CATALOG_VERSION,
            generatedAtUtc = nowInstant.toString(),
            firstEventAtUtc = firstEpoch?.let { Instant.ofEpochMilli(it).toString() },
            timeZoneId = zoneId.id,
            events = events.map { event ->
                UsageTelemetryExportEvent(
                    eventId = event.eventType.storageKey,
                    occurredAtUtc = Instant.ofEpochMilli(event.occurredAtEpochMs).toString()
                )
            },
            monthlyCounts = createMonthlyCounts(events),
            monthlyCountsLocal = UsageTelemetryAnalytics.monthlyCountsLocal(events, zoneId).map { row ->
                UsageTelemetryLocalMonthlyCountDto(
                    monthLocal = row.monthLocal,
                    eventId = row.eventId,
                    count = row.count
                )
            },
            windowSummaries = windowSummaries
        )
        return json.encodeToString(payload)
    }

    fun toCsv(events: List<UsageEvent>): String = buildString {
        appendLine("record_type,event_id,occurred_at_utc,month_utc,count")
        events.forEach { event ->
            append("event,")
            append(event.eventType.storageKey)
            append(',')
            append(Instant.ofEpochMilli(event.occurredAtEpochMs).toString())
            appendLine(",,")
        }
        createMonthlyCounts(events).forEach { count ->
            append("monthly_total,")
            append(count.eventId)
            append(",,")
            append(count.monthUtc)
            append(',')
            appendLine(count.count)
        }
    }

    fun monthlyCounts(events: List<UsageEvent>): List<UsageTelemetryMonthlyCount> =
        createMonthlyCounts(events)

    private fun createPayload(events: List<UsageEvent>) = UsageTelemetryExportPayload(
        events = events.map { event ->
            UsageTelemetryExportEvent(
                eventId = event.eventType.storageKey,
                occurredAtUtc = Instant.ofEpochMilli(event.occurredAtEpochMs).toString()
            )
        },
        monthlyCounts = createMonthlyCounts(events)
    )

    private fun createMonthlyCounts(events: List<UsageEvent>): List<UsageTelemetryMonthlyCount> =
        events.groupingBy { event ->
            val month = YearMonth.from(Instant.ofEpochMilli(event.occurredAtEpochMs).atZone(ZoneOffset.UTC))
            month to event.eventType.storageKey
        }.eachCount()
            .map { (monthAndEventId, count) ->
                UsageTelemetryMonthlyCount(
                    monthUtc = monthAndEventId.first.toString(),
                    eventId = monthAndEventId.second,
                    count = count
                )
            }
            .sortedWith(compareBy(UsageTelemetryMonthlyCount::monthUtc, UsageTelemetryMonthlyCount::eventId))
}
