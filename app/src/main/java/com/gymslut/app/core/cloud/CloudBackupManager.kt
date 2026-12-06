package com.gymslut.app.core.cloud

import android.content.Context
import com.gymslut.app.data.repository.BackupRepository
import com.gymslut.app.data.repository.PreparedBackup
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CloudBackupManager internal constructor(
    private val cacheRootDir: File,
    private val credentialsStore: R2CredentialsStore,
    private val cloudClient: CloudBackupClient,
    private val backupRepository: BackupRepository,
    private val preferencesStore: CloudBackupPreferencesStore,
    private val clockEpochMs: () -> Long
) {

    @Inject
    constructor(
        @ApplicationContext context: Context,
        credentialsStore: R2CredentialsStore,
        cloudClient: CloudBackupClient,
        backupRepository: BackupRepository,
        preferencesStore: CloudBackupPreferencesStore
    ) : this(
        cacheRootDir = context.cacheDir,
        credentialsStore = credentialsStore,
        cloudClient = cloudClient,
        backupRepository = backupRepository,
        preferencesStore = preferencesStore,
        clockEpochMs = { System.currentTimeMillis() }
    )

    private val uploadMutex = Mutex()

    suspend fun uploadBackupNow(): RemoteBackupObject = uploadMutex.withLock {
        val config = credentialsStore.getConfig()
            ?: throw CloudBackupException(
                category = CloudBackupErrorCategory.INVALID_CONFIG,
                message = "Cloudflare R2 não configurado."
            )

        val previousStatus = preferencesStore.status.first()
        val nowMs = clockEpochMs()
        preferencesStore.updateStatus(
            previousStatus.copy(
                lastStatus = CloudSyncStatus.RUNNING,
                lastAttemptEpochMs = nowMs,
                lastErrorMessage = null
            )
        )

        val workDir = File(cacheRootDir, CLOUD_BACKUP_CACHE_DIR).apply { mkdirs() }
        val fileName = formatBackupFileName(nowMs)
        val tempZipFile = File(workDir, fileName)
        val remoteKey = "${config.keyPrefix}$fileName"

        try {
            FileOutputStream(tempZipFile).use { output ->
                backupRepository.exportToZip(output)
            }
            val fileSize = tempZipFile.length()
            cloudClient.uploadObject(config, remoteKey, tempZipFile)

            val retentionCount = preferencesStore.getSettings().retentionCount.coerceIn(1, 50)
            runCatching { rotateOldBackups(config, retentionCount) }

            val finishedMs = clockEpochMs()
            preferencesStore.updateStatus(
                CloudBackupStatus(
                    lastStatus = CloudSyncStatus.SUCCESS,
                    lastAttemptEpochMs = nowMs,
                    lastSuccessEpochMs = finishedMs,
                    lastUploadedKey = remoteKey,
                    lastUploadedBytes = fileSize,
                    lastErrorMessage = null
                )
            )
            RemoteBackupObject(
                key = remoteKey,
                lastModifiedEpochMs = finishedMs,
                sizeBytes = fileSize
            )
        } catch (t: Throwable) {
            val friendlyMessage = (t as? CloudBackupException)?.message
                ?: "Falha ao enviar backup para a nuvem: ${t.message ?: "erro desconhecido"}"
            preferencesStore.updateStatus(
                previousStatus.copy(
                    lastStatus = CloudSyncStatus.ERROR,
                    lastAttemptEpochMs = nowMs,
                    lastErrorMessage = friendlyMessage
                )
            )
            throw t
        } finally {
            if (tempZipFile.exists()) {
                tempZipFile.delete()
            }
        }
    }

    suspend fun listRemoteBackups(): List<RemoteBackupObject> {
        val config = credentialsStore.getConfig()
            ?: throw CloudBackupException(
                category = CloudBackupErrorCategory.INVALID_CONFIG,
                message = "Cloudflare R2 não configurado."
            )
        return cloudClient.listObjects(config, config.keyPrefix)
            .filter { isAppBackupKey(it.key, config.keyPrefix) }
            .sortedWith(
                compareByDescending<RemoteBackupObject> { it.lastModifiedEpochMs }
                    .thenByDescending { it.key }
            )
    }

    suspend fun prepareCloudRestore(remoteKey: String): PreparedBackup {
        val config = credentialsStore.getConfig()
            ?: throw CloudBackupException(
                category = CloudBackupErrorCategory.INVALID_CONFIG,
                message = "Cloudflare R2 não configurado."
            )
        val workDir = File(cacheRootDir, CLOUD_BACKUP_CACHE_DIR).apply { mkdirs() }
        val tempFile = File(workDir, "restore-${UUID.randomUUID()}.zip")
        return try {
            cloudClient.downloadObject(config, remoteKey, tempFile)
            FileInputStream(tempFile).use { input ->
                backupRepository.prepareRestore(input)
            }
        } finally {
            if (tempFile.exists()) {
                tempFile.delete()
            }
        }
    }

    private suspend fun rotateOldBackups(config: R2Config, retentionCount: Int) {
        val snapshots = cloudClient.listObjects(config, config.keyPrefix)
            .filter { isAppBackupKey(it.key, config.keyPrefix) }
            .sortedWith(
                compareByDescending<RemoteBackupObject> { it.lastModifiedEpochMs }
                    .thenByDescending { it.key }
            )
        if (snapshots.size <= retentionCount) return
        val toDelete = snapshots.drop(retentionCount)
        for (old in toDelete) {
            runCatching { cloudClient.deleteObject(config, old.key) }
        }
    }

    companion object {
        const val CLOUD_BACKUP_CACHE_DIR = "cloud_backup"
        private const val BACKUP_FILE_PREFIX = "gym-slut-backup-"
        private const val BACKUP_FILE_SUFFIX = ".zip"

        private val FILE_TIMESTAMP_FORMATTER = DateTimeFormatter
            .ofPattern("yyyy-MM-dd-HHmmss")
            .withZone(ZoneOffset.UTC)

        fun formatBackupFileName(epochMs: Long): String {
            val stamp = FILE_TIMESTAMP_FORMATTER.format(Instant.ofEpochMilli(epochMs))
            return "$BACKUP_FILE_PREFIX$stamp$BACKUP_FILE_SUFFIX"
        }

        fun isAppBackupKey(key: String, prefix: String): Boolean {
            if (!key.startsWith(prefix)) return false
            val fileName = key.removePrefix(prefix)
            return fileName.startsWith(BACKUP_FILE_PREFIX) &&
                fileName.endsWith(BACKUP_FILE_SUFFIX) &&
                !fileName.contains('/')
        }
    }
}
