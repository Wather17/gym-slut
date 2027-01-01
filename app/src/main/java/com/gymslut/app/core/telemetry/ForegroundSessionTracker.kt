package com.gymslut.app.core.telemetry

import com.gymslut.app.feature.workout.ElapsedTimeProvider
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tracks debounced foreground app opens with zero polling, WakeLocks, or extra dependencies.
 */
@Singleton
class ForegroundSessionTracker @Inject constructor(
    private val usageTelemetry: UsageTelemetry,
    private val elapsedTimeProvider: ElapsedTimeProvider
) {
    private val lock = Any()
    private var lastRecordedElapsedMs: Long? = null

    suspend fun onAppForegrounded(): Boolean {
        val (shouldRecord, recordedAt, previous) = synchronized(lock) {
            val now = elapsedTimeProvider.elapsedRealtimeMs()
            val prev = lastRecordedElapsedMs
            if (prev == null || now - prev >= DEBOUNCE_WINDOW_MS) {
                lastRecordedElapsedMs = now
                Triple(true, now, prev)
            } else {
                Triple(false, now, prev)
            }
        }
        if (shouldRecord) {
            try {
                usageTelemetry.record(UsageEventType.APP_FOREGROUND_OPENED)
            } catch (t: Throwable) {
                synchronized(lock) {
                    if (lastRecordedElapsedMs == recordedAt) {
                        lastRecordedElapsedMs = previous
                    }
                }
                throw t
            }
        }
        return shouldRecord
    }

    companion object {
        const val DEBOUNCE_WINDOW_MS: Long = 30L * 60L * 1_000L
    }
}
