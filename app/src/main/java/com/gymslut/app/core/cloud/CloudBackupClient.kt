package com.gymslut.app.core.cloud

import java.io.File

interface CloudBackupClient {
    suspend fun testConnection(config: R2Config)

    suspend fun uploadObject(
        config: R2Config,
        key: String,
        file: File,
        contentType: String = "application/zip"
    )

    suspend fun listObjects(
        config: R2Config,
        prefix: String
    ): List<RemoteBackupObject>

    suspend fun downloadObject(
        config: R2Config,
        key: String,
        destinationFile: File
    )

    suspend fun deleteObject(
        config: R2Config,
        key: String
    )
}
