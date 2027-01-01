package com.gymslut.app.feature.catalog

import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Cable
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PrecisionManufacturing
import androidx.compose.material.icons.outlined.SportsGymnastics
import androidx.compose.material.icons.outlined.Weekend
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.PaddingValues
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.core.media.AndroidCatalogMediaStorage
import com.gymslut.app.core.media.ResolvedCatalogImage
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.localization.localizedLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private object CatalogBitmapMemoryCache {
    private val maxKb = minOf(
        (Runtime.getRuntime().maxMemory() / 1024L / 8L).toInt(),
        32 * 1024
    ).coerceAtLeast(4 * 1024)

    private val cache = object : LruCache<String, ImageBitmap>(maxKb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            ((value.width.toLong() * value.height.toLong() * 4L) / 1024L)
                .toInt()
                .coerceAtLeast(1)
    }

    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }
}

@Composable
internal fun rememberLocalFileBitmap(file: File, targetMaxPx: Int): ImageBitmap? {
    val state by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = file.absolutePath,
        key2 = targetMaxPx
    ) {
        value = withContext(Dispatchers.IO) {
            val cacheKey = "${file.absolutePath}:${file.lastModified()}:$targetMaxPx"
            CatalogBitmapMemoryCache.get(cacheKey)?.let { return@withContext it }
            decodeSampledBitmap(file, targetMaxPx)?.also { decoded ->
                CatalogBitmapMemoryCache.put(cacheKey, decoded)
            }
        }
    }
    return state
}

internal fun orientAndRecycleBitmap(
    decoded: android.graphics.Bitmap,
    transform: (android.graphics.Bitmap) -> android.graphics.Bitmap
): android.graphics.Bitmap {
    var oriented: android.graphics.Bitmap? = null
    return try {
        oriented = transform(decoded)
        oriented
    } finally {
        if (oriented !== decoded && !decoded.isRecycled) {
            decoded.recycle()
        }
    }
}

@Composable
internal fun rememberPreviewUriBitmap(uri: Uri?, targetMaxPx: Int = 512): ImageBitmap? {
    val context = LocalContext.current
    val state by produceState<ImageBitmap?>(initialValue = null, key1 = uri, key2 = targetMaxPx) {
        if (uri == null) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                val sampleSize = AndroidCatalogMediaStorage.calculateInSampleSize(
                    bounds.outWidth,
                    bounds.outHeight,
                    targetMaxPx
                )
                val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                } ?: return@runCatching null
                val oriented = orientAndRecycleBitmap(decoded) { bitmap ->
                    val exifOrientation = runCatching {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            ExifInterface(stream).getAttributeInt(
                                ExifInterface.TAG_ORIENTATION,
                                ExifInterface.ORIENTATION_NORMAL
                            )
                        } ?: ExifInterface.ORIENTATION_NORMAL
                    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
                    AndroidCatalogMediaStorage.applyExifOrientation(bitmap, exifOrientation)
                }
                oriented.asImageBitmap()
            }.getOrNull()
        }
    }
    return state
}

private fun decodeSampledBitmap(file: File, targetMaxPx: Int): ImageBitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        val sampleSize = AndroidCatalogMediaStorage.calculateInSampleSize(
            bounds.outWidth,
            bounds.outHeight,
            targetMaxPx
        )
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
    }.getOrNull()
}

internal fun placeholderIconForEquipment(category: EquipmentCategory): ImageVector = when (category) {
    EquipmentCategory.MACHINE -> Icons.Outlined.PrecisionManufacturing
    EquipmentCategory.FREE_WEIGHT -> Icons.Outlined.FitnessCenter
    EquipmentCategory.CABLE -> Icons.Outlined.Cable
    EquipmentCategory.BODYWEIGHT -> Icons.Outlined.SportsGymnastics
    EquipmentCategory.BENCH_RACK -> Icons.Outlined.Weekend
    EquipmentCategory.OTHER -> Icons.Outlined.FitnessCenter
}

internal fun placeholderIconForMuscle(muscle: MuscleGroup): ImageVector = when (muscle) {
    MuscleGroup.CORE -> Icons.Outlined.Bolt
    MuscleGroup.FULL_BODY -> Icons.Outlined.AccessibilityNew
    MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES, MuscleGroup.CALVES ->
        Icons.AutoMirrored.Outlined.DirectionsRun
    else -> Icons.Outlined.FitnessCenter
}

@Composable
internal fun CatalogMediaThumbnail(
    resolvedImage: ResolvedCatalogImage,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    val spacing = GymSlutTheme.spacing
    com.gymslut.app.core.designsystem.components.GymSlutInsetSurface(
        modifier = modifier.size(56.dp)
    ) {
        when (resolvedImage) {
            is ResolvedCatalogImage.LocalFile -> {
                val bitmap = rememberLocalFileBitmap(resolvedImage.file, targetMaxPx = 256)
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = contentDescription,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    PlaceholderIconBox(icon = Icons.Outlined.FitnessCenter)
                }
            }
            is ResolvedCatalogImage.EmbeddedDrawable -> {
                Image(
                    painter = painterResource(id = resolvedImage.resId),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            is ResolvedCatalogImage.EquipmentPlaceholder -> {
                PlaceholderIconBox(icon = placeholderIconForEquipment(resolvedImage.category))
            }
            is ResolvedCatalogImage.MusclePlaceholder -> {
                PlaceholderIconBox(icon = placeholderIconForMuscle(resolvedImage.muscle))
            }
        }
    }
}

@Composable
internal fun CatalogMediaHero(
    resolvedImage: ResolvedCatalogImage,
    contentDescription: String?,
    subtitle: String? = null,
    badgeText: String? = null,
    onClickExpand: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val spacing = GymSlutTheme.spacing
    val locale = rememberAppLocale()
    val canExpand = resolvedImage.isRealOrEmbedded && onClickExpand != null
    com.gymslut.app.core.designsystem.components.GymSlutInsetSurface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(MaterialTheme.shapes.medium),
        shape = MaterialTheme.shapes.medium
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (canExpand) Modifier.clickable { onClickExpand?.invoke() } else Modifier)
            ) {
                when (resolvedImage) {
                    is ResolvedCatalogImage.LocalFile -> {
                        val bitmap = rememberLocalFileBitmap(resolvedImage.file, targetMaxPx = 1080)
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = contentDescription,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            HeroPlaceholder(
                                icon = Icons.Outlined.FitnessCenter,
                                subtitle = subtitle
                            )
                        }
                    }
                    is ResolvedCatalogImage.EmbeddedDrawable -> {
                        Image(
                            painter = painterResource(id = resolvedImage.resId),
                            contentDescription = contentDescription,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    is ResolvedCatalogImage.EquipmentPlaceholder -> {
                        HeroPlaceholder(
                            icon = placeholderIconForEquipment(resolvedImage.category),
                            subtitle = subtitle ?: resolvedImage.category.localizedLabel(locale)
                        )
                    }
                    is ResolvedCatalogImage.MusclePlaceholder -> {
                        HeroPlaceholder(
                            icon = placeholderIconForMuscle(resolvedImage.muscle),
                            subtitle = subtitle ?: resolvedImage.muscle.localizedLabel(locale)
                        )
                    }
                }
            }

            if (!badgeText.isNullOrBlank()) {
                GymSlutStatusBadge(
                    text = badgeText,
                    containerColor = GymSlutTheme.colors.surface.copy(alpha = 0.9f), // ds-ignore: translucent photo overlay badge
                    contentColor = GymSlutTheme.colors.onSurface,
                    borderColor = GymSlutTheme.colors.outlineVariant,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(spacing.sm)
                )
            }

            if (canExpand) {
                com.gymslut.app.core.designsystem.components.GymSlutInsetSurface(
                    containerColor = GymSlutTheme.colors.surface.copy(alpha = 0.85f), // ds-ignore: translucent photo zoom overlay
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(spacing.sm)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ZoomIn,
                        contentDescription = stringResource(R.string.catalog_media_zoom_cd),
                        tint = GymSlutTheme.colors.onSurface,
                        modifier = Modifier
                            .padding(spacing.xs)
                            .size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun FullScreenMediaDialog(
    resolvedImage: ResolvedCatalogImage,
    title: String,
    onDismiss: () -> Unit
) {
    Dialog( // ds-ignore: fullscreen media viewer
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(GymSlutTheme.colors.background)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                when (resolvedImage) {
                    is ResolvedCatalogImage.LocalFile -> {
                        val bitmap = rememberLocalFileBitmap(resolvedImage.file, targetMaxPx = 1080)
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    is ResolvedCatalogImage.EmbeddedDrawable -> {
                        Image(
                            painter = painterResource(id = resolvedImage.resId),
                            contentDescription = title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    else -> Unit
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(GymSlutTheme.spacing.lg),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = GymSlutTheme.colors.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.catalog_media_close_preview_cd),
                            tint = GymSlutTheme.colors.onBackground
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MediaFormPickerSection(
    previewResolved: ResolvedCatalogImage,
    pendingUri: Uri?,
    hasCustomPhoto: Boolean,
    onPickGallery: () -> Unit,
    onTakeCamera: () -> Unit,
    onRemovePhoto: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val pendingBitmap = rememberPreviewUriBitmap(pendingUri, targetMaxPx = 256)

    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Text(
            text = stringResource(R.string.catalog_media_photo_optional_label),
            style = MaterialTheme.typography.labelMedium,
            color = GymSlutTheme.colors.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            if (pendingBitmap != null) {
                com.gymslut.app.core.designsystem.components.GymSlutInsetSurface(
                    modifier = Modifier.size(56.dp)
                ) {
                    Image(
                        bitmap = pendingBitmap,
                        contentDescription = stringResource(R.string.catalog_media_selected_preview_cd),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                CatalogMediaThumbnail(
                    resolvedImage = previewResolved,
                    contentDescription = stringResource(R.string.catalog_media_current_preview_cd)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    GymSlutSecondaryButton(
                        onClick = onPickGallery,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(GymSlutTheme.spacing.sm)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = stringResource(R.string.catalog_media_pick_gallery_cd),
                            modifier = Modifier.size(GymSlutTheme.spacing.lg)
                        )
                    }
                    GymSlutSecondaryButton(
                        onClick = onTakeCamera,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(GymSlutTheme.spacing.sm)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoCamera,
                            contentDescription = stringResource(R.string.catalog_media_take_photo_cd),
                            modifier = Modifier.size(GymSlutTheme.spacing.lg)
                        )
                    }
                    GymSlutSecondaryButton(
                        onClick = onRemovePhoto,
                        enabled = hasCustomPhoto,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(GymSlutTheme.spacing.sm)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.catalog_media_remove_photo_cd),
                            modifier = Modifier.size(GymSlutTheme.spacing.lg)
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.catalog_media_picker_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PlaceholderIconBox(icon: ImageVector) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GymSlutTheme.colors.surfaceContainerLow),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = GymSlutTheme.colors.primary,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun HeroPlaceholder(
    icon: ImageVector,
    subtitle: String?
) {
    val spacing = GymSlutTheme.spacing
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = GymSlutTheme.colors.primary,
                modifier = Modifier.size(40.dp)
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
            }
        }
    }
}
