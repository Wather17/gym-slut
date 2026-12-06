package com.gymslut.app.core.cloud

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException

@HiltWorker
class CloudBackupWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val cloudBackupManager: CloudBackupManager
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            cloudBackupManager.uploadBackupNow()
            Result.success()
        } catch (e: CloudBackupException) {
            when (e.category) {
                CloudBackupErrorCategory.NETWORK,
                CloudBackupErrorCategory.SERVER -> {
                    if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
                        Result.retry()
                    } else {
                        Result.failure()
                    }
                }

                CloudBackupErrorCategory.AUTH,
                CloudBackupErrorCategory.INVALID_CONFIG,
                CloudBackupErrorCategory.NOT_FOUND,
                CloudBackupErrorCategory.UNKNOWN -> Result.failure()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            Result.failure()
        }
    }

    companion object {
        const val MAX_RETRY_ATTEMPTS = 4
    }
}
