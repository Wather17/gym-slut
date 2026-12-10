package com.gymslut.app.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.ExifInterface
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CatalogMediaStorageTest {

    private lateinit var context: Context
    private lateinit var storage: AndroidCatalogMediaStorage

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        storage = AndroidCatalogMediaStorage(context)
        storage.clearAllCustomMedia()
    }

    @After
    fun teardown() {
        storage.clearAllCustomMedia()
    }

    @Test
    fun pathsValidation_rejectsTraversalAndAbsolutePaths() {
        assertTrue(CatalogMediaPaths.isValidRelativePath("equipment/abc-123_4.jpg"))
        assertTrue(CatalogMediaPaths.isValidRelativePath("exercises/photo_1.webp"))
        assertFalse(CatalogMediaPaths.isValidRelativePath(null))
        assertFalse(CatalogMediaPaths.isValidRelativePath(""))
        assertFalse(CatalogMediaPaths.isValidRelativePath("../secret.jpg"))
        assertFalse(CatalogMediaPaths.isValidRelativePath("equipment/../exercises/a.jpg"))
        assertFalse(CatalogMediaPaths.isValidRelativePath("/data/user/0/app/a.jpg"))
        assertFalse(CatalogMediaPaths.isValidRelativePath("other/abc.jpg"))
        assertFalse(CatalogMediaPaths.isValidRelativePath("equipment/abc.gif"))
    }

    @Test
    fun saveFromUri_downscalesLargeImageAndPersistsInCatalogMedia() = runTest {
        val sourceFile = File(context.cacheDir, "large_test.png")
        val largeBitmap = Bitmap.createBitmap(2400, 1200, Bitmap.Config.ARGB_8888)
        largeBitmap.eraseColor(Color.MAGENTA)
        FileOutputStream(sourceFile).use { out ->
            largeBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        largeBitmap.recycle()

        val result = storage.saveFromUri(MediaKind.EQUIPMENT, Uri.fromFile(sourceFile))
        sourceFile.delete()

        assertTrue(result.isSuccess)
        val relPath = result.getOrThrow()
        assertTrue(relPath.startsWith("equipment/"))
        assertTrue(relPath.endsWith(".jpg"))

        val savedFile = storage.resolveFile(relPath)
        assertNotNull(savedFile)
        assertTrue(savedFile!!.length() > 0L)
        val decodedBounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(savedFile.absolutePath, decodedBounds)
        assertTrue(decodedBounds.outWidth <= AndroidCatalogMediaStorage.MAX_IMAGE_DIMENSION_PX)
        assertTrue(decodedBounds.outHeight <= AndroidCatalogMediaStorage.MAX_IMAGE_DIMENSION_PX)

        val stats = storage.inspectStats()
        assertEquals(1, stats.fileCount)
        assertTrue(stats.totalBytes > 0L)
        assertEquals(setOf(relPath), storage.listRelativePaths())

        storage.deleteImage(relPath)
        assertNull(storage.resolveFile(relPath))
        assertEquals(0, storage.inspectStats().fileCount)
    }

    @Test
    fun resolveFile_rejectsPathTraversalAndMissingOrEmptyFiles() = runTest {
        assertNull(storage.resolveFile("../outside.jpg"))
        assertNull(storage.resolveFile("equipment/does_not_exist.jpg"))

        val emptyDir = File(storage.mediaRootDir(), "exercises").apply { mkdirs() }
        val emptyFile = File(emptyDir, "empty.jpg").apply { createNewFile() }
        assertNull(storage.resolveFile("exercises/empty.jpg"))
        emptyFile.delete()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun applyExifOrientation_handlesAllOrientations() {
        data class ExpectedOrientation(
            val orientation: Int,
            val width: Int,
            val height: Int,
            val corners: List<Int>
        )

        val expected = listOf(
            ExpectedOrientation(
                ExifInterface.ORIENTATION_NORMAL,
                8,
                4,
                listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW)
            ),
            ExpectedOrientation(
                ExifInterface.ORIENTATION_ROTATE_90,
                4,
                8,
                listOf(Color.BLUE, Color.RED, Color.YELLOW, Color.GREEN)
            ),
            ExpectedOrientation(
                ExifInterface.ORIENTATION_ROTATE_180,
                8,
                4,
                listOf(Color.YELLOW, Color.BLUE, Color.GREEN, Color.RED)
            ),
            ExpectedOrientation(
                ExifInterface.ORIENTATION_ROTATE_270,
                4,
                8,
                listOf(Color.GREEN, Color.YELLOW, Color.RED, Color.BLUE)
            ),
            ExpectedOrientation(
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL,
                8,
                4,
                listOf(Color.GREEN, Color.RED, Color.YELLOW, Color.BLUE)
            ),
            ExpectedOrientation(
                ExifInterface.ORIENTATION_FLIP_VERTICAL,
                8,
                4,
                listOf(Color.BLUE, Color.YELLOW, Color.RED, Color.GREEN)
            ),
            ExpectedOrientation(
                ExifInterface.ORIENTATION_TRANSPOSE,
                4,
                8,
                listOf(Color.RED, Color.BLUE, Color.GREEN, Color.YELLOW)
            ),
            ExpectedOrientation(
                ExifInterface.ORIENTATION_TRANSVERSE,
                4,
                8,
                listOf(Color.YELLOW, Color.GREEN, Color.BLUE, Color.RED)
            )
        )

        expected.forEach { item ->
            val src = Bitmap.createBitmap(8, 4, Bitmap.Config.ARGB_8888).apply {
                for (y in 0 until height) {
                    for (x in 0 until width) {
                        val color = when {
                            x < width / 2 && y < height / 2 -> Color.RED
                            x >= width / 2 && y < height / 2 -> Color.GREEN
                            x < width / 2 -> Color.BLUE
                            else -> Color.YELLOW
                        }
                        setPixel(x, y, color)
                    }
                }
            }
            assertEquals(Color.RED, src.getPixel(2, 1))
            assertEquals(Color.GREEN, src.getPixel(6, 1))
            assertEquals(Color.BLUE, src.getPixel(2, 3))
            assertEquals(Color.YELLOW, src.getPixel(6, 3))
            val result = AndroidCatalogMediaStorage.applyExifOrientation(src, item.orientation)
            try {
                assertEquals("width for orientation ${item.orientation}", item.width, result.width)
                assertEquals("height for orientation ${item.orientation}", item.height, result.height)
                val leftX = result.width / 4
                val rightX = result.width * 3 / 4
                val topY = result.height / 4
                val bottomY = result.height * 3 / 4
                val actualCorners = listOf(
                    result.getPixel(leftX, topY),
                    result.getPixel(rightX, topY),
                    result.getPixel(leftX, bottomY),
                    result.getPixel(rightX, bottomY)
                )
                assertEquals(
                    "corner mapping for orientation ${item.orientation}",
                    item.corners,
                    actualCorners
                )
            } finally {
                if (result !== src && !result.isRecycled) result.recycle()
                if (!src.isRecycled) src.recycle()
            }
        }
    }

    @Test
    fun saveFromUri_appliesExifRotate90Orientation() = runTest {
        val sourceFile = File(context.cacheDir, "exif_rotate_90_test.jpg")
        val bitmap = Bitmap.createBitmap(20, 10, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.MAGENTA)
        }
        try {
            FileOutputStream(sourceFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 100, out)
            }
            ExifInterface(sourceFile.absolutePath).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
                saveAttributes()
            }

            val relativePath = storage.saveFromUri(MediaKind.EQUIPMENT, Uri.fromFile(sourceFile)).getOrThrow()
            val savedFile = storage.resolveFile(relativePath)
            assertNotNull(savedFile)
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(savedFile!!.absolutePath, bounds)
            assertEquals(10, bounds.outWidth)
            assertEquals(20, bounds.outHeight)
        } finally {
            bitmap.recycle()
            sourceFile.delete()
        }
    }

    @Test
    fun createTempCameraCaptureUri_cleansStaleCacheAndHandlesMissingSource() = runTest {
        val cacheDir = File(context.cacheDir, AndroidCatalogMediaStorage.CAMERA_CACHE_FOLDER).apply { mkdirs() }
        val staleFile = File(cacheDir, "stale.jpg").apply {
            writeBytes(byteArrayOf(1, 2, 3))
            setLastModified(System.currentTimeMillis() - 48L * 60L * 60L * 1000L)
        }
        val freshFile = File(cacheDir, "fresh.jpg").apply {
            writeBytes(byteArrayOf(4, 5, 6))
        }

        val captureResult = storage.createTempCameraCapture()
        assertNotNull(captureResult)
        assertFalse(staleFile.exists())
        assertTrue(freshFile.exists())

        val missingResult = storage.saveFromUri(
            MediaKind.EQUIPMENT,
            Uri.fromFile(File(context.cacheDir, "does_not_exist.jpg"))
        )
        assertTrue(missingResult.isFailure)

        captureResult?.second?.delete()
        freshFile.delete()
    }
}
