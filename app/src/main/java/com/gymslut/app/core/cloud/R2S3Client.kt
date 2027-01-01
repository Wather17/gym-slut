package com.gymslut.app.core.cloud

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class R2S3Client @Inject constructor(
    private val signer: AwsSigV4Signer,
    private val xmlParser: S3ListXmlParser
) : CloudBackupClient {

    constructor() : this(AwsSigV4Signer(), S3ListXmlParser())

    override suspend fun testConnection(config: R2Config) = withContext(Dispatchers.IO) {
        val valid = config.validated()
        val query = linkedMapOf(
            "list-type" to "2",
            "max-keys" to "1",
            "prefix" to valid.keyPrefix
        )
        executeSignedRequest(
            config = valid,
            method = "GET",
            objectKey = null,
            queryParams = query
        ) { conn ->
            ensureSuccess(conn)
        }
    }

    override suspend fun uploadObject(
        config: R2Config,
        key: String,
        file: File,
        contentType: String
    ) = withContext(Dispatchers.IO) {
        val valid = config.validated()
        requireObjectKey(key)
        if (!file.exists() || !file.isFile) {
            throw CloudBackupException(
                category = CloudBackupErrorCategory.INVALID_CONFIG,
                message = "Arquivo de backup não encontrado para envio."
            )
        }
        val payloadHash = signer.sha256Hex(file)
        executeSignedRequest(
            config = valid,
            method = "PUT",
            objectKey = key,
            payloadSha256Hex = payloadHash,
            contentType = contentType,
            fixedContentLength = file.length()
        ) { conn ->
            FileInputStream(file).use { input ->
                conn.outputStream.use { output ->
                    val buffer = ByteArray(STREAM_BUFFER_SIZE)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            }
            ensureSuccess(conn)
        }
    }

    override suspend fun listObjects(
        config: R2Config,
        prefix: String
    ): List<RemoteBackupObject> = listObjects(config, prefix, MAX_LIST_PAGES)

    internal suspend fun listObjects(
        config: R2Config,
        prefix: String,
        maxPages: Int
    ): List<RemoteBackupObject> = withContext(Dispatchers.IO) {
        val valid = config.validated()
        val allItems = mutableListOf<RemoteBackupObject>()
        var continuationToken: String? = null
        var pageCount = 0

        while (true) {
            pageCount++
            if (pageCount > maxPages) {
                throw CloudBackupException(
                    category = CloudBackupErrorCategory.SERVER,
                    message = "Listagem de backups excedeu o limite máximo de $maxPages páginas."
                )
            }
            val query = linkedMapOf(
                "list-type" to "2",
                "prefix" to prefix
            )
            if (!continuationToken.isNullOrBlank()) {
                query["continuation-token"] = continuationToken
            }
            val page = executeSignedRequest(
                config = valid,
                method = "GET",
                objectKey = null,
                queryParams = query
            ) { conn ->
                ensureSuccess(conn, closeInputStream = false)
                conn.inputStream.use { xmlParser.parsePage(it) }
            }
            allItems.addAll(page.items)
            if (!page.isTruncated || page.nextContinuationToken.isNullOrBlank()) {
                break
            }
            if (page.nextContinuationToken == continuationToken) {
                throw CloudBackupException(
                    category = CloudBackupErrorCategory.SERVER,
                    message = "Paginação S3 retornou token repetido."
                )
            }
            continuationToken = page.nextContinuationToken
        }

        allItems.sortedWith(
            compareByDescending<RemoteBackupObject> { it.lastModifiedEpochMs }
                .thenByDescending { it.key }
        )
    }

    override suspend fun downloadObject(
        config: R2Config,
        key: String,
        destinationFile: File
    ) = downloadObject(config, key, destinationFile, MAX_DOWNLOAD_BYTES)

    internal suspend fun downloadObject(
        config: R2Config,
        key: String,
        destinationFile: File,
        maxBytes: Long
    ) = withContext(Dispatchers.IO) {
        val valid = config.validated()
        requireObjectKey(key)
        destinationFile.parentFile?.mkdirs()
        try {
            executeSignedRequest(
                config = valid,
                method = "GET",
                objectKey = key
            ) { conn ->
                ensureSuccess(conn, closeInputStream = false)
                val declaredLength = conn.contentLengthLong
                if (declaredLength > maxBytes) {
                    throw CloudBackupException(
                        category = CloudBackupErrorCategory.SERVER,
                        message = "Arquivo de backup excede o limite máximo de $maxBytes bytes."
                    )
                }
                conn.inputStream.use { input ->
                    FileOutputStream(destinationFile).use { output ->
                        val buffer = ByteArray(STREAM_BUFFER_SIZE)
                        var totalRead = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            totalRead += read
                            if (totalRead > maxBytes) {
                                throw CloudBackupException(
                                    category = CloudBackupErrorCategory.SERVER,
                                    message = "Arquivo de backup excede o limite máximo de $maxBytes bytes."
                                )
                            }
                            output.write(buffer, 0, read)
                        }
                        output.flush()
                    }
                }
            }
        } catch (t: Throwable) {
            if (destinationFile.exists()) {
                destinationFile.delete()
            }
            throw t
        }
    }

    override suspend fun deleteObject(
        config: R2Config,
        key: String
    ) = withContext(Dispatchers.IO) {
        val valid = config.validated()
        requireObjectKey(key)
        executeSignedRequest(
            config = valid,
            method = "DELETE",
            objectKey = key
        ) { conn ->
            ensureSuccess(conn)
        }
    }

    private fun <T> executeSignedRequest(
        config: R2Config,
        method: String,
        objectKey: String?,
        queryParams: Map<String, String> = emptyMap(),
        payloadSha256Hex: String = AwsSigV4Signer.EMPTY_SHA256,
        contentType: String? = null,
        fixedContentLength: Long? = null,
        block: (HttpURLConnection) -> T
    ): T {
        val baseUrl = config.resolveBaseUrl()
        val rawPath = buildPath(config.bucketName, objectKey)
        val encodedPath = AwsSigV4Signer.encodePathSegments(rawPath)
        val queryString = AwsSigV4Signer.buildCanonicalQueryString(queryParams)
        val fullUrl = buildString {
            append(baseUrl)
            append(encodedPath)
            if (queryString.isNotEmpty()) {
                append('?').append(queryString)
            }
        }
        val url = URL(fullUrl)
        val headers = signer.sign(
            method = method,
            url = url,
            queryParams = queryParams,
            payloadSha256Hex = payloadSha256Hex,
            accessKeyId = config.accessKeyId,
            secretAccessKey = config.secretAccessKey,
            canonicalUri = encodedPath
        )

        var conn: HttpURLConnection? = null
        return try {
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                useCaches = false
                instanceFollowRedirects = false
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
                if (contentType != null) {
                    setRequestProperty("Content-Type", contentType)
                }
                if (fixedContentLength != null) {
                    doOutput = true
                    setFixedLengthStreamingMode(fixedContentLength)
                }
            }
            block(conn)
        } catch (e: CancellationException) {
            throw e
        } catch (e: CloudBackupException) {
            throw e
        } catch (e: IOException) {
            throw CloudBackupException(
                category = CloudBackupErrorCategory.NETWORK,
                message = "Falha de conexão com o Cloudflare R2. Verifique sua internet e o endpoint.",
                cause = e
            )
        } catch (e: Exception) {
            throw CloudBackupException(
                category = CloudBackupErrorCategory.UNKNOWN,
                message = "Erro inesperado ao comunicar com a nuvem.",
                cause = e
            )
        } finally {
            conn?.disconnect()
        }
    }

    private fun ensureSuccess(conn: HttpURLConnection, closeInputStream: Boolean = true) {
        val code = conn.responseCode
        if (code in 200..299) {
            if (closeInputStream) {
                runCatching { conn.inputStream?.close() }
            }
            return
        }
        runCatching { conn.errorStream?.close() }
        val category = when (code) {
            401, 403 -> CloudBackupErrorCategory.AUTH
            404 -> CloudBackupErrorCategory.NOT_FOUND
            400 -> CloudBackupErrorCategory.INVALID_CONFIG
            408, 429, in 500..599 -> CloudBackupErrorCategory.SERVER
            else -> CloudBackupErrorCategory.UNKNOWN
        }
        val message = when (category) {
            CloudBackupErrorCategory.AUTH ->
                "Acesso negado pelo Cloudflare R2 (HTTP $code). Verifique Access Key, Secret Key e permissões do bucket."
            CloudBackupErrorCategory.NOT_FOUND ->
                "Bucket ou arquivo não encontrado no Cloudflare R2 (HTTP 404)."
            CloudBackupErrorCategory.INVALID_CONFIG ->
                "Requisição rejeitada pelo Cloudflare R2 (HTTP $code). Verifique as configurações do bucket."
            CloudBackupErrorCategory.SERVER ->
                "Serviço Cloudflare R2 temporariamente indisponível (HTTP $code). Tente novamente."
            else ->
                "Falha na comunicação com o Cloudflare R2 (HTTP $code)."
        }
        throw CloudBackupException(
            category = category,
            message = message,
            httpStatusCode = code
        )
    }

    private fun buildPath(bucketName: String, objectKey: String?): String {
        val cleanBucket = bucketName.trim('/')
        return if (objectKey.isNullOrBlank()) {
            "/$cleanBucket"
        } else {
            val cleanKey = objectKey.trimStart('/')
            "/$cleanBucket/$cleanKey"
        }
    }

    private fun requireObjectKey(key: String) {
        if (key.isBlank() || key.contains("..") || key.contains('\\') || key.any { it.isISOControl() }) {
            throw CloudBackupException(
                category = CloudBackupErrorCategory.INVALID_CONFIG,
                message = "Chave de objeto inválida."
            )
        }
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 60_000
        private const val STREAM_BUFFER_SIZE = 8192
        const val MAX_LIST_PAGES = 50
        const val MAX_DOWNLOAD_BYTES = 110L * 1024 * 1024
    }
}
