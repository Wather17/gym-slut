package com.gymslut.app.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt

enum class MediaKind(val folder: String) {
    EQUIPMENT("equipment"),
    EXERCISES("exercises")
}

data class MediaStorageStats(
    val fileCount: Int,
    val totalBytes: Long
)

object CatalogMediaPaths {
    private val VALID_RELATIVE_PATH_REGEX =
        Regex("^(equipment|exercises)/[a-zA-Z0-9_-]+\\.(jpg|jpeg|png|webp)$")

    fun isValidRelativePath(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        return VALID_RELATIVE_PATH_REGEX.matches(path)
    }
}

/**
 * Contrato de armazenamento local seguro de fotos do catálogo em `filesDir/catalog_media/`.
 */
interface CatalogMediaStorage {
    suspend fun saveFromUri(kind: MediaKind, sourceUri: Uri): Result<String>
    suspend fun saveBitmap(kind: MediaKind, bitmap: Bitmap): String
    fun resolveFile(relativePath: String?): File?
    fun deleteImage(relativePath: String?)
    fun clearAllCustomMedia()
    fun listRelativePaths(): Set<String>
    fun inspectStats(): MediaStorageStats
    fun mediaRootDir(): File?
    fun createTempCameraCapture(): Pair<Uri, File>?
    fun deleteTempFile(file: File?)
}

object NoOpCatalogMediaStorage : CatalogMediaStorage {
    override suspend fun saveFromUri(kind: MediaKind, sourceUri: Uri): Result<String> =
        Result.failure(UnsupportedOperationException("Armazenamento de mídia indisponível."))

    override suspend fun saveBitmap(kind: MediaKind, bitmap: Bitmap): String =
        throw UnsupportedOperationException("Armazenamento de mídia indisponível.")

    override fun resolveFile(relativePath: String?): File? = null
    override fun deleteImage(relativePath: String?) = Unit
    override fun clearAllCustomMedia() = Unit
    override fun listRelativePaths(): Set<String> = emptySet()
    override fun inspectStats(): MediaStorageStats = MediaStorageStats(0, 0L)
    override fun mediaRootDir(): File? = null
    override fun createTempCameraCapture(): Pair<Uri, File>? = null
    override fun deleteTempFile(file: File?) = Unit
}

@Singleton
class AndroidCatalogMediaStorage @Inject constructor(
    @ApplicationContext private val context: Context
) : CatalogMediaStorage {

    private val rootDir: File
        get() = File(context.filesDir, ROOT_FOLDER_NAME)

    private val rootCanonicalPath: String? by lazy {
        runCatching { rootDir.canonicalPath }.getOrNull()
    }

    private val cameraCacheDir: File
        get() = File(context.cacheDir, CAMERA_CACHE_FOLDER)

    override suspend fun saveFromUri(kind: MediaKind, sourceUri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            var decoded: Bitmap? = null
            var oriented: Bitmap? = null
            try {
                val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOptions)
                } ?: throw IllegalArgumentException("Não foi possível abrir a imagem selecionada.")

                if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
                    throw IllegalArgumentException("Arquivo de imagem inválido ou corrompido.")
                }

                val sampleSize = calculateInSampleSize(
                    width = boundsOptions.outWidth,
                    height = boundsOptions.outHeight,
                    maxDimension = MAX_IMAGE_DIMENSION_PX
                )
                val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                decoded = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOptions)
                } ?: throw IllegalArgumentException("Não foi possível decodificar a imagem.")

                val exifOrientation = runCatching {
                    context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                        ExifInterface(stream).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL
                        )
                    } ?: ExifInterface.ORIENTATION_NORMAL
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

                oriented = applyExifOrientation(decoded, exifOrientation)
                if (oriented !== decoded) {
                    decoded.recycle()
                    decoded = null
                }
                Result.success(persistBitmapInternal(kind, oriented))
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Result.failure(t)
            } finally {
                oriented?.let { if (!it.isRecycled) it.recycle() }
                decoded?.let { if (!it.isRecycled) it.recycle() }
            }
        }

    override suspend fun saveBitmap(kind: MediaKind, bitmap: Bitmap): String =
        withContext(Dispatchers.IO) {
            persistBitmapInternal(kind, bitmap)
        }

    override fun resolveFile(relativePath: String?): File? {
        if (!CatalogMediaPaths.isValidRelativePath(relativePath)) return null
        val path = relativePath ?: return null
        val rootCanonical = rootCanonicalPath ?: return null
        val target = File(rootDir, path)
        val targetCanonical = runCatching { target.canonicalPath }.getOrNull() ?: return null
        if (!targetCanonical.startsWith("$rootCanonical${File.separator}")) return null
        return target.takeIf { it.isFile && it.length() > 0L }
    }

    override fun deleteImage(relativePath: String?) {
        if (!CatalogMediaPaths.isValidRelativePath(relativePath)) return
        val path = relativePath ?: return
        val rootCanonical = rootCanonicalPath ?: return
        val target = File(rootDir, path)
        val targetCanonical = runCatching { target.canonicalPath }.getOrNull() ?: return
        if (targetCanonical.startsWith("$rootCanonical${File.separator}") && target.exists()) {
            target.delete()
        }
    }

    override fun clearAllCustomMedia() {
        if (rootDir.exists()) {
            rootDir.deleteRecursively()
        }
    }

    override fun listRelativePaths(): Set<String> {
        if (!rootDir.exists()) return emptySet()
        val result = mutableSetOf<String>()
        MediaKind.entries.forEach { kind ->
            val dir = File(rootDir, kind.folder)
            dir.listFiles()?.forEach { file ->
                if (file.isFile) {
                    val rel = "${kind.folder}/${file.name}"
                    if (CatalogMediaPaths.isValidRelativePath(rel)) {
                        result.add(rel)
                    }
                }
            }
        }
        return result
    }

    override fun inspectStats(): MediaStorageStats {
        if (!rootDir.exists()) return MediaStorageStats(0, 0L)
        var count = 0
        var bytes = 0L
        MediaKind.entries.forEach { kind ->
            val dir = File(rootDir, kind.folder)
            dir.listFiles()?.forEach { file ->
                if (file.isFile) {
                    count++
                    bytes += file.length()
                }
            }
        }
        return MediaStorageStats(fileCount = count, totalBytes = bytes)
    }

    override fun mediaRootDir(): File = rootDir

    override fun createTempCameraCapture(): Pair<Uri, File>? {
        return runCatching {
            if (!cameraCacheDir.exists()) {
                cameraCacheDir.mkdirs()
            } else {
                val cutoffMs = System.currentTimeMillis() - STALE_CAMERA_CACHE_MAX_AGE_MS
                cameraCacheDir.listFiles()?.forEach { stale ->
                    if (stale.isFile && stale.lastModified() < cutoffMs) {
                        runCatching { stale.delete() }
                    }
                }
            }
            val file = File(cameraCacheDir, "capture_${UUID.randomUUID()}.jpg")
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            uri to file
        }.getOrNull()
    }

    override fun deleteTempFile(file: File?) {
        if (file != null && file.exists()) {
            file.delete()
        }
    }

    private fun persistBitmapInternal(kind: MediaKind, source: Bitmap): String {
        var scaled: Bitmap? = null
        val folder = File(rootDir, kind.folder).apply { mkdirs() }
        val fileName = "${UUID.randomUUID()}.jpg"
        val destFile = File(folder, fileName)
        var succeeded = false
        try {
            scaled = scaleDownIfNeeded(source, MAX_IMAGE_DIMENSION_PX)
            FileOutputStream(destFile).use { out ->
                val ok = scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                if (!ok) {
                    throw IllegalStateException("Falha ao salvar imagem comprimida.")
                }
            }
            succeeded = true
            return "${kind.folder}/$fileName"
        } finally {
            if (scaled != null && scaled !== source && !scaled.isRecycled) {
                scaled.recycle()
            }
            if (!succeeded && destFile.exists()) {
                destFile.delete()
            }
        }
    }

    companion object {
        const val ROOT_FOLDER_NAME = "catalog_media"
        const val CAMERA_CACHE_FOLDER = "camera_captures"
        const val MAX_IMAGE_DIMENSION_PX = 1080
        const val JPEG_QUALITY = 82
        private const val STALE_CAMERA_CACHE_MAX_AGE_MS = 24L * 60L * 60L * 1000L

        internal fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
            var inSampleSize = 1
            val largest = max(width, height)
            if (largest > maxDimension) {
                while ((largest / inSampleSize) / 2 >= maxDimension) {
                    inSampleSize *= 2
                }
            }
            return inSampleSize
        }

        internal fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
            val largest = max(bitmap.width, bitmap.height)
            if (largest <= maxDimension || bitmap.width <= 0 || bitmap.height <= 0) {
                return bitmap
            }
            val ratio = maxDimension.toFloat() / largest.toFloat()
            val targetWidth = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
            val targetHeight = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
            return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
        }

        internal fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> {
                    matrix.postRotate(90f)
                    matrix.postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_TRANSVERSE -> {
                    matrix.postRotate(270f)
                    matrix.postScale(-1f, 1f)
                }
                else -> return bitmap
            }
            return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }
    }
}
