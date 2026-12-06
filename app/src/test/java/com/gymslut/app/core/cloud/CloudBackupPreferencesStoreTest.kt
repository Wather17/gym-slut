package com.gymslut.app.core.cloud

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CloudBackupPreferencesStoreTest {

    @Test
    fun `DataStoreCloudBackupPreferencesStore persists settings and status round-trip`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = DataStoreCloudBackupPreferencesStore(context)

        store.setAutoBackupEnabled(false)
        store.setWifiOnly(false)
        store.setRetentionCount(10)

        val settings = store.getSettings()
        assertEquals(false, settings.autoBackupEnabled)
        assertEquals(false, settings.wifiOnly)
        assertEquals(10, settings.retentionCount)

        val status = CloudBackupStatus(
            lastStatus = CloudSyncStatus.SUCCESS,
            lastAttemptEpochMs = 100L,
            lastSuccessEpochMs = 200L,
            lastUploadedKey = "gymslut/backup.zip",
            lastUploadedBytes = 4096L,
            lastErrorMessage = null
        )
        store.updateStatus(status)
        assertEquals(status, store.status.first())

        store.updateStatus(
            CloudBackupStatus(
                lastStatus = CloudSyncStatus.ERROR,
                lastAttemptEpochMs = 300L,
                lastErrorMessage = "Erro"
            )
        )
        assertEquals(CloudSyncStatus.ERROR, store.status.first().lastStatus)

        store.clearStatus()
        val cleared = store.status.first()
        assertEquals(CloudSyncStatus.IDLE, cleared.lastStatus)
        assertNull(cleared.lastUploadedKey)
        assertNull(cleared.lastErrorMessage)
    }
}
