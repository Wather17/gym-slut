package com.gymslut.app.core.notification

import android.os.SystemClock
import javax.inject.Inject
import javax.inject.Singleton

/** Limits notification reposts to avoid a delete-intent loop on buggy OEM builds. */
class NotificationRepostGuard(
    private val nowMillis: () -> Long = SystemClock::elapsedRealtime,
    private val maxReposts: Int = 3,
    private val windowMillis: Long = 5_000L
) {
    private val repostTimes = ArrayDeque<Long>()
    private var allowedRepostCount = 0

    @Synchronized
    fun repostCount(): Int = allowedRepostCount

    @Synchronized
    fun allowRepost(): Boolean {
        val now = nowMillis()
        while (repostTimes.isNotEmpty() && now - repostTimes.first() >= windowMillis) {
            repostTimes.removeFirst()
        }
        if (repostTimes.size >= maxReposts) return false
        repostTimes.addLast(now)
        allowedRepostCount++
        return true
    }

    @Synchronized
    fun reset() {
        repostTimes.clear()
        allowedRepostCount = 0
    }
}

@Singleton
class WorkoutNotificationRepostGuard @Inject constructor() {
    val guard = NotificationRepostGuard()
}
