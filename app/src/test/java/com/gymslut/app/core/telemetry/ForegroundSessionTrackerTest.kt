package com.gymslut.app.core.telemetry

import com.gymslut.app.feature.workout.ElapsedTimeProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForegroundSessionTrackerTest {

    @Test
    fun debouncesRepeatedForegroundEventsWithinThirtyMinutesAndRecordsAfterWindow() = runTest {
        var elapsedMs = 1_000L
        val recorded = mutableListOf<UsageEventType>()
        val telemetry = object : UsageTelemetry {
            override val events: Flow<List<UsageEvent>> = emptyFlow()
            override val eventCount: Flow<Int> = flowOf(recorded.size)
            override suspend fun record(eventType: UsageEventType) {
                recorded += eventType
            }
            override suspend fun getAll(): List<UsageEvent> = emptyList()
            override suspend fun clearAll() {
                recorded.clear()
            }
        }
        val tracker = ForegroundSessionTracker(
            usageTelemetry = telemetry,
            elapsedTimeProvider = ElapsedTimeProvider { elapsedMs }
        )

        assertTrue(tracker.onAppForegrounded())
        assertEquals(listOf(UsageEventType.APP_FOREGROUND_OPENED), recorded)

        // Screen rotation / quick app switch inside 30 min window
        elapsedMs += ForegroundSessionTracker.DEBOUNCE_WINDOW_MS - 1L
        assertFalse(tracker.onAppForegrounded())
        assertEquals(1, recorded.size)

        // Return right at 30 min boundary
        elapsedMs += 1L
        assertTrue(tracker.onAppForegrounded())
        assertEquals(2, recorded.size)
    }

    @Test
    fun rollsBackDebounceWhenRecordThrowsOrIsCancelled() = runTest {
        var shouldFail: Throwable? = kotlinx.coroutines.CancellationException("cancelled")
        val recorded = mutableListOf<UsageEventType>()
        val telemetry = object : UsageTelemetry {
            override val events: Flow<List<UsageEvent>> = emptyFlow()
            override val eventCount: Flow<Int> = flowOf(recorded.size)
            override suspend fun record(eventType: UsageEventType) {
                shouldFail?.let {
                    shouldFail = null
                    throw it
                }
                recorded += eventType
            }
            override suspend fun getAll(): List<UsageEvent> = emptyList()
            override suspend fun clearAll() {
                recorded.clear()
            }
        }
        val tracker = ForegroundSessionTracker(
            usageTelemetry = telemetry,
            elapsedTimeProvider = ElapsedTimeProvider { 5_000L }
        )

        var threwCancel = false
        try {
            tracker.onAppForegrounded()
        } catch (_: kotlinx.coroutines.CancellationException) {
            threwCancel = true
        }
        assertTrue(threwCancel)
        assertTrue(recorded.isEmpty())

        // Subsequent call at same timestamp succeeds because debounce was rolled back
        assertTrue(tracker.onAppForegrounded())
        assertEquals(listOf(UsageEventType.APP_FOREGROUND_OPENED), recorded)

        // Second failure with RuntimeException also rolls back
        shouldFail = IllegalStateException("db error")
        val tracker2 = ForegroundSessionTracker(
            usageTelemetry = telemetry,
            elapsedTimeProvider = ElapsedTimeProvider { 10_000L }
        )
        var threwError = false
        try {
            tracker2.onAppForegrounded()
        } catch (_: IllegalStateException) {
            threwError = true
        }
        assertTrue(threwError)
        assertTrue(tracker2.onAppForegrounded())
        assertEquals(2, recorded.size)
    }
}
