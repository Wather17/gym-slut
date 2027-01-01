package com.gymslut.app.core.cloud

import com.gymslut.app.BuildConfig
import java.net.URI
import java.util.Locale

enum class CloudBackupErrorCategory {
    AUTH,
    NOT_FOUND,
    NETWORK,
    SERVER,
    INVALID_CONFIG,
    UNKNOWN
}

class CloudBackupException(
    val category: CloudBackupErrorCategory,
    override val message: String,
    val httpStatusCode: Int? = null,
    override val cause: Throwable? = null
) : Exception(message, cause)

data class R2Config(
    val accountId: String,
    val bucketName: String,
    val accessKeyId: String,
    val secretAccessKey: String,
    val keyPrefix: String = defaultKeyPrefix(),
    val customEndpointUrl: String? = null,
    internal val allowInsecureLocalhostForTesting: Boolean = false
) {
    fun validated(): R2Config {
        val trimmedEndpoint = customEndpointUrl?.trim()?.takeIf { it.isNotEmpty() }?.trimEnd('/')
        if (trimmedEndpoint != null) {
            validateEndpoint(trimmedEndpoint, allowInsecureLocalhostForTesting)
        }

        val trimmedAccountId = accountId.trim().lowercase(Locale.US)
        if (trimmedEndpoint == null) {
            if (trimmedAccountId.isEmpty() || !ACCOUNT_ID_REGEX.matches(trimmedAccountId)) {
                throw CloudBackupException(
                    category = CloudBackupErrorCategory.INVALID_CONFIG,
                    message = "Account ID inválido. Informe apenas caracteres alfanuméricos sem espaços."
                )
            }
        } else if (trimmedAccountId.isNotEmpty() && !ACCOUNT_ID_REGEX.matches(trimmedAccountId)) {
            throw CloudBackupException(
                category = CloudBackupErrorCategory.INVALID_CONFIG,
                message = "Account ID inválido. Informe apenas caracteres alfanuméricos sem espaços."
            )
        }

        val trimmedBucket = bucketName.trim()
        if (!BUCKET_NAME_REGEX.matches(trimmedBucket)) {
            throw CloudBackupException(
                category = CloudBackupErrorCategory.INVALID_CONFIG,
                message = "Nome do bucket inválido. Use de 3 a 63 caracteres (letras minúsculas, números e hífen)."
            )
        }

        val trimmedAccessKey = accessKeyId.trim()
        if (trimmedAccessKey.isEmpty()) {
            throw CloudBackupException(
                category = CloudBackupErrorCategory.INVALID_CONFIG,
                message = "Access Key ID é obrigatório."
            )
        }

        val trimmedSecretKey = secretAccessKey.trim()
        if (trimmedSecretKey.isEmpty()) {
            throw CloudBackupException(
                category = CloudBackupErrorCategory.INVALID_CONFIG,
                message = "Secret Access Key é obrigatória."
            )
        }

        val normalizedPrefix = normalizeKeyPrefix(keyPrefix)

        return copy(
            accountId = trimmedAccountId,
            bucketName = trimmedBucket,
            accessKeyId = trimmedAccessKey,
            secretAccessKey = trimmedSecretKey,
            keyPrefix = normalizedPrefix,
            customEndpointUrl = trimmedEndpoint
        )
    }

    fun resolveBaseUrl(): String {
        val valid = validated()
        return valid.customEndpointUrl
            ?: "https://${valid.accountId}.r2.cloudflarestorage.com"
    }

    override fun toString(): String {
        return "R2Config(accountId=$accountId, bucketName=$bucketName, keyPrefix=$keyPrefix, " +
            "customEndpointUrl=$customEndpointUrl, accessKeyId=***, secretAccessKey=***)"
    }

    companion object {
        private val ACCOUNT_ID_REGEX = Regex("^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?$")
        private val BUCKET_NAME_REGEX = Regex("^[a-z0-9][a-z0-9-]{1,61}[a-z0-9]$")

        fun defaultKeyPrefix(isDebug: Boolean = BuildConfig.DEBUG): String =
            if (isDebug) "gymslut-debug/" else "gymslut/"

        fun normalizeKeyPrefix(rawPrefix: String): String {
            val trimmed = rawPrefix.trim()
            if (trimmed.any { it.isISOControl() } || trimmed.contains("..") || trimmed.contains('\\')) {
                throw CloudBackupException(
                    category = CloudBackupErrorCategory.INVALID_CONFIG,
                    message = "Prefixo de chave inválido."
                )
            }
            val withoutLeadingSlash = trimmed.trimStart('/')
            if (withoutLeadingSlash.isEmpty()) {
                return ""
            }
            return if (withoutLeadingSlash.endsWith('/')) {
                withoutLeadingSlash
            } else {
                "$withoutLeadingSlash/"
            }
        }

        private fun validateEndpoint(endpoint: String, allowInsecureLocalhost: Boolean) {
            val uri = runCatching { URI(endpoint) }.getOrNull()
            val host = uri?.host?.lowercase(Locale.US)
            if (
                uri == null ||
                host.isNullOrBlank() ||
                uri.userInfo != null ||
                uri.query != null ||
                uri.fragment != null
            ) {
                throw CloudBackupException(
                    category = CloudBackupErrorCategory.INVALID_CONFIG,
                    message = "URL de endpoint inválida."
                )
            }
            val isHttps = uri.scheme.equals("https", ignoreCase = true)
            val isAllowedLocalHttp = allowInsecureLocalhost &&
                uri.scheme.equals("http", ignoreCase = true) &&
                (host == "127.0.0.1" || host == "localhost")
            if (!isHttps && !isAllowedLocalHttp) {
                throw CloudBackupException(
                    category = CloudBackupErrorCategory.INVALID_CONFIG,
                    message = "Endpoint personalizado deve usar HTTPS."
                )
            }
        }
    }
}
