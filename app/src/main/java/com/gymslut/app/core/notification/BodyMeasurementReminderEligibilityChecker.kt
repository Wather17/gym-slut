package com.gymslut.app.core.notification

import com.gymslut.app.data.repository.BodyWeightRepository
import com.gymslut.app.data.repository.WaistMeasurementRepository
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

class BodyWeightReminderEligibilityChecker @Inject constructor(
    private val repository: BodyWeightRepository
) : ReminderEligibilityChecker {
    override val domainKey = ReminderManager.BODY_WEIGHT_ID

    override suspend fun isEligibleToNotify(reminder: ReminderConfig, targetDate: LocalDate): Boolean {
        if (!reminder.suppressIfSatisfiedToday) return true
        val zone = ZoneId.systemDefault()
        val start = targetDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = targetDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return !repository.hasMeasurementInRange(start, end)
    }
}

class WaistReminderEligibilityChecker @Inject constructor(
    private val repository: WaistMeasurementRepository
) : ReminderEligibilityChecker {
    override val domainKey = ReminderManager.WAIST_MEASUREMENT_ID

    override suspend fun isEligibleToNotify(reminder: ReminderConfig, targetDate: LocalDate): Boolean {
        if (!reminder.suppressIfSatisfiedToday) return true
        val zone = ZoneId.systemDefault()
        val start = targetDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = targetDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return !repository.hasMeasurementInRange(start, end)
    }
}
