package com.gymslut.app.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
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
}
