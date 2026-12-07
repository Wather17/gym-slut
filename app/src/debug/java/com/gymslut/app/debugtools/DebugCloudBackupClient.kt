package com.gymslut.app.debugtools

import android.content.Context
import com.gymslut.app.core.cloud.CloudBackupClient
import com.gymslut.app.core.cloud.CloudBackupErrorCategory
import com.gymslut.app.core.cloud.CloudBackupException
import com.gymslut.app.core.cloud.R2Config
import com.gymslut.app.core.cloud.R2S3Client
import com.gymslut.app.core.cloud.RemoteBackupObject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DebugCloudBackupClient internal constructor(
    private val cacheRootDir: File,
    private val realClient: R2S3Client,
    private val overrideStore: DebugCloudBackupOverrideStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : CloudBackupClient {

    @Inject
    constructor(
        @ApplicationContext context: Context,
        realClient: R2S3Client,
        overrideStore: DebugCloudBackupOverrideStore
    ) : this(
        cacheRootDir = context.cacheDir,
        realClient = realClient,
        overrideStore = overrideStore,
        ioDispatcher = Dispatchers.IO
    )

    private val fakeBucketDir: File
        get() = File(cacheRootDir, FAKE_BUCKET_DIR)

    override suspend fun testConnection(config: R2Config) {
        when (overrideStore.mode.value) {
            DebugCloudBackupMode.REAL -> realClient.testConnection(config)
            DebugCloudBackupMode.MOCK_SUCCESS -> {
                config.validated()
            }
            DebugCloudBackupMode.MOCK_NETWORK_ERROR -> throw CloudBackupException(
                category = CloudBackupErrorCategory.NETWORK,
                message = "Erro de rede simulado (Debug)."
            )
            DebugCloudBackupMode.MOCK_AUTH_ERROR -> throw CloudBackupException(
                category = CloudBackupErrorCategory.AUTH,
                message = "Acesso negado simulado (HTTP 403 Debug).",
                httpStatusCode = 403
            )
        }
    }

    override suspend fun uploadObject(
        config: R2Config,
        key: String,
        file: File,
        contentType: String
    ) {
        when (overrideStore.mode.value) {
            DebugCloudBackupMode.REAL -> realClient.uploadObject(config, key, file, contentType)
            DebugCloudBackupMode.MOCK_SUCCESS -> withContext(ioDispatcher) {
                config.validated()
                val target = resolveFakeObjectFile(key)
                target.parentFile?.mkdirs()
                file.copyTo(target, overwrite = true)
            }
            DebugCloudBackupMode.MOCK_NETWORK_ERROR -> throw CloudBackupException(
                category = CloudBackupErrorCategory.NETWORK,
                message = "Erro de rede simulado (Debug)."
            )
            DebugCloudBackupMode.MOCK_AUTH_ERROR -> throw CloudBackupException(
                category = CloudBackupErrorCategory.AUTH,
                message = "Acesso negado simulado (HTTP 403 Debug).",
                httpStatusCode = 403
            )
        }
    }

    override suspend fun listObjects(config: R2Config, prefix: String): List<RemoteBackupObject> {
        return when (overrideStore.mode.value) {
            DebugCloudBackupMode.REAL -> realClient.listObjects(config, prefix)
            DebugCloudBackupMode.MOCK_SUCCESS -> withContext(ioDispatcher) {
                config.validated()
                val root = fakeBucketDir
                if (!root.exists()) return@withContext emptyList()
                root.walkTopDown()
                    .filter { it.isFile }
                    .mapNotNull { file ->
                        val relKey = file.relativeTo(root).invariantSeparatorsPath
                        if (!relKey.startsWith(prefix)) return@mapNotNull null
                        RemoteBackupObject(
                            key = relKey,
                            lastModifiedEpochMs = file.lastModified(),
                            sizeBytes = file.length(),
                            eTag = "debug-${file.length()}"
                        )
                    }
                    .sortedWith(
                        compareByDescending<RemoteBackupObject> { it.lastModifiedEpochMs }
                            .thenByDescending { it.key }
                    )
                    .toList()
            }
            DebugCloudBackupMode.MOCK_NETWORK_ERROR -> throw CloudBackupException(
                category = CloudBackupErrorCategory.NETWORK,
                message = "Erro de rede simulado (Debug)."
            )
            DebugCloudBackupMode.MOCK_AUTH_ERROR -> throw CloudBackupException(
                category = CloudBackupErrorCategory.AUTH,
                message = "Acesso negado simulado (HTTP 403 Debug).",
                httpStatusCode = 403
            )
        }
    }

    override suspend fun downloadObject(config: R2Config, key: String, destinationFile: File) {
        when (overrideStore.mode.value) {
            DebugCloudBackupMode.REAL -> realClient.downloadObject(config, key, destinationFile)
            DebugCloudBackupMode.MOCK_SUCCESS -> withContext(ioDispatcher) {
                config.validated()
                val source = resolveFakeObjectFile(key)
                if (!source.exists() || !source.isFile) {
                    throw CloudBackupException(
                        category = CloudBackupErrorCategory.NOT_FOUND,
                        message = "Snapshot não encontrado no bucket simulado (404).",
                        httpStatusCode = 404
                    )
                }
                destinationFile.parentFile?.mkdirs()
                source.copyTo(destinationFile, overwrite = true)
            }
            DebugCloudBackupMode.MOCK_NETWORK_ERROR -> throw CloudBackupException(
                category = CloudBackupErrorCategory.NETWORK,
                message = "Erro de rede simulado (Debug)."
            )
            DebugCloudBackupMode.MOCK_AUTH_ERROR -> throw CloudBackupException(
                category = CloudBackupErrorCategory.AUTH,
                message = "Acesso negado simulado (HTTP 403 Debug).",
                httpStatusCode = 403
            )
        }
    }

    override suspend fun deleteObject(config: R2Config, key: String) {
        when (overrideStore.mode.value) {
            DebugCloudBackupMode.REAL -> realClient.deleteObject(config, key)
            DebugCloudBackupMode.MOCK_SUCCESS -> withContext(ioDispatcher) {
                config.validated()
                val target = resolveFakeObjectFile(key)
                if (target.exists()) {
                    target.delete()
                }
            }
            DebugCloudBackupMode.MOCK_NETWORK_ERROR -> throw CloudBackupException(
                category = CloudBackupErrorCategory.NETWORK,
                message = "Erro de rede simulado (Debug)."
            )
            DebugCloudBackupMode.MOCK_AUTH_ERROR -> throw CloudBackupException(
                category = CloudBackupErrorCategory.AUTH,
                message = "Acesso negado simulado (HTTP 403 Debug).",
                httpStatusCode = 403
            )
        }
    }

    suspend fun countFakeSnapshots(): Int = withContext(ioDispatcher) {
        val root = fakeBucketDir
        if (!root.exists()) return@withContext 0
        root.walkTopDown().count { it.isFile && it.name.endsWith(".zip") }
    }

    suspend fun clearFakeBucket() = withContext(ioDispatcher) {
        val root = fakeBucketDir
        if (root.exists()) {
            root.deleteRecursively()
        }
    }

    private fun resolveFakeObjectFile(key: String): File {
        val clean = key.trimStart('/')
        require(clean.isNotEmpty() && !clean.contains("..")) { "Chave inválida: $key" }
        val rootCanonical = fakeBucketDir.canonicalFile
        val target = File(rootCanonical, clean).canonicalFile
        require(target.path.startsWith(rootCanonical.path + File.separator)) { "Caminho fora do bucket simulado." }
        return target
    }

    companion object {
        const val FAKE_BUCKET_DIR = "debug_fake_r2"
    }
}
