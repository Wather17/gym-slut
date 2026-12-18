package com.gymslut.app.core.notification

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WorkoutNotificationBootReceiverTest {
    private lateinit var context: Context
    private lateinit var workManager: WorkManager

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().build())
        workManager = WorkManager.getInstance(context)
    }

    @Test
    fun bootAndPackageReplacementEnqueueOneRestoreWorker() {
        val receiver = WorkoutNotificationBootReceiver()
        receiver.onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        receiver.onReceive(context, Intent(Intent.ACTION_MY_PACKAGE_REPLACED))

        val work = workManager
            .getWorkInfosForUniqueWork(WorkoutNotificationRestoreWorker.UNIQUE_WORK_NAME)
            .get()
        assertEquals(1, work.size)
        assertTrue(work.single().tags.any { it.contains(WorkoutNotificationRestoreWorker::class.java.simpleName) })
    }

    @Test
    fun unrelatedBroadcastDoesNotEnqueueRestoreWorker() {
        WorkoutNotificationBootReceiver().onReceive(context, Intent(Intent.ACTION_AIRPLANE_MODE_CHANGED))

        assertTrue(
            workManager.getWorkInfosForUniqueWork(WorkoutNotificationRestoreWorker.UNIQUE_WORK_NAME)
                .get().isEmpty()
        )
    }
}
