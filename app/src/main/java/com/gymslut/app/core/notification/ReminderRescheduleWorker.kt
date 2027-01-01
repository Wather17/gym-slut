package com.gymslut.app.core.notification

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException

@HiltWorker
class ReminderRescheduleWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val scheduler: ReminderScheduler
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        scheduler.rescheduleAll()
        Result.success()
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: Exception) {
        Result.retry()
    }
}
