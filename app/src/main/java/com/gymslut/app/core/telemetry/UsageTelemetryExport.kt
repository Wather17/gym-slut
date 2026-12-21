package com.gymslut.app.core.telemetry

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.YearMonth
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

object UsageTelemetryExport {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    fun toJson(events: List<UsageEvent>): String =
        json.encodeToString(createPayload(events))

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
