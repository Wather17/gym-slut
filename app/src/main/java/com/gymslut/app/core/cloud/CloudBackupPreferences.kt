package com.gymslut.app.core.cloud

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

enum class CloudSyncStatus {
    IDLE,
    RUNNING,
    SUCCESS,
    ERROR
}

data class CloudBackupSettings(
    val autoBackupEnabled: Boolean = true,
    val wifiOnly: Boolean = true,
    val retentionCount: Int = DEFAULT_RETENTION_COUNT
) {
    companion object {
        const val DEFAULT_RETENTION_COUNT = 5
        val RETENTION_OPTIONS = listOf(3, 5, 10, 20)
    }
}

data class CloudBackupStatus(
    val lastStatus: CloudSyncStatus = CloudSyncStatus.IDLE,
    val lastAttemptEpochMs: Long? = null,
    val lastSuccessEpochMs: Long? = null,
    val lastUploadedKey: String? = null,
    val lastUploadedBytes: Long? = null,
    val lastErrorMessage: String? = null
)

interface CloudBackupPreferencesStore {
    val settings: Flow<CloudBackupSettings>
    val status: Flow<CloudBackupStatus>
    suspend fun getSettings(): CloudBackupSettings
    suspend fun setAutoBackupEnabled(enabled: Boolean)
    suspend fun setWifiOnly(wifiOnly: Boolean)
    suspend fun setRetentionCount(count: Int)
    suspend fun updateStatus(status: CloudBackupStatus)
    suspend fun clearStatus()
    suspend fun resetToDefaults()
}

private val Context.cloudBackupDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cloud_backup_preferences",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

@Singleton
class DataStoreCloudBackupPreferencesStore internal constructor(
    private val dataStore: DataStore<Preferences>
) : CloudBackupPreferencesStore {

    @Inject
    constructor(@ApplicationContext context: Context) : this(context.cloudBackupDataStore)

    private val safeData: Flow<Preferences> = dataStore.data.catch { e ->
        if (e is IOException) {
            emit(emptyPreferences())
        } else {
            throw e
        }
    }

    override val settings: Flow<CloudBackupSettings> = safeData.map { prefs ->
        CloudBackupSettings(
            autoBackupEnabled = prefs[KEY_AUTO_BACKUP_ENABLED] ?: true,
            wifiOnly = prefs[KEY_WIFI_ONLY] ?: true,
            retentionCount = prefs[KEY_RETENTION_COUNT] ?: CloudBackupSettings.DEFAULT_RETENTION_COUNT
        )
    }

    override val status: Flow<CloudBackupStatus> = safeData.map { prefs ->
        val rawStatus = prefs[KEY_LAST_STATUS]
        val parsedStatus = rawStatus?.let { name ->
            runCatching { CloudSyncStatus.valueOf(name) }.getOrNull()
        } ?: CloudSyncStatus.IDLE

        CloudBackupStatus(
            lastStatus = parsedStatus,
            lastAttemptEpochMs = prefs[KEY_LAST_ATTEMPT_MS],
            lastSuccessEpochMs = prefs[KEY_LAST_SUCCESS_MS],
            lastUploadedKey = prefs[KEY_LAST_UPLOADED_KEY],
            lastUploadedBytes = prefs[KEY_LAST_UPLOADED_BYTES],
            lastErrorMessage = prefs[KEY_LAST_ERROR_MESSAGE]
        )
    }

    override suspend fun getSettings(): CloudBackupSettings = settings.first()

    override suspend fun setAutoBackupEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_AUTO_BACKUP_ENABLED] = enabled }
    }

    override suspend fun setWifiOnly(wifiOnly: Boolean) {
        dataStore.edit { it[KEY_WIFI_ONLY] = wifiOnly }
    }

    override suspend fun setRetentionCount(count: Int) {
        val clamped = count.coerceIn(1, 50)
        dataStore.edit { it[KEY_RETENTION_COUNT] = clamped }
    }

    override suspend fun updateStatus(status: CloudBackupStatus) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_STATUS] = status.lastStatus.name
            setOrRemove(prefs, KEY_LAST_ATTEMPT_MS, status.lastAttemptEpochMs)
            setOrRemove(prefs, KEY_LAST_SUCCESS_MS, status.lastSuccessEpochMs)
            setOrRemove(prefs, KEY_LAST_UPLOADED_KEY, status.lastUploadedKey)
            setOrRemove(prefs, KEY_LAST_UPLOADED_BYTES, status.lastUploadedBytes)
            setOrRemove(prefs, KEY_LAST_ERROR_MESSAGE, status.lastErrorMessage)
        }
    }

    override suspend fun clearStatus() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_LAST_STATUS)
            prefs.remove(KEY_LAST_ATTEMPT_MS)
            prefs.remove(KEY_LAST_SUCCESS_MS)
            prefs.remove(KEY_LAST_UPLOADED_KEY)
            prefs.remove(KEY_LAST_UPLOADED_BYTES)
            prefs.remove(KEY_LAST_ERROR_MESSAGE)
        }
    }

    override suspend fun resetToDefaults() {
        dataStore.edit { it.clear() }
    }

    private fun <T> setOrRemove(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        key: Preferences.Key<T>,
        value: T?
    ) {
        if (value != null) {
            prefs[key] = value
        } else {
            prefs.remove(key)
        }
    }

    companion object {
        private val KEY_AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        private val KEY_WIFI_ONLY = booleanPreferencesKey("wifi_only")
        private val KEY_RETENTION_COUNT = intPreferencesKey("retention_count")

        private val KEY_LAST_STATUS = stringPreferencesKey("last_status")
        private val KEY_LAST_ATTEMPT_MS = longPreferencesKey("last_attempt_epoch_ms")
        private val KEY_LAST_SUCCESS_MS = longPreferencesKey("last_success_epoch_ms")
        private val KEY_LAST_UPLOADED_KEY = stringPreferencesKey("last_uploaded_key")
        private val KEY_LAST_UPLOADED_BYTES = longPreferencesKey("last_uploaded_bytes")
        private val KEY_LAST_ERROR_MESSAGE = stringPreferencesKey("last_error_message")
    }
}
