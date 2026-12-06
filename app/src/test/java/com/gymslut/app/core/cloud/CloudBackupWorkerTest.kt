package com.gymslut.app.core.cloud

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CloudBackupWorkerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var credentialsStore: R2CredentialsStore
    private lateinit var fakeClient: FakeCloudBackupClient
    private lateinit var manager: CloudBackupManager

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        credentialsStore = R2CredentialsStore(InMemorySharedPreferences(), PassThroughCipher())
        credentialsStore.saveConfig(
            R2Config("acc123", "valid-bucket", "AK", "SK")
        )
        fakeClient = FakeCloudBackupClient()
        manager = CloudBackupManager(
            cacheRootDir = tempFolder.newFolder("cache"),
            credentialsStore = credentialsStore,
            cloudClient = fakeClient,
            backupRepository = FakeBackupRepository(),
            preferencesStore = InMemoryCloudBackupPreferencesStore(),
            clockEpochMs = { 1_796_558_400_000L }
        )
    }

    private fun buildWorker(runAttemptCount: Int = 0): CloudBackupWorker {
        val factory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters
            ): ListenableWorker = CloudBackupWorker(appContext, workerParameters, manager)
        }
        return TestListenableWorkerBuilder<CloudBackupWorker>(context)
            .setWorkerFactory(factory)
            .setRunAttemptCount(runAttemptCount)
            .build()
    }

    @Test
    fun `doWork returns success on upload ok`() = runTest {
        val result = buildWorker().doWork()
        assertEquals(ListenableWorker.Result.success(), result)
    }

    @Test
    fun `doWork retries on transient NETWORK or SERVER errors up to max attempts`() = runTest {
        fakeClient.uploadException = CloudBackupException(CloudBackupErrorCategory.NETWORK, "timeout")
        assertEquals(ListenableWorker.Result.retry(), buildWorker(runAttemptCount = 0).doWork())

        fakeClient.uploadException = CloudBackupException(CloudBackupErrorCategory.SERVER, "503", 503)
        assertEquals(ListenableWorker.Result.retry(), buildWorker(runAttemptCount = 3).doWork())
        assertEquals(
            ListenableWorker.Result.failure(),
            buildWorker(runAttemptCount = CloudBackupWorker.MAX_RETRY_ATTEMPTS).doWork()
        )
    }

    @Test
    fun `doWork fails immediately on AUTH or INVALID_CONFIG`() = runTest {
        fakeClient.uploadException = CloudBackupException(CloudBackupErrorCategory.AUTH, "403", 403)
        assertEquals(ListenableWorker.Result.failure(), buildWorker().doWork())

        credentialsStore.clearConfig()
        assertEquals(ListenableWorker.Result.failure(), buildWorker().doWork())
    }

    @Test(expected = CancellationException::class)
    fun `doWork rethrows CancellationException`() = runTest {
        fakeClient.uploadException = CancellationException("cancelled")
        buildWorker().doWork()
    }
}
