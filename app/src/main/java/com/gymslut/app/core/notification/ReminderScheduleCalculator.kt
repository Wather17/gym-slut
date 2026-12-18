package com.gymslut.app.core.notification

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class ReminderRecurrence { ONCE, DAILY, WEEKLY_DAYS, EVERY_N_DAYS }

data class ReminderConfig(
    val id: String,
    val title: String,
    val message: String,
    val domainKey: String,
    val route: String,
    val recurrence: ReminderRecurrence,
    val anchorDate: LocalDate,
    val localTime: LocalTime,
    val weekdays: Set<Int> = emptySet(),
    val intervalDays: Int = 1,
    val enabled: Boolean = true,
    val snoozeEnabled: Boolean = false,
    val suppressIfSatisfiedToday: Boolean = false,
    val snoozedUntilEpochMs: Long? = null,
    val lastNotifiedDate: LocalDate? = null
) {
    init {
        require(id.isNotBlank())
        require(domainKey.isNotBlank())
        require(intervalDays >= 1)
        require(weekdays.all { it in 1..7 })
        if (recurrence == ReminderRecurrence.WEEKLY_DAYS) require(weekdays.isNotEmpty())
    }
}

object ReminderScheduleCalculator {
    fun nextOccurrence(
        reminder: ReminderConfig,
        now: Instant,
        zone: ZoneId
    ): Instant? {
        if (!reminder.enabled) return null
        val today = now.atZone(zone).toLocalDate()
        val todayOccurrence = occurrenceOnOrAfter(reminder, today, zone)
        if (todayOccurrence != null && !todayOccurrence.isAfter(now)) {
            if (reminder.recurrence == ReminderRecurrence.ONCE) {
                return todayOccurrence.takeUnless { reminder.lastNotifiedDate == reminder.anchorDate }
            }
            if (reminder.lastNotifiedDate == today) return nextDateOccurrence(reminder, today.plusDays(1), zone)
            // A missed regular occurrence is still eligible on its original local civil day.
            return todayOccurrence
        }
        return todayOccurrence ?: nextDateOccurrence(reminder, today.plusDays(1), zone)
    }

    fun isOccurrenceOnDate(reminder: ReminderConfig, date: LocalDate): Boolean =
        occurrenceOnOrAfter(reminder, date, ZoneId.of("UTC"))?.let { date == it.atZone(ZoneId.of("UTC")).toLocalDate() } == true

    fun snoozeUntil(now: Instant, minutes: Int): Instant {
        require(minutes in setOf(15, 30, 60))
        return now.plus(minutes.toLong(), ChronoUnit.MINUTES)
    }

    private fun occurrenceOnOrAfter(reminder: ReminderConfig, date: LocalDate, zone: ZoneId): Instant? {
        val candidate = when (reminder.recurrence) {
            ReminderRecurrence.ONCE -> reminder.anchorDate
                .takeIf { it >= date && reminder.lastNotifiedDate != it }
            ReminderRecurrence.DAILY -> maxOf(date, reminder.anchorDate)
            ReminderRecurrence.WEEKLY_DAYS -> generateSequence(maxOf(date, reminder.anchorDate)) { it.plusDays(1) }
                .firstOrNull { it.dayOfWeek.value in reminder.weekdays }
            ReminderRecurrence.EVERY_N_DAYS -> {
                val start = maxOf(date, reminder.anchorDate)
                val offset = ChronoUnit.DAYS.between(reminder.anchorDate, start)
                reminder.anchorDate.plusDays(((offset + reminder.intervalDays - 1) / reminder.intervalDays) * reminder.intervalDays)
            }
        } ?: return null
        return LocalDateTime.of(candidate, reminder.localTime).atZone(zone).toInstant()
    }

    private fun nextDateOccurrence(reminder: ReminderConfig, date: LocalDate, zone: ZoneId): Instant? {
        val candidate = when (reminder.recurrence) {
            ReminderRecurrence.ONCE -> return null
            ReminderRecurrence.DAILY -> maxOf(date, reminder.anchorDate)
            ReminderRecurrence.WEEKLY_DAYS -> generateSequence(maxOf(date, reminder.anchorDate)) { it.plusDays(1) }
                .firstOrNull { it.dayOfWeek.value in reminder.weekdays }
            ReminderRecurrence.EVERY_N_DAYS -> {
                val start = maxOf(date, reminder.anchorDate)
                val offset = ChronoUnit.DAYS.between(reminder.anchorDate, start)
                reminder.anchorDate.plusDays(((offset + reminder.intervalDays - 1) / reminder.intervalDays) * reminder.intervalDays)
            }
        } ?: return null
        return LocalDateTime.of(candidate, reminder.localTime).atZone(zone).toInstant()
    }
}
