package com.gymslut.app.core.notification

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import com.gymslut.app.core.time.CurrentTimeProvider
import com.gymslut.app.data.repository.ReminderRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReminderWorkersTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun dispatchWorker_doesNotTriggerRegularReminderBeforeScheduledLocalTime() = runTest {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.of(2026, 12, 20)
        val reminder = ReminderConfig(
            id = "academy_review",
            title = "Academia",
            message = "Revisar",
            domainKey = "academy_review",
            route = "academy",
            recurrence = ReminderRecurrence.DAILY,
            anchorDate = today,
            localTime = LocalTime.of(20, 0),
            enabled = true
        )
        val repo = InMemoryReminderRepository(reminder)
        val scheduler = RecordingReminderScheduler()
        val checker = RecordingEligibilityChecker("academy_review")

        // 06:00 is before 20:00 on the same local date
        val morningInstant = today.atTime(6, 0).atZone(zone).toInstant()
        val morningWorker = buildDispatchWorker(reminder.id, repo, scheduler, checker, morningInstant)
        assertEquals(ListenableWorker.Result.success(), morningWorker.doWork())
        assertEquals(0, checker.calls)
        assertNull(repo.entries.getValue(reminder.id).lastNotifiedDate)
        assertEquals(1, scheduler.scheduled.size)

        // 20:05 is at/after 20:00 on the same local date
        val eveningInstant = today.atTime(20, 5).atZone(zone).toInstant()
        val eveningWorker = buildDispatchWorker(reminder.id, repo, scheduler, checker, eveningInstant)
        assertEquals(ListenableWorker.Result.success(), eveningWorker.doWork())
        assertEquals(1, checker.calls)
        assertEquals(today, repo.entries.getValue(reminder.id).lastNotifiedDate)
    }

    @Test
    fun rescheduleWorker_rethrowsCancellationAndRetriesOtherErrors() = runTest {
        val cancelingScheduler = RecordingReminderScheduler(throwable = CancellationException("cancelled"))
        val cancelingWorker = buildRescheduleWorker(cancelingScheduler)
        var cancelled = false
        try {
            cancelingWorker.doWork()
        } catch (_: CancellationException) {
            cancelled = true
        }
        assertTrue(cancelled)

        val failingScheduler = RecordingReminderScheduler(throwable = IllegalStateException("boom"))
        val failingWorker = buildRescheduleWorker(failingScheduler)
        assertEquals(ListenableWorker.Result.retry(), failingWorker.doWork())
    }

    private fun buildDispatchWorker(
        reminderId: String,
        repo: ReminderRepository,
        scheduler: ReminderScheduler,
        checker: ReminderEligibilityChecker,
        now: Instant
    ): ReminderDispatchWorker {
        val factory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters
            ): ListenableWorker = ReminderDispatchWorker(
                context = appContext,
                params = workerParameters,
                repository = repo,
                scheduler = scheduler,
                checkers = setOf(checker),
                currentTimeProvider = object : CurrentTimeProvider {
                    override fun nowInstant(): Instant = now
                }
            )
        }
        return TestListenableWorkerBuilder<ReminderDispatchWorker>(context)
            .setWorkerFactory(factory)
            .setInputData(workDataOf(ReminderDispatchWorker.KEY_ID to reminderId))
            .build()
    }

    private fun buildRescheduleWorker(scheduler: ReminderScheduler): ReminderRescheduleWorker {
        val factory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters
            ): ListenableWorker = ReminderRescheduleWorker(
                context = appContext,
                params = workerParameters,
                scheduler = scheduler
            )
        }
        return TestListenableWorkerBuilder<ReminderRescheduleWorker>(context)
            .setWorkerFactory(factory)
            .build()
    }

    private class InMemoryReminderRepository(initial: ReminderConfig) : ReminderRepository {
        val entries = linkedMapOf(initial.id to initial)
        override fun observeAll(): Flow<List<ReminderConfig>> = flowOf(entries.values.toList())
        override suspend fun get(id: String): ReminderConfig? = entries[id]
        override suspend fun getEnabled(): List<ReminderConfig> = entries.values.filter { it.enabled }
        override suspend fun upsert(reminder: ReminderConfig) {
            entries[reminder.id] = reminder
        }
        override suspend fun delete(id: String) {
            entries.remove(id)
        }
    }

    private class RecordingReminderScheduler(
        private val throwable: Throwable? = null
    ) : ReminderScheduler {
        val scheduled = mutableListOf<ReminderConfig>()
        override suspend fun schedule(reminder: ReminderConfig) {
            scheduled += reminder
        }
        override suspend fun cancel(id: String) = Unit
        override fun cancelNotification(id: String) = Unit
        override suspend fun rescheduleAll() {
            throwable?.let { throw it }
        }
        override suspend fun dispatchNow(id: String) = Unit
    }

    private class RecordingEligibilityChecker(
        override val domainKey: String
    ) : ReminderEligibilityChecker {
        var calls: Int = 0
        override suspend fun isEligibleToNotify(reminder: ReminderConfig, today: LocalDate): Boolean {
            calls++
            return false
        }
    }
}
