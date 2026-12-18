package com.gymslut.app.core.notification

import java.time.LocalDate

interface ReminderEligibilityChecker {
    val domainKey: String
    suspend fun isEligibleToNotify(reminder: ReminderConfig, targetDate: LocalDate): Boolean
}
