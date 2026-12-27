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
        val shouldRecord = synchronized(lock) {
            val now = elapsedTimeProvider.elapsedRealtimeMs()
            val previous = lastRecordedElapsedMs
            if (previous == null || now - previous >= DEBOUNCE_WINDOW_MS) {
                lastRecordedElapsedMs = now
                true
            } else {
                false
            }
        }
        if (shouldRecord) {
            usageTelemetry.record(UsageEventType.APP_FOREGROUND_OPENED)
        }
        return shouldRecord
    }

    companion object {
        const val DEBOUNCE_WINDOW_MS: Long = 30L * 60L * 1_000L
    }
}
