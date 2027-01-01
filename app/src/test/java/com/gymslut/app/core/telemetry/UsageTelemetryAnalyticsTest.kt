package com.gymslut.app.core.telemetry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class UsageTelemetryAnalyticsTest {

    private val saoPaulo = ZoneId.of("America/Sao_Paulo")

    @Test
    fun localTimezoneBucketsLateNightBrazilianWorkoutInCorrectMonthAndDay() {
        // 2026-11-30 23:30 -03:00 == 2026-12-01 02:30Z
        val lateNight = Instant.parse("2026-12-01T02:30:00Z").toEpochMilli()
        val events = listOf(UsageEvent(UsageEventType.WORKOUT_FINISHED, lateNight))

        val monthly = UsageTelemetryAnalytics.monthlyCountsLocal(events, saoPaulo)
        assertEquals(
            listOf(TelemetryLocalMonthlyCount("2026-11", UsageEventType.WORKOUT_FINISHED.storageKey, 1)),
            monthly
        )

        val report = UsageTelemetryAnalytics.analyze(
            events = events,
            nowInstant = Instant.parse("2026-12-01T15:00:00Z"),
            zoneId = saoPaulo,
            window = TelemetryWindow.DAYS_30
        )
        val finished = report.eventSummaries.first { it.eventType == UsageEventType.WORKOUT_FINISHED }
        assertEquals(1, finished.count)
        assertEquals(1L, finished.daysSinceLastUse)
        assertEquals(1, finished.distinctActiveDays)
    }

    @Test
    fun includesZeroUsageEventsAndDistinguishesTooEarlyFromUnused() {
        val nowEarly = Instant.parse("2026-12-30T15:00:00Z") // 3 days after V2_TRACKED_SINCE (2026-12-27)
        val earlyReport = UsageTelemetryAnalytics.analyze(
            events = emptyList(),
            nowInstant = nowEarly,
            zoneId = saoPaulo,
            window = TelemetryWindow.DAYS_90
        )
        assertEquals(UsageEventType.entries.size, earlyReport.eventSummaries.size)
        val baselineEvent = earlyReport.eventSummaries.first { it.eventType == UsageEventType.SCREEN_ACADEMY_OPENED }
        val v2Event = earlyReport.eventSummaries.first { it.eventType == UsageEventType.SCREEN_MEAL_BUDGET_OPENED }
        assertEquals(TelemetryUsageStatus.UNUSED, baselineEvent.status)
        assertEquals(TelemetryUsageStatus.TOO_EARLY, v2Event.status)
        assertTrue(earlyReport.tooEarlyEventCount > 0)
        assertTrue(earlyReport.unusedEventCount > 0)

        // 20 days after V2_TRACKED_SINCE -> v2 event with zero count becomes UNUSED
        val nowLater = Instant.parse("2027-01-16T15:00:00Z")
        val laterReport = UsageTelemetryAnalytics.analyze(
            events = emptyList(),
            nowInstant = nowLater,
            zoneId = saoPaulo,
            window = TelemetryWindow.DAYS_90
        )
        val v2Later = laterReport.eventSummaries.first { it.eventType == UsageEventType.SCREEN_MEAL_BUDGET_OPENED }
        assertEquals(TelemetryUsageStatus.UNUSED, v2Later.status)
        assertEquals(0, laterReport.tooEarlyEventCount)
    }

    @Test
    fun computesTrendDeltaAndForegroundUsageRateAndStatusTiers() {
        val now = Instant.parse("2027-02-01T15:00:00Z")
        val events = mutableListOf<UsageEvent>()

        // 10 distinct foreground days safely inside 2027-01-03..2027-02-01
        for (day in 5..14) {
            events += UsageEvent(
                UsageEventType.APP_FOREGROUND_OPENED,
                Instant.parse("2027-01-${day.toString().padStart(2, '0')}T12:00:00Z").toEpochMilli()
            )
        }
        // Frequent: 5/10 = 0.50
        for (day in 5..9) {
            events += UsageEvent(
                UsageEventType.SCREEN_TODAY_OPENED,
                Instant.parse("2027-01-${day.toString().padStart(2, '0')}T12:05:00Z").toEpochMilli()
            )
        }
        // Occasional: 2/10 = 0.20
        events += UsageEvent(UsageEventType.SCREEN_MEALS_OPENED, Instant.parse("2027-01-05T13:00:00Z").toEpochMilli())
        events += UsageEvent(UsageEventType.SCREEN_MEALS_OPENED, Instant.parse("2027-01-06T13:00:00Z").toEpochMilli())
        // Previous 30-day window (2026-12-04..2027-01-02): 3 meal opens -> trendDelta = 2 - 3 = -1
        events += UsageEvent(UsageEventType.SCREEN_MEALS_OPENED, Instant.parse("2026-12-15T13:00:00Z").toEpochMilli())
        events += UsageEvent(UsageEventType.SCREEN_MEALS_OPENED, Instant.parse("2026-12-16T13:00:00Z").toEpochMilli())
        events += UsageEvent(UsageEventType.SCREEN_MEALS_OPENED, Instant.parse("2026-12-17T13:00:00Z").toEpochMilli())
        // Rare: 0.5? Wait 0/10 is unused, use 1/10 = 0.10 -> occasional; test classifyStatus directly for < 0.10
        assertEquals(
            TelemetryUsageStatus.RARE,
            UsageTelemetryAnalytics.classifyStatus(count = 1, distinctActiveDays = 1, usageRateVsForegroundDays = 0.05, isTooEarly = false)
        )
        assertEquals(
            TelemetryUsageStatus.RARE,
            UsageTelemetryAnalytics.classifyStatus(count = 1, distinctActiveDays = 1, usageRateVsForegroundDays = null, isTooEarly = false)
        )
        assertEquals(
            TelemetryUsageStatus.OCCASIONAL,
            UsageTelemetryAnalytics.classifyStatus(count = 2, distinctActiveDays = 2, usageRateVsForegroundDays = null, isTooEarly = false)
        )
        assertEquals(
            TelemetryUsageStatus.FREQUENT,
            UsageTelemetryAnalytics.classifyStatus(count = 4, distinctActiveDays = 4, usageRateVsForegroundDays = null, isTooEarly = false)
        )

        val report30 = UsageTelemetryAnalytics.analyze(events, now, saoPaulo, TelemetryWindow.DAYS_30)
        assertEquals(10, report30.foregroundActiveDays)
        val todaySummary = report30.eventSummaries.first { it.eventType == UsageEventType.SCREEN_TODAY_OPENED }
        assertEquals(0.50, todaySummary.usageRateVsForegroundDays!!, 0.001)
        assertEquals(TelemetryUsageStatus.FREQUENT, todaySummary.status)

        val mealsSummary = report30.eventSummaries.first { it.eventType == UsageEventType.SCREEN_MEALS_OPENED }
        assertEquals(2, mealsSummary.count)
        assertEquals(3, mealsSummary.previousWindowCount)
        assertEquals(-1, mealsSummary.trendDelta)
        assertEquals(TelemetryUsageStatus.OCCASIONAL, mealsSummary.status)

        val reportAll = UsageTelemetryAnalytics.analyze(events, now, saoPaulo, TelemetryWindow.ALL_TIME)
        val mealsAll = reportAll.eventSummaries.first { it.eventType == UsageEventType.SCREEN_MEALS_OPENED }
        assertEquals(5, mealsAll.count)
        assertNull(mealsAll.previousWindowCount)
        assertNull(mealsAll.trendDelta)
    }

    @Test
    fun futureEventsAreIgnoredAndNoForegroundDaysYieldsNullRate() {
        val now = Instant.parse("2027-01-10T12:00:00Z")
        val pastEpoch = Instant.parse("2027-01-09T12:00:00Z").toEpochMilli()
        val futureEpoch = Instant.parse("2027-01-12T12:00:00Z").toEpochMilli()
        val events = listOf(
            UsageEvent(UsageEventType.WORKOUT_FINISHED, futureEpoch),
            UsageEvent(UsageEventType.WORKOUT_FINISHED, pastEpoch)
        )
        val report = UsageTelemetryAnalytics.analyze(events, now, saoPaulo, TelemetryWindow.DAYS_30)
        assertEquals(1, report.totalEvents)
        assertEquals(0, report.foregroundActiveDays)
        assertEquals(pastEpoch, report.firstEventAtEpochMs)
        assertEquals(pastEpoch, report.lastEventAtEpochMs)
        val workout = report.eventSummaries.first { it.eventType == UsageEventType.WORKOUT_FINISHED }
        assertNull(workout.usageRateVsForegroundDays)
        assertEquals(TelemetryUsageStatus.RARE, workout.status)

        val onlyFuture = UsageTelemetryAnalytics.analyze(
            listOf(UsageEvent(UsageEventType.WORKOUT_FINISHED, futureEpoch)),
            now,
            saoPaulo,
            TelemetryWindow.ALL_TIME
        )
        assertNull(onlyFuture.firstEventAtEpochMs)
        assertNull(onlyFuture.lastEventAtEpochMs)
    }
}
