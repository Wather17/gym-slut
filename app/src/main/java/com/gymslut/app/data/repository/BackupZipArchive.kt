package com.gymslut.app.data.repository

import android.content.Context
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipInputStream

internal object BackupZipArchive {
    const val BACKUP_JSON_ENTRY = "backup.json"
    const val MEDIA_ENTRY_PREFIX = "media/"
    const val IO_BUFFER_SIZE = 8192
    val ZIP_MAGIC = byteArrayOf(0x50, 0x4B, 0x03, 0x04)

    fun readFullyUpTo(input: InputStream, buffer: ByteArray): Int {
        var total = 0
        while (total < buffer.size) {
            val read = input.read(buffer, total, buffer.size - total)
            if (read <= 0) break
            total += read
        }
        return total
    }

    fun cleanupOrphanOldMediaDirs(parentDir: File?) {
        parentDir?.listFiles()?.forEach { file ->
            if (file.isDirectory && file.name.startsWith("catalog_media_old_")) {
                runCatching { file.deleteRecursively() }
            }
        }
    }

    fun createStagingDir(context: Context?): File {
        val baseDir = context?.cacheDir ?: File(System.getProperty("java.io.tmpdir") ?: "/tmp")
        return File(baseDir, "backup_staging/${UUID.randomUUID()}").apply { mkdirs() }
    }

    fun validateZipEntryName(name: String, isDirectory: Boolean) {
        if (name.isBlank() || name.startsWith("/") || name.contains("\\") || name.contains("..")) {
            throw BackupValidationException("Arquivo ZIP inválido: caminho não permitido ($name).")
        }
        if (isDirectory) {
            val allowedDir = name == "media/" || name == "media/equipment/" || name == "media/exercises/"
            if (!allowedDir) {
                throw BackupValidationException("Arquivo ZIP inválido: diretório não permitido ($name).")
            }
            return
        }
        if (name != BACKUP_JSON_ENTRY && !name.startsWith(MEDIA_ENTRY_PREFIX)) {
            throw BackupValidationException("Arquivo ZIP inválido: entrada inesperada ($name).")
        }
    }

    fun readStreamLimited(input: InputStream, maxBytes: Long, errorMessage: String): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(IO_BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw BackupValidationException(errorMessage)
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    fun readZipEntryLimited(
        zipIn: ZipInputStream,
        maxEntryBytes: Long,
        currentTotalBytes: Long,
        maxTotalBytes: Long,
        entryTooLargeMessage: String
    ): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(IO_BUFFER_SIZE)
        var entryTotal = 0L
        while (true) {
            val read = zipIn.read(buffer)
            if (read <= 0) break
            entryTotal += read
            if (entryTotal > maxEntryBytes) {
                throw BackupValidationException(entryTooLargeMessage)
            }
            if (currentTotalBytes + entryTotal > maxTotalBytes) {
                throw BackupValidationException("Arquivo ZIP inválido: tamanho total descompactado excede 100 MB.")
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    fun copyZipEntryToFileLimited(
        zipIn: ZipInputStream,
        destFile: File,
        maxEntryBytes: Long,
        currentTotalBytes: Long,
        maxTotalBytes: Long
    ): Long {
        val buffer = ByteArray(IO_BUFFER_SIZE)
        var entryTotal = 0L
        FileOutputStream(destFile).use { out ->
            while (true) {
                val read = zipIn.read(buffer)
                if (read <= 0) break
                entryTotal += read
                if (entryTotal > maxEntryBytes) {
                    throw BackupValidationException("Arquivo ZIP inválido: imagem excede o limite de 5 MB.")
                }
                if (currentTotalBytes + entryTotal > maxTotalBytes) {
                    throw BackupValidationException("Arquivo ZIP inválido: tamanho total descompactado excede 100 MB.")
                }
                out.write(buffer, 0, read)
            }
        }
        return entryTotal
    }
}
