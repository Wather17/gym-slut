package com.gymslut.app.data.repository

import com.gymslut.app.core.notification.ReminderRecurrence
import com.gymslut.app.data.local.entity.ReminderEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class ReminderRepositoryMappingTest {

    @Test
    fun toConfig_usesSafeFallbackForCorruptRecurrenceAndLocalTime() {
        val entity = ReminderEntity(
            id = "legacy",
            title = "Legacy",
            message = "Check",
            domainKey = "body_weight",
            route = "body_weight/WEIGHT",
            recurrence = "UNKNOWN_RECURRENCE",
            anchorDateEpochDay = LocalDate.of(2026, 12, 20).toEpochDay(),
            localTime = "25:99",
            weekdays = "1,3,5",
            intervalDays = 2,
            enabled = true,
            snoozeEnabled = true,
            suppressIfSatisfiedToday = false,
            snoozedUntilEpochMs = null,
            lastNotifiedDateEpochDay = null
        )

        val config = entity.toConfig()

        assertEquals(ReminderRecurrence.DAILY, config.recurrence)
        assertEquals(LocalTime.of(9, 0), config.localTime)
        assertEquals(setOf(1, 3, 5), config.weekdays)
        assertEquals(2, config.intervalDays)
    }
}
