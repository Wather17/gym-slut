package com.gymslut.app.core.cloud

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Base64

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class R2CredentialsStoreTest {

    private class FakeSecretCipher(
        var shouldFailDecrypt: Boolean = false,
        var transientDecryptFailure: Throwable? = null
    ) : SecretCipher {
        override fun encrypt(plainText: String): String {
            return "ENC:" + Base64.getEncoder().encodeToString(plainText.toByteArray(Charsets.UTF_8))
        }

        override fun decrypt(cipherText: String): String {
            transientDecryptFailure?.let { throw it }
            if (shouldFailDecrypt || !cipherText.startsWith("ENC:")) {
                throw IllegalStateException("Decryption failed")
            }
            val raw = Base64.getDecoder().decode(cipherText.removePrefix("ENC:"))
            return String(raw, Charsets.UTF_8)
        }
    }

    @Test
    fun `saveConfig encrypts keys in SharedPreferences and round-trips cleanly`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences(R2CredentialsStore.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val cipher = FakeSecretCipher()
        val store = R2CredentialsStore(prefs, cipher)

        val config = R2Config(
            accountId = "acc999",
            bucketName = "gymslut-backups",
            accessKeyId = "PLAIN_ACCESS_KEY",
            secretAccessKey = "PLAIN_SECRET_KEY",
            keyPrefix = "gymslut-debug/"
        )

        store.saveConfig(config)

        val rawMap = prefs.all
        assertFalse(rawMap.values.any { it.toString().contains("PLAIN_ACCESS_KEY") })
        assertFalse(rawMap.values.any { it.toString().contains("PLAIN_SECRET_KEY") })

        val loaded = store.getConfig()
        assertEquals(config, loaded)
        assertEquals(config, store.observeConfig().first())

        store.clearConfig()
        assertNull(store.getConfig())
        assertNull(store.observeConfig().first())
    }

    @Test
    fun `corrupted or invalidated keystore returns null safely without crashing`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences(R2CredentialsStore.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val cipher = FakeSecretCipher()
        val store = R2CredentialsStore(prefs, cipher)
        store.saveConfig(
            R2Config(
                accountId = "acc999",
                bucketName = "gymslut-backups",
                accessKeyId = "AK",
                secretAccessKey = "SK"
            )
        )

        cipher.shouldFailDecrypt = true
        assertNull(store.getConfig())
        assertEquals(0, prefs.all.size)
    }

    @Test
    fun `transient keystore failure returns null without wiping saved credentials`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences(R2CredentialsStore.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val cipher = FakeSecretCipher()
        val store = R2CredentialsStore(prefs, cipher)
        val config = R2Config(
            accountId = "acc999",
            bucketName = "gymslut-backups",
            accessKeyId = "AK",
            secretAccessKey = "SK"
        )
        store.saveConfig(config)

        cipher.transientDecryptFailure = java.security.ProviderException("Keystore IPC unavailable")
        assertNull(store.getConfig())
        assertFalse(prefs.all.isEmpty())

        cipher.transientDecryptFailure = null
        assertEquals(config, store.getConfig())
    }

    @Test
    fun `saveConfig re-encrypts access key when second encrypt rotates key`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences(R2CredentialsStore.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val rotatingCipher = object : SecretCipher {
            private var version = 1
            private var encryptCount = 0

            override fun encrypt(plainText: String): String {
                encryptCount++
                if (encryptCount == 2) {
                    version = 2
                }
                return "v$version:$plainText"
            }

            override fun decrypt(cipherText: String): String {
                val prefix = "v$version:"
                if (!cipherText.startsWith(prefix)) {
                    throw IllegalStateException("Key mismatch for $cipherText (current=v$version)")
                }
                return cipherText.removePrefix(prefix)
            }
        }
        val store = R2CredentialsStore(prefs, rotatingCipher)
        val config = R2Config(
            accountId = "acc999",
            bucketName = "gymslut-backups",
            accessKeyId = "AK",
            secretAccessKey = "SK"
        )

        store.saveConfig(config)
        assertEquals(config, store.getConfig())
    }
}
