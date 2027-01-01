package com.gymslut.app.feature.settings

import com.gymslut.app.core.cloud.CloudBackupErrorCategory
import com.gymslut.app.core.cloud.CloudBackupException
import com.gymslut.app.core.cloud.CloudBackupManager
import com.gymslut.app.core.cloud.CloudBackupScheduler
import com.gymslut.app.core.cloud.CloudSyncStatus
import com.gymslut.app.core.cloud.FakeBackupRepository
import com.gymslut.app.core.cloud.FakeCloudBackupClient
import com.gymslut.app.core.cloud.InMemoryCloudBackupPreferencesStore
import com.gymslut.app.core.cloud.InMemorySharedPreferences
import com.gymslut.app.core.cloud.PassThroughCipher
import com.gymslut.app.core.cloud.R2CredentialsStore
import com.gymslut.app.core.preferences.PreferencesRepository
import com.gymslut.app.core.preferences.ThemeMode
import com.gymslut.app.core.preferences.WorkoutPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelCloudTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var credentialsStore: R2CredentialsStore
    private lateinit var fakeClient: FakeCloudBackupClient
    private lateinit var cloudPrefsStore: InMemoryCloudBackupPreferencesStore
    private lateinit var cloudManager: CloudBackupManager
    private lateinit var fakeScheduler: RecordingCloudBackupScheduler
    private lateinit var fakeTelemetry: RecordingUsageTelemetry
    private lateinit var viewModel: SettingsViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        credentialsStore = R2CredentialsStore(InMemorySharedPreferences(), PassThroughCipher())
        fakeClient = FakeCloudBackupClient()
        cloudPrefsStore = InMemoryCloudBackupPreferencesStore()
        val backupRepo = FakeBackupRepository()
        cloudManager = CloudBackupManager(
            cacheRootDir = tempFolder.newFolder("cache"),
            credentialsStore = credentialsStore,
            cloudClient = fakeClient,
            backupRepository = backupRepo,
            preferencesStore = cloudPrefsStore,
            clockEpochMs = { 1_796_558_400_000L }
        )
        fakeScheduler = RecordingCloudBackupScheduler()
        fakeTelemetry = RecordingUsageTelemetry()
        viewModel = SettingsViewModel(
            preferencesRepository = SimplePrefsRepo(),
            backupRepository = backupRepo,
            r2CredentialsStore = credentialsStore,
            cloudBackupClient = fakeClient,
            cloudBackupPreferencesStore = cloudPrefsStore,
            cloudBackupManager = cloudManager,
            cloudBackupScheduler = fakeScheduler,
            usageTelemetry = fakeTelemetry
        )
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `testAndSaveCloudConfig saves credentials on success and shows error on failure`() = runTest(testDispatcher) {
        val job = launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        fakeClient.testConnectionException = CloudBackupException(
            CloudBackupErrorCategory.AUTH,
            "Credenciais inválidas"
        )
        viewModel.openCloudConfigDialog()
        viewModel.testAndSaveCloudConfig("acc123", "valid-bucket", "AK", "SK", "gymslut-debug/")
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.cloudBackup.isConfigured)
        assertEquals("Credenciais inválidas", viewModel.uiState.value.cloudBackup.configDialogError)
        assertTrue(fakeTelemetry.recorded.isEmpty())

        fakeClient.testConnectionException = null
        viewModel.testAndSaveCloudConfig("acc123", "valid-bucket", "AK", "SK", "gymslut-debug/")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.cloudBackup.isConfigured)
        assertEquals("valid-bucket", viewModel.uiState.value.cloudBackup.bucketName)
        assertFalse(viewModel.uiState.value.cloudBackup.showConfigDialog)
        assertEquals(1, fakeScheduler.syncCalls)
        assertEquals(listOf(com.gymslut.app.core.telemetry.UsageEventType.R2_CONFIGURED), fakeTelemetry.recorded)

        job.cancel()
    }

    @Test
    fun `manual backup, list restore, select snapshot and disconnect work end to end`() = runTest(testDispatcher) {
        val job = launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        viewModel.testAndSaveCloudConfig("acc123", "valid-bucket", "AK", "SK", "gymslut-debug/")
        advanceUntilIdle()

        viewModel.triggerManualCloudBackup()
        advanceUntilIdle()
        assertEquals(CloudSyncStatus.SUCCESS, viewModel.uiState.value.cloudBackup.status.lastStatus)

        viewModel.openCloudRestoreDialog()
        advanceUntilIdle()
        val remotes = viewModel.uiState.value.cloudBackup.remoteBackups
        assertEquals(1, remotes.size)

        viewModel.selectRemoteBackupForRestore(remotes[0].key)
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.pendingRestore)
        assertFalse(viewModel.uiState.value.cloudBackup.showRestoreListDialog)

        viewModel.confirmRestore()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.pendingRestore)

        viewModel.disconnectCloudBackup()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.cloudBackup.isConfigured)
        assertEquals(1, fakeScheduler.cancelCalls)

        job.cancel()
    }

    @Test
    fun `settings toggles, dialog dismissals and error paths update state cleanly`() = runTest(testDispatcher) {
        val job = launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        viewModel.openCloudConfigDialog()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.cloudBackup.showConfigDialog)
        viewModel.dismissCloudConfigDialog()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.cloudBackup.showConfigDialog)

        viewModel.setAutoBackupEnabled(false)
        viewModel.setWifiOnly(false)
        viewModel.setRetentionCount(20)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.cloudBackup.settings.autoBackupEnabled)
        assertFalse(viewModel.uiState.value.cloudBackup.settings.wifiOnly)
        assertEquals(20, viewModel.uiState.value.cloudBackup.settings.retentionCount)
        assertEquals(2, fakeScheduler.syncCalls)

        viewModel.triggerManualCloudBackup()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isError)

        viewModel.openCloudRestoreDialog()
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.cloudBackup.remoteBackupsError)
        viewModel.dismissCloudRestoreDialog()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.cloudBackup.showRestoreListDialog)

        assertEquals("512 B", formatBytes(512))
        assertEquals("2.0 KB", formatBytes(2048))
        assertEquals("1.00 MB", formatBytes(1024L * 1024L))
        assertTrue(formatEpochTimestamp(1_796_558_400_000L).isNotBlank())

        job.cancel()
    }

    @Test
    fun `CloudBackupUiState toString masks credentials and editing preserves saved secret when left blank`() = runTest(testDispatcher) {
        val job = launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        // Saving without secret when none exists should fail validation
        viewModel.openCloudConfigDialog()
        viewModel.testAndSaveCloudConfig("acc123", "valid-bucket", "MY_ACCESS_KEY_123", "", "gymslut-debug/")
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.cloudBackup.isConfigured)
        assertNotNull(viewModel.uiState.value.cloudBackup.configDialogError)

        // Initial save with explicit secret
        viewModel.testAndSaveCloudConfig("acc123", "valid-bucket", "MY_ACCESS_KEY_123", "MY_SUPER_SECRET_456", "gymslut-debug/")
        advanceUntilIdle()

        val uiState = viewModel.uiState.value.cloudBackup
        assertTrue(uiState.isConfigured)
        assertTrue(uiState.hasSavedSecretKey)
        val rendered = uiState.toString()
        assertFalse(rendered.contains("MY_ACCESS_KEY_123"))
        assertFalse(rendered.contains("MY_SUPER_SECRET_456"))
        assertTrue(rendered.contains("accessKeyId=***"))

        // Editing bucketName/keyPrefix with blank secret reuses existing secret
        viewModel.openCloudConfigDialog()
        viewModel.testAndSaveCloudConfig("acc123", "renamed-bucket", "MY_ACCESS_KEY_123", "", "custom-prefix/")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.cloudBackup.isConfigured)
        assertFalse(viewModel.uiState.value.cloudBackup.showConfigDialog)
        assertEquals("renamed-bucket", viewModel.uiState.value.cloudBackup.bucketName)
        assertEquals("custom-prefix/", viewModel.uiState.value.cloudBackup.keyPrefix)
        assertEquals("MY_SUPER_SECRET_456", credentialsStore.getConfig()?.secretAccessKey)

        job.cancel()
    }

    @Test
    fun `stale RUNNING status in DataStore does not block isSyncing and dismiss cancels in-flight dialog jobs`() = runTest(testDispatcher) {
        val job = launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        cloudPrefsStore.updateStatus(
            com.gymslut.app.core.cloud.CloudBackupStatus(lastStatus = CloudSyncStatus.RUNNING)
        )
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.cloudBackup.isSyncing)

        viewModel.openCloudConfigDialog()
        viewModel.testAndSaveCloudConfig("acc123", "valid-bucket", "AK", "SK", "gymslut-debug/")
        viewModel.dismissCloudConfigDialog()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.cloudBackup.isConfigured)

        job.cancel()
    }

    @Test
    fun `cancelRestore clears cloud origin flag and restore paths do not swallow CancellationException`() = runTest(testDispatcher) {
        val job = launch { viewModel.uiState.collect() }
        advanceUntilIdle()

        viewModel.testAndSaveCloudConfig("acc123", "valid-bucket", "AK", "SK", "gymslut-debug/")
        advanceUntilIdle()
        viewModel.triggerManualCloudBackup()
        advanceUntilIdle()
        viewModel.openCloudRestoreDialog()
        advanceUntilIdle()
        val remoteKey = viewModel.uiState.value.cloudBackup.remoteBackups.first().key
        viewModel.selectRemoteBackupForRestore(remoteKey)
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.pendingRestore)
        assertTrue(viewModel.activePreparedIsFromCloud)

        viewModel.cancelRestore()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.pendingRestore)
        assertFalse(viewModel.activePreparedIsFromCloud)

        val cancelingBackupRepo = object : com.gymslut.app.data.repository.BackupRepository by FakeBackupRepository() {
            override suspend fun prepareRestore(inputStream: java.io.InputStream): com.gymslut.app.data.repository.PreparedBackup {
                throw kotlinx.coroutines.CancellationException("cancelled prepare")
            }
        }
        val vmWithCancelingRepo = SettingsViewModel(
            preferencesRepository = SimplePrefsRepo(),
            backupRepository = cancelingBackupRepo
        )
        val job2 = launch { vmWithCancelingRepo.uiState.collect() }
        advanceUntilIdle()

        vmWithCancelingRepo.prepareRestore(java.io.ByteArrayInputStream("zip".toByteArray()))
        advanceUntilIdle()
        assertNull(vmWithCancelingRepo.uiState.value.feedbackMessage)
        assertFalse(vmWithCancelingRepo.uiState.value.isError)

        job2.cancel()
        job.cancel()
    }

    private class RecordingCloudBackupScheduler : CloudBackupScheduler {
        var syncCalls = 0
        var cancelCalls = 0
        override suspend fun schedulePostWorkoutBackup(): Boolean = true
        override suspend fun syncPeriodicSchedule() {
            syncCalls++
        }

        override fun cancelAll() {
            cancelCalls++
        }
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

    private class RecordingUsageTelemetry : com.gymslut.app.core.telemetry.UsageTelemetry {
        val recorded = mutableListOf<com.gymslut.app.core.telemetry.UsageEventType>()
        override val events: Flow<List<com.gymslut.app.core.telemetry.UsageEvent>> =
            MutableStateFlow(emptyList())
        override val eventCount: Flow<Int> = MutableStateFlow(0)
        override suspend fun record(eventType: com.gymslut.app.core.telemetry.UsageEventType) {
            recorded += eventType
        }

        override suspend fun getAll(): List<com.gymslut.app.core.telemetry.UsageEvent> = emptyList()
        override suspend fun clearAll() {
            recorded.clear()
        }
    }
}
