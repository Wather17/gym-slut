package com.gymslut.app.core.cloud

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CloudBackupSchedulerTest {

    private lateinit var workManager: WorkManager
    private lateinit var credentialsStore: R2CredentialsStore
    private lateinit var prefsStore: InMemoryCloudBackupPreferencesStore
    private lateinit var scheduler: WorkManagerCloudBackupScheduler

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val config = Configuration.Builder().build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
        workManager = WorkManager.getInstance(context)
        credentialsStore = R2CredentialsStore(InMemorySharedPreferences(), PassThroughCipher())
        prefsStore = InMemoryCloudBackupPreferencesStore()
        scheduler = WorkManagerCloudBackupScheduler(workManager, credentialsStore, prefsStore)
    }

    @Test
    fun `schedulePostWorkoutBackup enqueues only when configured and autoBackupEnabled`() = runTest {
        scheduler.schedulePostWorkoutBackup()
        assertTrue(
            workManager.getWorkInfosForUniqueWork(WorkManagerCloudBackupScheduler.POST_WORKOUT_WORK_NAME)
                .get().isEmpty()
        )

        credentialsStore.saveConfig(R2Config("acc123", "valid-bucket", "AK", "SK"))
        prefsStore.setAutoBackupEnabled(false)
        scheduler.schedulePostWorkoutBackup()
        assertTrue(
            workManager.getWorkInfosForUniqueWork(WorkManagerCloudBackupScheduler.POST_WORKOUT_WORK_NAME)
                .get().isEmpty()
        )

        prefsStore.setAutoBackupEnabled(true)
        scheduler.schedulePostWorkoutBackup()
        val infos = workManager
            .getWorkInfosForUniqueWork(WorkManagerCloudBackupScheduler.POST_WORKOUT_WORK_NAME)
            .get()
        assertEquals(1, infos.size)
        assertEquals(WorkInfo.State.ENQUEUED, infos[0].state)
        assertEquals(NetworkType.UNMETERED, infos[0].constraints.requiredNetworkType)
        assertFalse(infos[0].constraints.requiresBatteryNotLow())
    }

    @Test
    fun `syncPeriodicSchedule enqueues periodic work and cancels when disconnected`() = runTest {
        credentialsStore.saveConfig(R2Config("acc123", "valid-bucket", "AK", "SK"))
        scheduler.syncPeriodicSchedule()
        val infos = workManager
            .getWorkInfosForUniqueWork(WorkManagerCloudBackupScheduler.PERIODIC_WORK_NAME)
            .get()
        assertEquals(1, infos.size)
        assertEquals(WorkInfo.State.ENQUEUED, infos[0].state)
        assertEquals(NetworkType.UNMETERED, infos[0].constraints.requiredNetworkType)
        assertTrue(infos[0].constraints.requiresBatteryNotLow())

        credentialsStore.clearConfig()
        scheduler.syncPeriodicSchedule()
        val afterCancel = workManager
            .getWorkInfosForUniqueWork(WorkManagerCloudBackupScheduler.PERIODIC_WORK_NAME)
            .get()
        assertTrue(afterCancel.isEmpty() || afterCancel[0].state == WorkInfo.State.CANCELLED)
    }

    @Test
    fun `syncPeriodicSchedule updates pending post-workout work constraints when wifiOnly changes`() = runTest {
        credentialsStore.saveConfig(R2Config("acc123", "valid-bucket", "AK", "SK"))
        prefsStore.setAutoBackupEnabled(true)
        prefsStore.setWifiOnly(true)
        scheduler.schedulePostWorkoutBackup()

        val initial = workManager
            .getWorkInfosForUniqueWork(WorkManagerCloudBackupScheduler.POST_WORKOUT_WORK_NAME)
            .get()
        assertEquals(NetworkType.UNMETERED, initial[0].constraints.requiredNetworkType)

        prefsStore.setWifiOnly(false)
        scheduler.syncPeriodicSchedule()

        val updated = workManager
            .getWorkInfosForUniqueWork(WorkManagerCloudBackupScheduler.POST_WORKOUT_WORK_NAME)
            .get()
        assertEquals(1, updated.size)
        assertEquals(NetworkType.CONNECTED, updated[0].constraints.requiredNetworkType)
    }
}
