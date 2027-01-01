package com.gymslut.app.core.cloud

import com.gymslut.app.data.model.BackupPayload
import com.gymslut.app.data.repository.BackupRepository
import com.gymslut.app.data.repository.PreparedBackup
import com.gymslut.app.data.repository.PreparedBackupSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.Base64

class CloudBackupManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var cacheDir: File
    private lateinit var credentialsStore: R2CredentialsStore
    private lateinit var fakeClient: FakeCloudBackupClient
    private lateinit var fakeBackupRepo: FakeBackupRepository
    private lateinit var prefsStore: InMemoryCloudBackupPreferencesStore
    private var nowMs: Long = 1_700_000_000_000L

    private val sampleConfig = R2Config(
        accountId = "acc123",
        bucketName = "gymslut-test",
        accessKeyId = "AK",
        secretAccessKey = "SK",
        keyPrefix = "gymslut-debug/"
    )

    @Before
    fun setup() {
        cacheDir = tempFolder.newFolder("cache")
        credentialsStore = R2CredentialsStore(InMemorySharedPreferences(), PassThroughCipher())
        fakeClient = FakeCloudBackupClient()
        fakeBackupRepo = FakeBackupRepository()
        prefsStore = InMemoryCloudBackupPreferencesStore()
    }

    private fun createManager() = CloudBackupManager(
        cacheRootDir = cacheDir,
        credentialsStore = credentialsStore,
        cloudClient = fakeClient,
        backupRepository = fakeBackupRepo,
        preferencesStore = prefsStore,
        clockEpochMs = { nowMs }
    )

    @Test
    fun `uploadBackupNow fails with INVALID_CONFIG when unconfigured`() = runTest {
        val manager = createManager()
        val error = runCatching { manager.uploadBackupNow() }.exceptionOrNull() as CloudBackupException
        assertEquals(CloudBackupErrorCategory.INVALID_CONFIG, error.category)
    }

    @Test
    fun `uploadBackupNow exports zip, uploads, rotates old backups, and cleans temp file`() = runTest {
        credentialsStore.saveConfig(sampleConfig)
        prefsStore.setRetentionCount(2)

        // Pre-populate 2 older snapshots + 1 unrelated file
        fakeClient.objects["gymslut-debug/gym-slut-backup-2026-12-01-100000.zip"] =
            "old1".toByteArray() to 1_000L
        fakeClient.objects["gymslut-debug/gym-slut-backup-2026-12-02-100000.zip"] =
            "old2".toByteArray() to 2_000L
        fakeClient.objects["gymslut-debug/other-file.txt"] =
            "keep".toByteArray() to 500L

        nowMs = 1_796_558_400_000L
        val manager = createManager()
        val uploaded = manager.uploadBackupNow()

        assertTrue(uploaded.key.startsWith("gymslut-debug/gym-slut-backup-"))
        assertTrue(fakeClient.objects.containsKey(uploaded.key))
        // Oldest backup should have been rotated, leaving 2 backups + unrelated file
        assertFalse(fakeClient.objects.containsKey("gymslut-debug/gym-slut-backup-2026-12-01-100000.zip"))
        assertTrue(fakeClient.objects.containsKey("gymslut-debug/gym-slut-backup-2026-12-02-100000.zip"))
        assertTrue(fakeClient.objects.containsKey("gymslut-debug/other-file.txt"))

        val status = prefsStore.status.first()
        assertEquals(CloudSyncStatus.SUCCESS, status.lastStatus)
        assertEquals(uploaded.key, status.lastUploadedKey)
        assertEquals(0, File(cacheDir, CloudBackupManager.CLOUD_BACKUP_CACHE_DIR).listFiles()?.size ?: 0)
    }

    @Test
    fun `rotation delete failure does not fail successful upload`() = runTest {
        credentialsStore.saveConfig(sampleConfig)
        prefsStore.setRetentionCount(1)
        fakeClient.objects["gymslut-debug/gym-slut-backup-2026-12-01-100000.zip"] =
            "old1".toByteArray() to 1_000L
        fakeClient.failDelete = true

        val manager = createManager()
        manager.uploadBackupNow()

        assertEquals(CloudSyncStatus.SUCCESS, prefsStore.status.first().lastStatus)
    }

    @Test
    fun `upload failure marks ERROR status and cleans temp file`() = runTest {
        credentialsStore.saveConfig(sampleConfig)
        fakeClient.uploadException = CloudBackupException(CloudBackupErrorCategory.NETWORK, "Sem rede")

        val manager = createManager()
        val error = runCatching { manager.uploadBackupNow() }.exceptionOrNull() as CloudBackupException
        assertEquals(CloudBackupErrorCategory.NETWORK, error.category)

        val status = prefsStore.status.first()
        assertEquals(CloudSyncStatus.ERROR, status.lastStatus)
        assertEquals("Sem rede", status.lastErrorMessage)
        assertEquals(0, File(cacheDir, CloudBackupManager.CLOUD_BACKUP_CACHE_DIR).listFiles()?.size ?: 0)
    }

    @Test
    fun `prepareCloudRestore downloads snapshot, delegates validation, and cleans temp file`() = runTest {
        credentialsStore.saveConfig(sampleConfig)
        val key = "gymslut-debug/gym-slut-backup-2026-12-06-120000.zip"
        fakeClient.objects[key] = "FAKE-ZIP-BYTES".toByteArray() to 5_000L

        val manager = createManager()
        val prepared = manager.prepareCloudRestore(key)

        assertEquals(2, prepared.summary.planCount)
        assertEquals(0, File(cacheDir, CloudBackupManager.CLOUD_BACKUP_CACHE_DIR).listFiles()?.size ?: 0)
    }

    @Test
    fun `uploadBackupNow restores previousStatus and resets isSyncing when cancelled`() = runTest {
        credentialsStore.saveConfig(sampleConfig)
        prefsStore.updateStatus(CloudBackupStatus(lastStatus = CloudSyncStatus.SUCCESS, lastSuccessEpochMs = 100L))
        val uploadStarted = CompletableDeferred<Unit>()
        val releaseUpload = CompletableDeferred<Unit>()
        val blockingClient = object : CloudBackupClient by fakeClient {
            override suspend fun uploadObject(config: R2Config, key: String, file: File, contentType: String) {
                uploadStarted.complete(Unit)
                releaseUpload.await()
                fakeClient.uploadObject(config, key, file, contentType)
            }
        }
        val manager = CloudBackupManager(
            cacheRootDir = cacheDir,
            credentialsStore = credentialsStore,
            cloudClient = blockingClient,
            backupRepository = fakeBackupRepo,
            preferencesStore = prefsStore,
            clockEpochMs = { 1_796_558_400_000L }
        )

        val job = launch { manager.uploadBackupNow() }
        uploadStarted.await()
        assertTrue(manager.isSyncing.value)

        job.cancel(CancellationException("user cancelled"))
        job.join()

        assertFalse(manager.isSyncing.value)
        assertEquals(CloudSyncStatus.SUCCESS, prefsStore.status.first().lastStatus)
        assertEquals(0, File(cacheDir, CloudBackupManager.CLOUD_BACKUP_CACHE_DIR).listFiles()?.size ?: 0)
    }

    @Test
    fun `uploadBackupNow does not overwrite cleared status when disconnected mid-upload`() = runTest {
        credentialsStore.saveConfig(sampleConfig)
        val uploadStarted = CompletableDeferred<Unit>()
        val releaseUpload = CompletableDeferred<Unit>()
        val blockingClient = object : CloudBackupClient by fakeClient {
            override suspend fun uploadObject(config: R2Config, key: String, file: File, contentType: String) {
                uploadStarted.complete(Unit)
                releaseUpload.await()
                fakeClient.uploadObject(config, key, file, contentType)
            }
        }
        val manager = CloudBackupManager(
            cacheRootDir = cacheDir,
            credentialsStore = credentialsStore,
            cloudClient = blockingClient,
            backupRepository = fakeBackupRepo,
            preferencesStore = prefsStore,
            clockEpochMs = { 1_796_558_400_000L }
        )

        val job = launch { manager.uploadBackupNow() }
        uploadStarted.await()
        credentialsStore.clearConfig()
        prefsStore.clearStatus()
        releaseUpload.complete(Unit)
        job.join()

        assertEquals(CloudSyncStatus.IDLE, prefsStore.status.first().lastStatus)
    }

    @Test
    fun `uploadBackupNow propagates cancellation during rotation and restores previous status`() = runTest {
        credentialsStore.saveConfig(sampleConfig)
        prefsStore.updateStatus(
            CloudBackupStatus(
                lastStatus = CloudSyncStatus.SUCCESS,
                lastSuccessEpochMs = 1_700_000_000_000L
            )
        )
        val listStarted = CompletableDeferred<Unit>()
        val cancellingClient = object : CloudBackupClient by fakeClient {
            override suspend fun listObjects(config: R2Config, prefix: String): List<RemoteBackupObject> {
                listStarted.complete(Unit)
                CompletableDeferred<Unit>().await()
                return emptyList()
            }
        }
        val manager = CloudBackupManager(
            cacheRootDir = cacheDir,
            credentialsStore = credentialsStore,
            cloudClient = cancellingClient,
            backupRepository = fakeBackupRepo,
            preferencesStore = prefsStore,
            clockEpochMs = { 1_796_558_400_000L }
        )

        val job = launch { manager.uploadBackupNow() }
        listStarted.await()
        job.cancel(CancellationException("cancelled during rotation"))
        job.join()

        assertTrue(job.isCancelled)
        assertFalse(manager.isSyncing.value)
        assertEquals(1_700_000_000_000L, prefsStore.status.first().lastSuccessEpochMs)
    }

    @Test
    fun `uploadBackupNow does not write SUCCESS if config is cleared during rotation`() = runTest {
        credentialsStore.saveConfig(sampleConfig)
        val clearingClient = object : CloudBackupClient by fakeClient {
            override suspend fun listObjects(config: R2Config, prefix: String): List<RemoteBackupObject> {
                credentialsStore.clearConfig()
                prefsStore.clearStatus()
                return emptyList()
            }
        }
        val manager = CloudBackupManager(
            cacheRootDir = cacheDir,
            credentialsStore = credentialsStore,
            cloudClient = clearingClient,
            backupRepository = fakeBackupRepo,
            preferencesStore = prefsStore,
            clockEpochMs = { 1_796_558_400_000L }
        )

        manager.uploadBackupNow()
        assertEquals(CloudSyncStatus.IDLE, prefsStore.status.first().lastStatus)
    }
}

internal class PassThroughCipher : SecretCipher {
    override fun encrypt(plainText: String): String =
        Base64.getEncoder().encodeToString(plainText.toByteArray(Charsets.UTF_8))

    override fun decrypt(cipherText: String): String =
        String(Base64.getDecoder().decode(cipherText), Charsets.UTF_8)
}

internal class InMemorySharedPreferences : android.content.SharedPreferences {
    private val map = linkedMapOf<String, Any?>()

    override fun getAll(): MutableMap<String, *> = map.toMutableMap()
    override fun getString(key: String?, defValue: String?): String? = map[key] as? String ?: defValue
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
    override fun getInt(key: String?, defValue: Int): Int = map[key] as? Int ?: defValue
    override fun getLong(key: String?, defValue: Long): Long = map[key] as? Long ?: defValue
    override fun getFloat(key: String?, defValue: Float): Float = map[key] as? Float ?: defValue
    override fun getBoolean(key: String?, defValue: Boolean): Boolean = map[key] as? Boolean ?: defValue
    override fun contains(key: String?): Boolean = map.containsKey(key)
    override fun edit(): android.content.SharedPreferences.Editor = EditorImpl()
    override fun registerOnSharedPreferenceChangeListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

    private inner class EditorImpl : android.content.SharedPreferences.Editor {
        private val pending = linkedMapOf<String, Any?>()
        private var clearAll = false

        override fun putString(key: String, value: String?) = apply { pending[key] = value }
        override fun putStringSet(key: String, values: MutableSet<String>?) = apply { pending[key] = values }
        override fun putInt(key: String, value: Int) = apply { pending[key] = value }
        override fun putLong(key: String, value: Long) = apply { pending[key] = value }
        override fun putFloat(key: String, value: Float) = apply { pending[key] = value }
        override fun putBoolean(key: String, value: Boolean) = apply { pending[key] = value }
        override fun remove(key: String) = apply { pending[key] = null }
        override fun clear() = apply { clearAll = true }
        override fun commit(): Boolean {
            apply()
            return true
        }

        override fun apply() {
            if (clearAll) map.clear()
            pending.forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
        }
    }
}

internal class InMemoryCloudBackupPreferencesStore : CloudBackupPreferencesStore {
    private val settingsFlow = MutableStateFlow(CloudBackupSettings())
    private val statusFlow = MutableStateFlow(CloudBackupStatus())

    override val settings: Flow<CloudBackupSettings> = settingsFlow
    override val status: Flow<CloudBackupStatus> = statusFlow

    override suspend fun getSettings(): CloudBackupSettings = settingsFlow.value
    override suspend fun setAutoBackupEnabled(enabled: Boolean) {
        settingsFlow.value = settingsFlow.value.copy(autoBackupEnabled = enabled)
    }

    override suspend fun setWifiOnly(wifiOnly: Boolean) {
        settingsFlow.value = settingsFlow.value.copy(wifiOnly = wifiOnly)
    }

    override suspend fun setRetentionCount(count: Int) {
        settingsFlow.value = settingsFlow.value.copy(retentionCount = count)
    }

    override suspend fun updateStatus(status: CloudBackupStatus) {
        statusFlow.value = status
    }

    override suspend fun clearStatus() {
        statusFlow.value = CloudBackupStatus()
    }

    override suspend fun resetToDefaults() {
        settingsFlow.value = CloudBackupSettings()
        statusFlow.value = CloudBackupStatus()
    }
}

internal class FakeCloudBackupClient : CloudBackupClient {
    val objects = linkedMapOf<String, Pair<ByteArray, Long>>()
    var testConnectionException: Throwable? = null
    var uploadException: Throwable? = null
    var failDelete: Boolean = false
    private var seq = 1_000_000L

    override suspend fun testConnection(config: R2Config) {
        testConnectionException?.let { throw it }
    }

    override suspend fun uploadObject(config: R2Config, key: String, file: File, contentType: String) {
        uploadException?.let { throw it }
        objects[key] = file.readBytes() to (++seq)
    }

    override suspend fun listObjects(config: R2Config, prefix: String): List<RemoteBackupObject> {
        return objects.entries
            .filter { it.key.startsWith(prefix) }
            .map { (k, v) -> RemoteBackupObject(k, v.second, v.first.size.toLong()) }
            .sortedByDescending { it.lastModifiedEpochMs }
    }

    override suspend fun downloadObject(config: R2Config, key: String, destinationFile: File) {
        val entry = objects[key] ?: throw CloudBackupException(CloudBackupErrorCategory.NOT_FOUND, "404")
        destinationFile.parentFile?.mkdirs()
        destinationFile.writeBytes(entry.first)
    }

    override suspend fun deleteObject(config: R2Config, key: String) {
        if (failDelete) throw CloudBackupException(CloudBackupErrorCategory.SERVER, "500")
        objects.remove(key)
    }
}

internal class FakeBackupRepository : BackupRepository {
    override suspend fun exportToJson(exportedAtEpochMs: Long): String = "{\"schemaVersion\":6}"
    override suspend fun exportToZip(outputStream: OutputStream, exportedAtEpochMs: Long) {
        outputStream.write("ZIP-DATA".toByteArray())
    }

    override fun validateJson(jsonString: String): BackupPayload = BackupPayload(exportedAtEpochMs = 1L)
    override suspend fun restoreFromJson(jsonString: String) = Unit

    override suspend fun prepareRestore(inputStream: InputStream): PreparedBackup {
        inputStream.readBytes()
        return PreparedBackup(
            payload = BackupPayload(exportedAtEpochMs = 1L),
            stagingDir = null,
            summary = PreparedBackupSummary(
                schemaVersion = 6,
                isLegacyJson = false,
                equipmentCount = 1,
                exerciseCount = 2,
                planCount = 2,
                sessionCount = 3,
                customPhotoCount = 0
            )
        )
    }

    override suspend fun confirmRestore(prepared: PreparedBackup) = Unit
    override fun discardPreparedRestore(prepared: PreparedBackup?) = Unit
}
