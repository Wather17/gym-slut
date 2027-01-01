package com.gymslut.app.core.notification

import com.gymslut.app.data.repository.ReminderRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class ReminderManagerTest {
    @Test
    fun bodyMeasurementDefaultsAreIndependentOptInAndUseExpectedRecurrences() = runBlocking {
        val repository = FakeRepository()
        val scheduler = FakeScheduler()
        val manager = ReminderManager(repository, scheduler)
        val today = LocalDate.of(2026, 12, 18)

        manager.ensureBodyMeasurementDefaults(today)
        manager.ensureBodyMeasurementDefaults(today)

        val weight = repository.entries.getValue(ReminderManager.BODY_WEIGHT_ID)
        val waist = repository.entries.getValue(ReminderManager.WAIST_MEASUREMENT_ID)
        assertFalse(weight.enabled)
        assertFalse(waist.enabled)
        assertEquals(LocalTime.of(7, 30), weight.localTime)
        assertEquals(ReminderRecurrence.EVERY_N_DAYS, weight.recurrence)
        assertEquals(2, weight.intervalDays)
        assertEquals(today, weight.anchorDate)
        assertEquals(ReminderRecurrence.WEEKLY_DAYS, waist.recurrence)
        assertEquals(setOf(today.dayOfWeek.value), waist.weekdays)
        assertTrue(weight.suppressIfSatisfiedToday)
        assertTrue(waist.suppressIfSatisfiedToday)
        assertEquals(setOf(ReminderManager.BODY_WEIGHT_ID, ReminderManager.WAIST_MEASUREMENT_ID), repository.entries.keys)
    }

    @Test
    fun academyReviewDefaultIsOptInDailyAt2000AndDoesNotInterfereWithBodyMeasurements() = runBlocking {
        val repository = FakeRepository()
        val scheduler = FakeScheduler()
        val manager = ReminderManager(repository, scheduler)
        val today = LocalDate.of(2026, 12, 19)

        manager.ensureBodyMeasurementDefaults(today)
        val first = manager.ensureAcademyReviewDefault(today)
        val second = manager.ensureAcademyReviewDefault(today.plusDays(3))

        assertEquals(first, second)
        assertEquals(ReminderManager.ACADEMY_REVIEW_ID, first.id)
        assertEquals(ReminderManager.ACADEMY_REVIEW_ID, first.domainKey)
        assertEquals("academy", first.route)
        assertEquals(ReminderRecurrence.DAILY, first.recurrence)
        assertEquals(LocalTime.of(20, 0), first.localTime)
        assertEquals(today, first.anchorDate)
        assertFalse(first.enabled)
        assertTrue(first.snoozeEnabled)
        assertFalse(first.suppressIfSatisfiedToday)
        assertEquals(
            setOf(
                ReminderManager.BODY_WEIGHT_ID,
                ReminderManager.WAIST_MEASUREMENT_ID,
                ReminderManager.ACADEMY_REVIEW_ID
            ),
            repository.entries.keys
        )
    }

    @Test
    fun recordingMeasurementTodayCancelsVisibleNotificationAndPendingSnooze() = runBlocking {
        val today = LocalDate.of(2026, 12, 18)
        val original = config().copy(snoozedUntilEpochMs = 1234L)
        val repository = FakeRepository().apply { entries[original.id] = original }
        val scheduler = FakeScheduler()

        ReminderManager(repository, scheduler).measurementSatisfiedToday(original.id, today)

        val updated = repository.entries.getValue(original.id)
        assertNull(updated.snoozedUntilEpochMs)
        assertEquals(today, updated.lastNotifiedDate)
        assertEquals(listOf(original.id), scheduler.cancelled)
        assertEquals(listOf(original.id), scheduler.cancelledNotifications)
        assertEquals(updated, scheduler.scheduled.single())
    }

    @Test
    fun recordingTodayDisablesOneTimeReminderAndDoesNothingWhenSuppressionIsOff() = runBlocking {
        val today = LocalDate.of(2026, 12, 18)
        val once = config().copy(recurrence = ReminderRecurrence.ONCE)
        val repo = FakeRepository().apply { entries[once.id] = once }
        val scheduler = FakeScheduler()
        val manager = ReminderManager(repo, scheduler)
        manager.measurementSatisfiedToday(once.id, today)
        assertFalse(repo.entries.getValue(once.id).enabled)

        val notSuppressed = config().copy(id = "other", suppressIfSatisfiedToday = false)
        repo.entries[notSuppressed.id] = notSuppressed
        manager.measurementSatisfiedToday(notSuppressed.id, today)
        assertEquals(listOf(once.id), scheduler.cancelled)
    }

    @Test
    fun clearAllCancelsAndDeletesEnabledAndDisabledReminders() = runBlocking {
        val enabled = config().copy(id = "enabled_reminder", enabled = true)
        val disabled = config().copy(id = "disabled_reminder", enabled = false)
        val repo = FakeRepository().apply {
            entries[enabled.id] = enabled
            entries[disabled.id] = disabled
        }
        val scheduler = FakeScheduler()

        ReminderManager(repo, scheduler).clearAll()

        assertTrue(repo.entries.isEmpty())
        assertEquals(setOf("enabled_reminder", "disabled_reminder"), scheduler.cancelled.toSet())
        assertEquals(setOf("enabled_reminder", "disabled_reminder"), scheduler.cancelledNotifications.toSet())
    }

    private fun config() = ReminderConfig(
        id = ReminderManager.BODY_WEIGHT_ID,
        title = "Peso",
        message = "Registre o peso",
        domainKey = ReminderManager.BODY_WEIGHT_ID,
        route = "body_weight/WEIGHT",
        recurrence = ReminderRecurrence.DAILY,
        anchorDate = LocalDate.of(2026, 1, 1),
        localTime = LocalTime.of(7, 30),
        enabled = true,
        suppressIfSatisfiedToday = true
    )

    private class FakeRepository : ReminderRepository {
        val entries = linkedMapOf<String, ReminderConfig>()
        override fun observeAll(): Flow<List<ReminderConfig>> = flowOf(entries.values.toList())
        override suspend fun get(id: String) = entries[id]
        override suspend fun getEnabled() = entries.values.filter { it.enabled }
        override suspend fun upsert(reminder: ReminderConfig) {
            entries[reminder.id] = reminder
        }
        override suspend fun delete(id: String) {
            entries.remove(id)
        }
    }

    private class FakeScheduler : ReminderScheduler {
        val scheduled = mutableListOf<ReminderConfig>()
        val cancelled = mutableListOf<String>()
        val cancelledNotifications = mutableListOf<String>()
        override suspend fun schedule(reminder: ReminderConfig) {
            scheduled += reminder
        }
        override suspend fun cancel(id: String) {
            cancelled += id
        }
        override fun cancelNotification(id: String) {
            cancelledNotifications += id
        }
        override suspend fun rescheduleAll() = Unit
        override suspend fun dispatchNow(id: String) = Unit
    }
}
