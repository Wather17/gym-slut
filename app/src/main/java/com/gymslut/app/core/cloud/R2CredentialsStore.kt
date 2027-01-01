package com.gymslut.app.core.cloud

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.InvalidKeyException
import java.security.UnrecoverableKeyException
import javax.crypto.AEADBadTagException
import javax.crypto.BadPaddingException
import javax.crypto.IllegalBlockSizeException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class R2CredentialsStore internal constructor(
    private val prefs: SharedPreferences,
    private val cipher: SecretCipher
) {

    @Inject
    constructor(
        @ApplicationContext context: Context,
        cipher: SecretCipher
    ) : this(
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
        cipher = cipher
    )

    private val configState = MutableStateFlow(readConfigSafely())

    fun observeConfig(): Flow<R2Config?> = configState.asStateFlow()

    fun getConfig(): R2Config? {
        val current = readConfigSafely()
        configState.value = current
        return current
    }

    fun saveConfig(config: R2Config) {
        val valid = config.validated()
        var encryptedAccessKey = cipher.encrypt(valid.accessKeyId)
        val encryptedSecretKey = cipher.encrypt(valid.secretAccessKey)

        val accessMatchesCurrentKey = try {
            cipher.decrypt(encryptedAccessKey) == valid.accessKeyId
        } catch (_: Exception) {
            false
        }
        if (!accessMatchesCurrentKey) {
            encryptedAccessKey = cipher.encrypt(valid.accessKeyId)
            val verifiedAccess = try {
                cipher.decrypt(encryptedAccessKey) == valid.accessKeyId
            } catch (_: Exception) {
                false
            }
            val verifiedSecret = try {
                cipher.decrypt(encryptedSecretKey) == valid.secretAccessKey
            } catch (_: Exception) {
                false
            }
            if (!verifiedAccess || !verifiedSecret) {
                throw IllegalStateException("Não foi possível garantir consistência das credenciais cifradas.")
            }
        }

        prefs.edit()
            .putString(KEY_ACCOUNT_ID, valid.accountId)
            .putString(KEY_BUCKET_NAME, valid.bucketName)
            .putString(KEY_ACCESS_KEY_ENC, encryptedAccessKey)
            .putString(KEY_SECRET_KEY_ENC, encryptedSecretKey)
            .putString(KEY_PREFIX, valid.keyPrefix)
            .apply {
                if (valid.customEndpointUrl != null) {
                    putString(KEY_CUSTOM_ENDPOINT, valid.customEndpointUrl)
                } else {
                    remove(KEY_CUSTOM_ENDPOINT)
                }
            }
            .apply()

        configState.value = valid
    }

    fun clearConfig() {
        prefs.edit().clear().apply()
        configState.value = null
    }

    private fun readConfigSafely(): R2Config? {
        val bucket = prefs.getString(KEY_BUCKET_NAME, null) ?: return null
        val accessEnc = prefs.getString(KEY_ACCESS_KEY_ENC, null) ?: return null
        val secretEnc = prefs.getString(KEY_SECRET_KEY_ENC, null) ?: return null
        val accountId = prefs.getString(KEY_ACCOUNT_ID, "") ?: ""
        val keyPrefix = prefs.getString(KEY_PREFIX, R2Config.defaultKeyPrefix())
            ?: R2Config.defaultKeyPrefix()
        val customEndpoint = prefs.getString(KEY_CUSTOM_ENDPOINT, null)

        return try {
            val accessKey = cipher.decrypt(accessEnc)
            val secretKey = cipher.decrypt(secretEnc)
            R2Config(
                accountId = accountId,
                bucketName = bucket,
                accessKeyId = accessKey,
                secretAccessKey = secretKey,
                keyPrefix = keyPrefix,
                customEndpointUrl = customEndpoint
            ).validated()
        } catch (_: AEADBadTagException) {
            clearCorruptedConfig()
        } catch (_: BadPaddingException) {
            clearCorruptedConfig()
        } catch (_: IllegalBlockSizeException) {
            clearCorruptedConfig()
        } catch (_: InvalidKeyException) {
            clearCorruptedConfig()
        } catch (_: UnrecoverableKeyException) {
            clearCorruptedConfig()
        } catch (_: IllegalArgumentException) {
            clearCorruptedConfig()
        } catch (_: IllegalStateException) {
            clearCorruptedConfig()
        } catch (_: Throwable) {
            // Falha transitória (ex.: ProviderException do AndroidKeyStore): preserva credenciais gravadas
            null
        }
    }

    private fun clearCorruptedConfig(): R2Config? {
        prefs.edit().clear().apply()
        return null
    }

    companion object {
        const val PREFS_NAME = "gym_slut_r2_credentials"
        private const val KEY_ACCOUNT_ID = "account_id"
        private const val KEY_BUCKET_NAME = "bucket_name"
        private const val KEY_ACCESS_KEY_ENC = "access_key_id_enc"
        private const val KEY_SECRET_KEY_ENC = "secret_access_key_enc"
        private const val KEY_PREFIX = "key_prefix"
        private const val KEY_CUSTOM_ENDPOINT = "custom_endpoint_url"
    }
}
