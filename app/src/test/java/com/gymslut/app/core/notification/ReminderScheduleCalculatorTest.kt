package com.gymslut.app.core.notification

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class ReminderScheduleCalculatorTest {
    private val zone = ZoneId.of("America/New_York")

    @Test fun everyNDaysKeepsAnchorAcrossMonthAndYear() {
        val reminder = reminder(
            recurrence = ReminderRecurrence.EVERY_N_DAYS,
            anchor = LocalDate.parse("2026-12-17"),
            interval = 2
        )
        assertEquals(
            Instant.parse("2027-01-02T11:00:00Z"),
            ReminderScheduleCalculator.nextOccurrence(reminder, Instant.parse("2027-01-01T12:00:00Z"), zone)
        )
    }

    @Test fun weeklyUsesIsoDaysFromAnchor() {
        val reminder = reminder(
            recurrence = ReminderRecurrence.WEEKLY_DAYS,
            anchor = LocalDate.parse("2026-12-17"),
            weekdays = setOf(1, 5)
        )
        assertEquals(
            Instant.parse("2026-12-21T11:00:00Z"),
            ReminderScheduleCalculator.nextOccurrence(reminder, Instant.parse("2026-12-21T12:00:00Z"), zone)
        )
    }

    @Test fun oneTimePastReminderDoesNotReschedule() {
        val reminder = reminder(ReminderRecurrence.ONCE, LocalDate.parse("2026-12-17"))
        assertNull(ReminderScheduleCalculator.nextOccurrence(reminder, Instant.parse("2026-12-18T12:00:00Z"), zone))
    }

    @Test fun localTimeAdaptsToDst() {
        val reminder = reminder(ReminderRecurrence.DAILY, LocalDate.parse("2026-03-07"))
        assertEquals(
            Instant.parse("2026-03-08T10:00:00Z"),
            ReminderScheduleCalculator.nextOccurrence(reminder, Instant.parse("2026-03-08T05:00:00Z"), zone)
        )
    }

    private fun reminder(
        recurrence: ReminderRecurrence,
        anchor: LocalDate,
        interval: Int = 1,
        weekdays: Set<Int> = emptySet()
    ) = ReminderConfig(
        id = "test",
        title = "Test",
        message = "Test",
        domainKey = "test",
        route = "test",
        recurrence = recurrence,
        anchorDate = anchor,
        localTime = LocalTime.of(6, 0),
        weekdays = weekdays,
        intervalDays = interval
    )
}
