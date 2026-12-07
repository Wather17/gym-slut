package com.gymslut.app.core.cloud

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

interface CloudBackupScheduler {
    suspend fun schedulePostWorkoutBackup(): Boolean
    suspend fun syncPeriodicSchedule()
    fun cancelAll()
}

object NoOpCloudBackupScheduler : CloudBackupScheduler {
    override suspend fun schedulePostWorkoutBackup(): Boolean = false
    override suspend fun syncPeriodicSchedule() = Unit
    override fun cancelAll() = Unit
}

@Singleton
class WorkManagerCloudBackupScheduler internal constructor(
    private val workManager: WorkManager,
    private val credentialsStore: R2CredentialsStore,
    private val preferencesStore: CloudBackupPreferencesStore
) : CloudBackupScheduler {

    @Inject
    constructor(
        @ApplicationContext context: Context,
        credentialsStore: R2CredentialsStore,
        preferencesStore: CloudBackupPreferencesStore
    ) : this(
        workManager = WorkManager.getInstance(context),
        credentialsStore = credentialsStore,
        preferencesStore = preferencesStore
    )

    override suspend fun schedulePostWorkoutBackup(): Boolean {
        val config = credentialsStore.getConfig() ?: return false
        val settings = preferencesStore.getSettings()
        if (!settings.autoBackupEnabled || config.bucketName.isBlank()) return false

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(
                if (settings.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
            )
            .build()

        val request = OneTimeWorkRequestBuilder<CloudBackupWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        workManager.enqueueUniqueWork(
            POST_WORKOUT_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
        return true
    }

    override suspend fun syncPeriodicSchedule() {
        val config = credentialsStore.getConfig()
        val settings = preferencesStore.getSettings()
        if (config == null || !settings.autoBackupEnabled) {
            cancelAll()
            return
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(
                if (settings.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
            )
            .setRequiresBatteryNotLow(true)
            .build()

        val request = PeriodicWorkRequestBuilder<CloudBackupWorker>(24, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()

        workManager.enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )

        val pendingPostWorkout = withContext(Dispatchers.IO) {
            runCatching {
                workManager.getWorkInfosForUniqueWork(POST_WORKOUT_WORK_NAME).get()
            }.getOrNull().orEmpty()
        }
        if (pendingPostWorkout.any { it.state == WorkInfo.State.ENQUEUED }) {
            schedulePostWorkoutBackup()
        }
    }

    override fun cancelAll() {
        workManager.cancelUniqueWork(POST_WORKOUT_WORK_NAME)
        workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
    }

    companion object {
        const val POST_WORKOUT_WORK_NAME = "gym_slut_cloud_backup_post_workout"
        const val PERIODIC_WORK_NAME = "gym_slut_cloud_backup_periodic"
    }
}
