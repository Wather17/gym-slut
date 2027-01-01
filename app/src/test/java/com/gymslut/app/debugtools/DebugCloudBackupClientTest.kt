package com.gymslut.app.debugtools

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.core.cloud.CloudBackupErrorCategory
import com.gymslut.app.core.cloud.CloudBackupException
import com.gymslut.app.core.cloud.CloudBackupManager
import com.gymslut.app.core.cloud.CloudBackupScheduler
import com.gymslut.app.core.cloud.FakeBackupRepository
import com.gymslut.app.core.cloud.InMemoryCloudBackupPreferencesStore
import com.gymslut.app.core.cloud.InMemorySharedPreferences
import com.gymslut.app.core.cloud.PassThroughCipher
import com.gymslut.app.core.cloud.R2Config
import com.gymslut.app.core.cloud.R2CredentialsStore
import com.gymslut.app.core.cloud.R2S3Client
import com.gymslut.app.core.notification.RestAlertNotifier
import com.gymslut.app.core.notification.RestTimerServiceController
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import com.gymslut.app.core.time.CurrentDateProvider
import com.gymslut.app.data.local.GymSlutDatabase
import com.gymslut.app.data.repository.RoomBodyWeightRepository
import com.gymslut.app.data.repository.RoomWaistMeasurementRepository
import com.gymslut.app.feature.workout.RestTimerSessionManager
import com.gymslut.app.feature.workout.SystemElapsedTimeProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DebugCloudBackupClientTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var cacheDir: File
    private lateinit var overrideStore: DebugCloudBackupOverrideStore
    private lateinit var debugClient: DebugCloudBackupClient
    private lateinit var db: GymSlutDatabase

    private val sampleConfig = R2Config(
        accountId = "debugmockaccount",
        bucketName = "gymslut-debug-mock",
        accessKeyId = "SENTINEL_ACCESS_KEY_999",
        secretAccessKey = "SENTINEL_SECRET_KEY_999",
        keyPrefix = "gymslut-debug/"
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        cacheDir = tempFolder.newFolder("cache")
        overrideStore = DebugCloudBackupOverrideStore(InMemorySharedPreferences())
        debugClient = DebugCloudBackupClient(
            cacheRootDir = cacheDir,
            realClient = R2S3Client(),
            overrideStore = overrideStore,
            ioDispatcher = testDispatcher
        )
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GymSlutDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(Runnable::run)
            .setTransactionExecutor(Runnable::run)
            .build()
    }

    @After
    fun teardown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun createTimerManager(prefsRepo: PreferencesRepository): RestTimerSessionManager {
        val notifier = object : RestAlertNotifier {
            override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) = Unit
            override fun cancelNotification() = Unit
        }
        val controller = object : RestTimerServiceController {
            override fun start() = Unit
            override fun stop() = Unit
        }
        return RestTimerSessionManager(
            elapsedTimeProvider = SystemElapsedTimeProvider(),
            preferencesRepository = prefsRepo,
            restAlertNotifier = notifier,
            serviceController = controller
        )
    }

    @Test
    fun `MOCK_SUCCESS supports full offline lifecycle and clearFakeBucket`() = runTest {
        overrideStore.setMode(DebugCloudBackupMode.MOCK_SUCCESS)
        debugClient.testConnection(sampleConfig)

        val uploadFile = tempFolder.newFile("backup.zip")
        uploadFile.writeBytes("MOCK-ZIP-CONTENT".toByteArray())
        val key = "gymslut-debug/gym-slut-backup-2026-12-06-120000.zip"

        debugClient.uploadObject(sampleConfig, key, uploadFile)
        assertEquals(1, debugClient.countFakeSnapshots())

        val list = debugClient.listObjects(sampleConfig, "gymslut-debug/")
        assertEquals(1, list.size)
        assertEquals(key, list[0].key)

        val downloaded = tempFolder.newFile("restored.zip")
        downloaded.delete()
        debugClient.downloadObject(sampleConfig, key, downloaded)
        assertEquals("MOCK-ZIP-CONTENT", downloaded.readText())

        debugClient.deleteObject(sampleConfig, key)
        assertEquals(0, debugClient.countFakeSnapshots())

        debugClient.uploadObject(sampleConfig, key, uploadFile)
        assertEquals(1, debugClient.countFakeSnapshots())
        debugClient.clearFakeBucket()
        assertEquals(0, debugClient.countFakeSnapshots())
    }

    @Test
    fun `MOCK_NETWORK_ERROR and MOCK_AUTH_ERROR throw expected CloudBackupException`() = runTest {
        overrideStore.setMode(DebugCloudBackupMode.MOCK_NETWORK_ERROR)
        val netErr = runCatching { debugClient.testConnection(sampleConfig) }
            .exceptionOrNull() as CloudBackupException
        assertEquals(CloudBackupErrorCategory.NETWORK, netErr.category)

        overrideStore.setMode(DebugCloudBackupMode.MOCK_AUTH_ERROR)
        val authErr = runCatching { debugClient.testConnection(sampleConfig) }
            .exceptionOrNull() as CloudBackupException
        assertEquals(CloudBackupErrorCategory.AUTH, authErr.category)
        assertEquals(403, authErr.httpStatusCode)
    }

    @Test
    fun `formatActiveOverridesBanner includes cloud override when not REAL`() {
        val banner = formatActiveOverridesBanner(
            simulatedDate = LocalDate.of(2026, 12, 6),
            timerOverrideSeconds = null,
            cloudMode = DebugCloudBackupMode.MOCK_SUCCESS
        )!!
        assertTrue(banner.contains("Nuvem: MOCK OK"))
        assertTrue(banner.contains("Data:"))
    }

    @Test
    fun `diagnostics snapshot and clipboard report show cloud info and NEVER leak secrets`() = runTest {
        val credentialsStore = R2CredentialsStore(InMemorySharedPreferences(), PassThroughCipher())
        credentialsStore.saveConfig(sampleConfig)
        overrideStore.setMode(DebugCloudBackupMode.MOCK_SUCCESS)
        val cloudPrefs = InMemoryCloudBackupPreferencesStore()
        val prefsRepo = SimplePrefsRepo()

        val repo = DebugDiagnosticsRepository(
            backupDao = db.backupDao(),
            preferencesRepository = prefsRepo,
            restTimerSessionManager = createTimerManager(prefsRepo),
            r2CredentialsStore = credentialsStore,
            cloudPreferencesStore = cloudPrefs,
            cloudOverrideStore = overrideStore,
            debugCloudClient = debugClient
        )

        val snapshot = repo.loadSnapshot()
        assertTrue(snapshot.cloud.configured)
        assertTrue(snapshot.cloud.bucketAndPrefix.contains("gymslut-debug-mock"))
        assertEquals("MOCK_SUCCESS", snapshot.cloud.modeLabel)

        val report = snapshot.formatAsClipboardReport()
        assertTrue(report.contains("Nuvem (R2):"))
        assertTrue(report.contains("gymslut-debug-mock"))
        assertFalse(report.contains("SENTINEL_ACCESS_KEY_999"))
        assertFalse(report.contains("SENTINEL_SECRET_KEY_999"))
    }

    @Test
    fun `DebugToolsViewModel cloud actions update mode, credentials, direct sync, worker and cleanup`() = runTest(testDispatcher) {
        val credentialsStore = R2CredentialsStore(InMemorySharedPreferences(), PassThroughCipher())
        val cloudPrefs = InMemoryCloudBackupPreferencesStore()
        val manager = CloudBackupManager(
            cacheRootDir = cacheDir,
            credentialsStore = credentialsStore,
            cloudClient = debugClient,
            backupRepository = FakeBackupRepository(),
            preferencesStore = cloudPrefs,
            clockEpochMs = { 1_796_558_400_000L }
        )
        var workerEnqueued = 0
        var allowEnqueue = true
        var schedulerCancelled = 0
        val scheduler = object : CloudBackupScheduler {
            override suspend fun schedulePostWorkoutBackup(): Boolean {
                if (!allowEnqueue) return false
                workerEnqueued++
                return true
            }

            override suspend fun syncPeriodicSchedule() = Unit
            override fun cancelAll() {
                schedulerCancelled++
            }
        }
        val prefsRepo = SimplePrefsRepo()
        val timerManager = createTimerManager(prefsRepo)
        val dateProvider = CurrentDateProvider { LocalDate.of(2026, 12, 6) }
        val dateStore = DebugDateOverrideStore.inMemory()
        val timerStore = DebugTimerOverrideStore.inMemory()
        val dataManager = DebugDataManager(
            backupDao = db.backupDao(),
            preferencesRepository = prefsRepo,
            currentDateProvider = dateProvider,
            restTimerSessionManager = timerManager,
            datasetGenerator = DebugMockDatasetGenerator(),
            simulatedWeightStore = DebugSimulatedWeightStore.inMemory(),
            simulatedWaistStore = DebugSimulatedWaistStore.inMemory(),
            debugCloudBackupClient = debugClient,
            r2CredentialsStore = credentialsStore,
            cloudBackupPreferencesStore = cloudPrefs,
            cloudBackupScheduler = scheduler,
            ioDispatcher = testDispatcher
        )
        val diagRepo = DebugDiagnosticsRepository(
            backupDao = db.backupDao(),
            preferencesRepository = prefsRepo,
            restTimerSessionManager = timerManager,
            r2CredentialsStore = credentialsStore,
            cloudPreferencesStore = cloudPrefs,
            cloudOverrideStore = overrideStore,
            debugCloudClient = debugClient,
            ioDispatcher = testDispatcher
        )
        val alertNotifier = object : RestAlertNotifier {
            override fun notifyRestFinished(exerciseName: String, vibrate: Boolean) = Unit
            override fun cancelNotification() = Unit
        }

        val viewModel = DebugToolsViewModel(
            diagnosticsRepository = diagRepo,
            debugDataManager = dataManager,
            dateOverrideStore = dateStore,
            timerOverrideStore = timerStore,
            weightSimulator = DebugWeightSimulator(
                RoomBodyWeightRepository(db.bodyWeightDao()),
                dateProvider,
                DebugSimulatedWeightStore.inMemory()
            ),
            waistSimulator = DebugWaistSimulator(
                RoomWaistMeasurementRepository(db.waistMeasurementDao()),
                dateProvider,
                DebugSimulatedWaistStore.inMemory()
            ),
            restTimerSessionManager = timerManager,
            restAlertNotifier = alertNotifier,
            preferencesRepository = prefsRepo,
            cloudOverrideStore = overrideStore,
            debugCloudClient = debugClient,
            r2CredentialsStore = credentialsStore,
            cloudBackupManager = manager,
            cloudBackupScheduler = scheduler,
            ioDispatcher = testDispatcher
        )
        advanceUntilIdle()

        viewModel.applyMockCloudCredentials()
        awaitNotBusy(viewModel)
        assertEquals(DebugCloudBackupMode.MOCK_SUCCESS, viewModel.uiState.value.cloudBackupMode)
        assertEquals(DebugToolsViewModel.MOCK_BUCKET_NAME, credentialsStore.getConfig()?.bucketName)

        viewModel.runCloudBackupDirect()
        awaitNotBusy(viewModel)
        assertEquals(1, debugClient.countFakeSnapshots())

        viewModel.enqueueCloudBackupWorker()
        awaitNotBusy(viewModel)
        assertEquals(1, workerEnqueued)

        allowEnqueue = false
        viewModel.enqueueCloudBackupWorker()
        awaitNotBusy(viewModel)
        assertEquals(1, workerEnqueued)
        assertTrue(viewModel.uiState.value.feedbackMessage?.contains("não enfileirado") == true)

        viewModel.clearFakeCloudBucket()
        awaitNotBusy(viewModel)
        assertEquals(0, debugClient.countFakeSnapshots())

        viewModel.setCloudBackupMode(DebugCloudBackupMode.MOCK_AUTH_ERROR)
        advanceUntilIdle()
        assertEquals(DebugCloudBackupMode.MOCK_AUTH_ERROR, viewModel.uiState.value.cloudBackupMode)

        viewModel.runCloudBackupDirect()
        awaitNotBusy(viewModel)
        assertEquals(
            "ERROR",
            viewModel.uiState.value.diagnostics.cloud?.lastStatus
        )

        dataManager.factoryReset()
        advanceUntilIdle()
        assertEquals(1, schedulerCancelled)
        assertNull(credentialsStore.getConfig())
        assertEquals(
            com.gymslut.app.core.cloud.CloudSyncStatus.IDLE,
            cloudPrefs.status.first().lastStatus
        )
    }

    private fun kotlinx.coroutines.test.TestScope.awaitNotBusy(
        viewModel: DebugToolsViewModel
    ) {
        advanceUntilIdle()
        var iterations = 0
        while (viewModel.uiState.value.isBusy && iterations < 50) {
            iterations++
            testScheduler.advanceTimeBy(100L)
            advanceUntilIdle()
        }
        assertFalse("Timeout aguardando DebugToolsViewModel sair de isBusy", viewModel.uiState.value.isBusy)
    }

    private class SimplePrefsRepo : PreferencesRepository {
        private val theme = MutableStateFlow(ThemeMode.DARK)
        private val workout = MutableStateFlow(WorkoutPreferences())
        override val themeMode: Flow<ThemeMode> = theme
        override val workoutPreferences: Flow<WorkoutPreferences> = workout
        override suspend fun setThemeMode(mode: ThemeMode) {
            theme.value = mode
        }

        override suspend fun setKeepScreenOn(enabled: Boolean) = Unit
        override suspend fun setHapticFeedbackEnabled(enabled: Boolean) = Unit
        override suspend fun setAutoStartRestTimer(enabled: Boolean) = Unit
        override suspend fun setRestTimerVibrationEnabled(enabled: Boolean) = Unit
    }
}
