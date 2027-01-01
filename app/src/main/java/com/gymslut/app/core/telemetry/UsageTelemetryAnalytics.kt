package com.gymslut.app.core.telemetry

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Analysis windows evaluated in the user's local timezone. */
enum class TelemetryWindow(val days: Int?) {
    DAYS_30(30),
    DAYS_90(90),
    DAYS_180(180),
    DAYS_365(365),
    ALL_TIME(null)
}

/** Interpreted usage tier for an event or module over a window. */
enum class TelemetryUsageStatus {
    FREQUENT,
    OCCASIONAL,
    RARE,
    UNUSED,
    TOO_EARLY
}

data class TelemetryEventSummary(
    val eventType: UsageEventType,
    val featureGroup: TelemetryFeatureGroup,
    val kind: TelemetryEventKind,
    val trackedSinceIsoDate: String?,
    val count: Int,
    val distinctActiveDays: Int,
    val lastOccurredAtEpochMs: Long?,
    val daysSinceLastUse: Long?,
    val previousWindowCount: Int?,
    val trendDelta: Int?,
    val usageRateVsForegroundDays: Double?,
    val status: TelemetryUsageStatus
)

data class TelemetryFeatureSummary(
    val featureGroup: TelemetryFeatureGroup,
    val count: Int,
    val distinctActiveDays: Int,
    val lastOccurredAtEpochMs: Long?,
    val daysSinceLastUse: Long?,
    val previousWindowCount: Int?,
    val trendDelta: Int?,
    val usageRateVsForegroundDays: Double?,
    val status: TelemetryUsageStatus,
    val events: List<TelemetryEventSummary>
)

data class TelemetryLocalMonthlyCount(
    val monthLocal: String,
    val eventId: String,
    val count: Int
)

data class TelemetryAnalysisReport(
    val window: TelemetryWindow,
    val timeZoneId: String,
    val referenceDateLocal: String,
    val totalEvents: Int,
    val totalActiveDays: Int,
    val foregroundActiveDays: Int,
    val firstEventAtEpochMs: Long?,
    val lastEventAtEpochMs: Long?,
    val unusedFeatureCount: Int,
    val unusedEventCount: Int,
    val tooEarlyEventCount: Int,
    val featureSummaries: List<TelemetryFeatureSummary>,
    val eventSummaries: List<TelemetryEventSummary>
)

/**
 * Pure, timezone-aware analytics engine for payload-free [UsageEvent] lists.
 *
 * Includes every event and feature group from [UsageTelemetryCatalog] even when count is zero,
 * separating newly instrumented events ([TelemetryUsageStatus.TOO_EARLY]) from truly unused ones.
 */
object UsageTelemetryAnalytics {
    const val MIN_DAYS_BEFORE_JUDGING: Long = 14L
    const val RARE_RATE_THRESHOLD: Double = 0.10
    const val FREQUENT_RATE_THRESHOLD: Double = 0.35

    fun analyze(
        events: List<UsageEvent>,
        nowInstant: Instant,
        zoneId: ZoneId,
        window: TelemetryWindow
    ): TelemetryAnalysisReport {
        val todayLocal = nowInstant.atZone(zoneId).toLocalDate()
        val windowDays = window.days?.toLong()
        val currentStartDate = windowDays?.let { todayLocal.minusDays(it - 1L) }
        val previousEndDate = currentStartDate?.minusDays(1L)
        val previousStartDate = if (windowDays != null && previousEndDate != null) {
            previousEndDate.minusDays(windowDays - 1L)
        } else {
            null
        }

        val currentEventsWithDate = mutableListOf<Pair<UsageEvent, LocalDate>>()
        val previousCountByEvent = mutableMapOf<UsageEventType, Int>()
        var firstGlobalEpoch: Long? = null
        var lastGlobalEpoch: Long? = null

        for (event in events) {
            val eventDate = Instant.ofEpochMilli(event.occurredAtEpochMs).atZone(zoneId).toLocalDate()
            if (eventDate.isAfter(todayLocal)) continue
            val epoch = event.occurredAtEpochMs
            if (firstGlobalEpoch == null || epoch < firstGlobalEpoch) firstGlobalEpoch = epoch
            if (lastGlobalEpoch == null || epoch > lastGlobalEpoch) lastGlobalEpoch = epoch
            if (currentStartDate == null || !eventDate.isBefore(currentStartDate)) {
                currentEventsWithDate += event to eventDate
            } else if (previousStartDate != null && previousEndDate != null &&
                !eventDate.isBefore(previousStartDate) && !eventDate.isAfter(previousEndDate)
            ) {
                previousCountByEvent[event.eventType] = (previousCountByEvent[event.eventType] ?: 0) + 1
            }
        }

        val byEvent = currentEventsWithDate.groupBy { it.first.eventType }
        val foregroundDays = byEvent[UsageEventType.APP_FOREGROUND_OPENED]
            ?.mapTo(mutableSetOf()) { it.second }
            ?.size
            ?: 0
        val totalActiveDays = currentEventsWithDate.mapTo(mutableSetOf()) { it.second }.size

        val eventSummaries = UsageTelemetryCatalog.allMetadata.map { metadata ->
            val rows = byEvent[metadata.eventType].orEmpty()
            val count = rows.size
            val distinctDays = rows.mapTo(mutableSetOf()) { it.second }.size
            val lastEpoch = rows.maxOfOrNull { it.first.occurredAtEpochMs }
            val daysSinceLast = lastEpoch?.let {
                ChronoUnit.DAYS.between(Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate(), todayLocal)
                    .coerceAtLeast(0L)
            }
            val prevCount = if (windowDays != null) previousCountByEvent[metadata.eventType] ?: 0 else null
            val trendDelta = prevCount?.let { count - it }
            val usageRate = if (foregroundDays > 0) distinctDays.toDouble() / foregroundDays.toDouble() else null
            val isTooEarly = isEventTooEarly(metadata.trackedSinceIsoDate, todayLocal)
            val status = classifyStatus(
                count = count,
                distinctActiveDays = distinctDays,
                usageRateVsForegroundDays = usageRate,
                isTooEarly = isTooEarly
            )
            TelemetryEventSummary(
                eventType = metadata.eventType,
                featureGroup = metadata.featureGroup,
                kind = metadata.kind,
                trackedSinceIsoDate = metadata.trackedSinceIsoDate,
                count = count,
                distinctActiveDays = distinctDays,
                lastOccurredAtEpochMs = lastEpoch,
                daysSinceLastUse = daysSinceLast,
                previousWindowCount = prevCount,
                trendDelta = trendDelta,
                usageRateVsForegroundDays = usageRate,
                status = status
            )
        }

        val summariesByGroup = eventSummaries.groupBy(TelemetryEventSummary::featureGroup)
        val eventsByGroup = currentEventsWithDate.groupBy {
            UsageTelemetryCatalog.metadataFor(it.first.eventType).featureGroup
        }
        val previousCountByGroup = mutableMapOf<TelemetryFeatureGroup, Int>()
        previousCountByEvent.forEach { (eventType, count) ->
            val group = UsageTelemetryCatalog.metadataFor(eventType).featureGroup
            previousCountByGroup[group] = (previousCountByGroup[group] ?: 0) + count
        }

        val featureSummaries = TelemetryFeatureGroup.entries.map { group ->
            val groupEventSummaries = summariesByGroup[group].orEmpty()
            val groupRows = eventsByGroup[group].orEmpty()
            val count = groupRows.size
            val distinctDays = groupRows.mapTo(mutableSetOf()) { it.second }.size
            val lastEpoch = groupRows.maxOfOrNull { it.first.occurredAtEpochMs }
            val daysSinceLast = lastEpoch?.let {
                ChronoUnit.DAYS.between(Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate(), todayLocal)
                    .coerceAtLeast(0L)
            }
            val prevCount = if (windowDays != null) previousCountByGroup[group] ?: 0 else null
            val trendDelta = prevCount?.let { count - it }
            val usageRate = if (foregroundDays > 0) distinctDays.toDouble() / foregroundDays.toDouble() else null
            val allTooEarly = groupEventSummaries.isNotEmpty() &&
                groupEventSummaries.all { isEventTooEarly(it.trackedSinceIsoDate, todayLocal) }
            val status = classifyStatus(
                count = count,
                distinctActiveDays = distinctDays,
                usageRateVsForegroundDays = usageRate,
                isTooEarly = allTooEarly
            )
            TelemetryFeatureSummary(
                featureGroup = group,
                count = count,
                distinctActiveDays = distinctDays,
                lastOccurredAtEpochMs = lastEpoch,
                daysSinceLastUse = daysSinceLast,
                previousWindowCount = prevCount,
                trendDelta = trendDelta,
                usageRateVsForegroundDays = usageRate,
                status = status,
                events = groupEventSummaries.sortedWith(
                    compareByDescending<TelemetryEventSummary> { it.count }
                        .thenBy { it.eventType.storageKey }
                )
            )
        }

        return TelemetryAnalysisReport(
            window = window,
            timeZoneId = zoneId.id,
            referenceDateLocal = todayLocal.toString(),
            totalEvents = currentEventsWithDate.size,
            totalActiveDays = totalActiveDays,
            foregroundActiveDays = foregroundDays,
            firstEventAtEpochMs = firstGlobalEpoch,
            lastEventAtEpochMs = lastGlobalEpoch,
            unusedFeatureCount = featureSummaries.count { it.status == TelemetryUsageStatus.UNUSED },
            unusedEventCount = eventSummaries.count { it.status == TelemetryUsageStatus.UNUSED },
            tooEarlyEventCount = eventSummaries.count { it.status == TelemetryUsageStatus.TOO_EARLY },
            featureSummaries = featureSummaries,
            eventSummaries = eventSummaries
        )
    }

    fun monthlyCountsLocal(events: List<UsageEvent>, zoneId: ZoneId): List<TelemetryLocalMonthlyCount> =
        events.groupingBy { event ->
            val month = YearMonth.from(Instant.ofEpochMilli(event.occurredAtEpochMs).atZone(zoneId))
            month to event.eventType.storageKey
        }.eachCount()
            .map { (monthAndEventId, count) ->
                TelemetryLocalMonthlyCount(
                    monthLocal = monthAndEventId.first.toString(),
                    eventId = monthAndEventId.second,
                    count = count
                )
            }
            .sortedWith(compareBy(TelemetryLocalMonthlyCount::monthLocal, TelemetryLocalMonthlyCount::eventId))

    internal fun isEventTooEarly(trackedSinceIsoDate: String?, todayLocal: LocalDate): Boolean {
        val raw = trackedSinceIsoDate ?: return false
        val start = runCatching { LocalDate.parse(raw) }.getOrNull() ?: return false
        return ChronoUnit.DAYS.between(start, todayLocal) < MIN_DAYS_BEFORE_JUDGING
    }

    internal fun classifyStatus(
        count: Int,
        distinctActiveDays: Int,
        usageRateVsForegroundDays: Double?,
        isTooEarly: Boolean
    ): TelemetryUsageStatus {
        if (count == 0) {
            return if (isTooEarly) TelemetryUsageStatus.TOO_EARLY else TelemetryUsageStatus.UNUSED
        }
        return if (usageRateVsForegroundDays != null) {
            when {
                usageRateVsForegroundDays < RARE_RATE_THRESHOLD -> TelemetryUsageStatus.RARE
                usageRateVsForegroundDays < FREQUENT_RATE_THRESHOLD -> TelemetryUsageStatus.OCCASIONAL
                else -> TelemetryUsageStatus.FREQUENT
            }
        } else {
            when {
                distinctActiveDays <= 1 -> TelemetryUsageStatus.RARE
                distinctActiveDays < 4 -> TelemetryUsageStatus.OCCASIONAL
                else -> TelemetryUsageStatus.FREQUENT
            }
        }
    }
}
