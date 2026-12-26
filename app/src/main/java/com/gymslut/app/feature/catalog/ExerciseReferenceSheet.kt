package com.gymslut.app.feature.catalog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.gymslut.app.core.designsystem.components.GymSlutBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.annotation.StringRes
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutDestructiveButton
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.locale.AppLocaleHelper
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.core.media.CatalogImageResolver
import com.gymslut.app.core.media.YouTubeLinkHelper
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.localization.CatalogLocalization
import com.gymslut.app.data.local.localization.localizedLabel
import com.gymslut.app.data.model.normalizePtBrSearch
import com.gymslut.app.data.model.ExerciseWithEquipment
import java.io.File

/**
 * Modelo leve exibido no sheet de referência rápida de execução.
 */
data class ExerciseReferenceUiData(
    val exerciseId: Long? = null,
    val exerciseName: String,
    val primaryMuscle: MuscleGroup? = null,
    val secondaryMuscle: MuscleGroup? = null,
    val equipmentName: String,
    val equipmentCategory: EquipmentCategory? = null,
    val exerciseNotes: String = "",
    val equipmentNotes: String = "",
    val youtubeUrl: String? = null,
    val customImagePath: String? = null,
    val defaultImageKey: String? = null,
    val equipmentCustomImagePath: String? = null,
    val equipmentDefaultImageKey: String? = null,
    val exerciseIsCustom: Boolean = false,
    val equipmentIsCustom: Boolean = false
)

fun ExerciseWithEquipment.toReferenceUiData(): ExerciseReferenceUiData = ExerciseReferenceUiData(
    exerciseId = exercise.id,
    exerciseName = exercise.name,
    primaryMuscle = exercise.primaryMuscle,
    secondaryMuscle = exercise.secondaryMuscle,
    equipmentName = equipmentName,
    equipmentCategory = equipmentCategory,
    exerciseNotes = exercise.notes,
    equipmentNotes = equipmentNotes,
    youtubeUrl = exercise.youtubeUrl,
    customImagePath = exercise.customImagePath,
    defaultImageKey = exercise.defaultImageKey,
    equipmentCustomImagePath = equipmentCustomImagePath,
    equipmentDefaultImageKey = equipmentDefaultImageKey,
    exerciseIsCustom = exercise.isCustom,
    equipmentIsCustom = equipmentIsCustom
)

fun snapshotReferenceUiData(
    exerciseName: String,
    equipmentName: String
): ExerciseReferenceUiData = ExerciseReferenceUiData(
    exerciseName = exerciseName,
    equipmentName = equipmentName
)

private enum class ReferenceMediaTarget(@StringRes val labelRes: Int) {
    EXERCISE(R.string.exercise_reference_target_exercise),
    EQUIPMENT(R.string.exercise_reference_target_equipment)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExerciseReferenceSheet(
    data: ExerciseReferenceUiData,
    fileResolver: (String?) -> File? = { null },
    externalErrorMessage: String? = null,
    onDismiss: () -> Unit,
    onOpenYouTubeUrl: (String) -> Unit,
    onEditExercise: (() -> Unit)? = null,
    onDeleteExercise: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    GymSlutBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        ExerciseReferenceSheetContent(
            data = data,
            fileResolver = fileResolver,
            externalErrorMessage = externalErrorMessage,
            onOpenYouTubeUrl = onOpenYouTubeUrl,
            onEditExercise = onEditExercise,
            onDeleteExercise = onDeleteExercise
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExerciseReferenceSheetContent(
    data: ExerciseReferenceUiData,
    fileResolver: (String?) -> File? = { null },
    externalErrorMessage: String? = null,
    onOpenYouTubeUrl: (String) -> Unit,
    onEditExercise: (() -> Unit)? = null,
    onDeleteExercise: (() -> Unit)? = null
) {
    val spacing = GymSlutTheme.spacing
    val locale = rememberAppLocale()
    val displayExerciseName = CatalogLocalization.localizeExerciseSnapshotName(
        name = data.exerciseName,
        isCustom = data.exerciseIsCustom,
        defaultImageKey = data.defaultImageKey,
        locale = locale
    )
    val displayEquipmentName = CatalogLocalization.localizeEquipmentSnapshotName(
        name = data.equipmentName,
        isCustom = data.equipmentIsCustom,
        defaultImageKey = data.equipmentDefaultImageKey,
        locale = locale
    )
    val displayExerciseNotes = if (AppLocaleHelper.isEnglish(locale)) {
        val entry = CatalogLocalization.findExerciseEntry(
            name = data.exerciseName,
            isCustom = data.exerciseIsCustom,
            defaultImageKey = data.defaultImageKey
        )
        if (entry != null && entry.ptNotes.isNotEmpty() && data.exerciseNotes.trim() == entry.ptNotes) {
            entry.enNotes
        } else {
            data.exerciseNotes
        }
    } else {
        data.exerciseNotes
    }
    val displayEquipmentNotes = if (AppLocaleHelper.isEnglish(locale)) {
        val entry = CatalogLocalization.findEquipmentEntry(
            name = data.equipmentName,
            isCustom = data.equipmentIsCustom,
            defaultImageKey = data.equipmentDefaultImageKey
        )
        if (entry != null && entry.ptNotes.isNotEmpty() && data.equipmentNotes.trim() == entry.ptNotes) {
            entry.enNotes
        } else {
            data.equipmentNotes
        }
    } else {
        data.equipmentNotes
    }
    val hasSavedVideo = !data.youtubeUrl.isNullOrBlank()
    val targetYouTubeUrl = data.youtubeUrl?.takeIf { it.isNotBlank() }
        ?: YouTubeLinkHelper.buildSearchUrl(displayExerciseName)

    val exerciseOwnImage = remember(data, fileResolver) {
        CatalogImageResolver.resolveExerciseOwnOrNull(
            exerciseCustomPath = data.customImagePath,
            exerciseDefaultKey = data.defaultImageKey,
            fileResolver = fileResolver
        )
    }
    val equipmentImage = remember(data, fileResolver) {
        CatalogImageResolver.resolveInheritedEquipmentOrNull(
            equipmentCustomPath = data.equipmentCustomImagePath,
            equipmentDefaultKey = data.equipmentDefaultImageKey,
            fileResolver = fileResolver
        )
    }
    val canToggleMedia = exerciseOwnImage != null && equipmentImage != null
    var mediaTarget by remember(data) { mutableStateOf(ReferenceMediaTarget.EXERCISE) }

    val displayedImage = when {
        canToggleMedia && mediaTarget == ReferenceMediaTarget.EQUIPMENT -> equipmentImage!!
        else -> CatalogImageResolver.resolveExercise(
            exerciseCustomPath = data.customImagePath,
            exerciseDefaultKey = data.defaultImageKey,
            equipmentCustomPath = data.equipmentCustomImagePath,
            equipmentDefaultKey = data.equipmentDefaultImageKey,
            primaryMuscle = data.primaryMuscle,
            fileResolver = fileResolver
        )
    }
    var showFullScreen by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.lg)
            .padding(bottom = spacing.xl),
        verticalArrangement = Arrangement.spacedBy(spacing.md)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            CatalogMediaHero(
                resolvedImage = displayedImage,
                contentDescription = displayExerciseName,
                subtitle = data.equipmentCategory?.localizedLabel(locale)
                    ?: stringResource(R.string.exercise_reference_quick_guide),
                badgeText = if (displayedImage.isInheritedFromEquipment) {
                    stringResource(R.string.exercise_reference_inherited_photo_badge)
                } else {
                    null
                },
                onClickExpand = if (displayedImage.isRealOrEmbedded) {
                    { showFullScreen = true }
                } else {
                    null
                }
            )
            if (canToggleMedia) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    ReferenceMediaTarget.entries.forEach { option ->
                        GymSlutFilterChip(
                            selected = mediaTarget == option,
                            onClick = { mediaTarget = option },
                            label = stringResource(option.labelRes)
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Text(
                text = displayExerciseName,
                style = MaterialTheme.typography.headlineSmall,
                color = GymSlutTheme.colors.onSurface
            )

            if (data.primaryMuscle != null || data.secondaryMuscle != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    data.primaryMuscle?.let { primary ->
                        GymSlutStatusBadge(
                            text = stringResource(
                                R.string.exercise_reference_primary_muscle,
                                primary.localizedLabel(locale)
                            )
                        )
                    }
                    data.secondaryMuscle?.let { secondary ->
                        GymSlutStatusBadge(
                            text = stringResource(
                                R.string.exercise_reference_secondary_muscle,
                                secondary.localizedLabel(locale)
                            ),
                            containerColor = GymSlutTheme.colors.surfaceContainerHigh,
                            contentColor = GymSlutTheme.colors.onSurface,
                            borderColor = GymSlutTheme.colors.outlineVariant
                        )
                    }
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            color = GymSlutTheme.colors.surfaceContainerLow,
            border = BorderStroke(spacing.hairline, GymSlutTheme.colors.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                Text(
                    text = stringResource(R.string.exercise_reference_target_equipment),
                    style = MaterialTheme.typography.labelMedium,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Text(
                        text = displayEquipmentName,
                        style = MaterialTheme.typography.titleMedium,
                        color = GymSlutTheme.colors.onSurface,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    data.equipmentCategory?.let { category ->
                        val categoryLabel = category.localizedLabel(locale)
                        if (categoryLabel.normalizePtBrSearch() != displayEquipmentName.normalizePtBrSearch()) {
                            GymSlutStatusBadge(
                                text = categoryLabel,
                                containerColor = GymSlutTheme.colors.surfaceContainerHigh,
                                contentColor = GymSlutTheme.colors.onSurfaceVariant,
                                borderColor = GymSlutTheme.colors.outlineVariant
                            )
                        }
                    }
                }
                if (displayEquipmentNotes.isNotBlank()) {
                    Text(
                        text = displayEquipmentNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                }
            }
        }

        if (displayExerciseNotes.isNotBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                color = GymSlutTheme.colors.surfaceContainerLow,
                border = BorderStroke(spacing.hairline, GymSlutTheme.colors.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Text(
                        text = stringResource(R.string.exercise_reference_technical_notes_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                    Text(
                        text = displayExerciseNotes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = GymSlutTheme.colors.onSurface
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            if (!externalErrorMessage.isNullOrBlank()) {
                Text(
                    text = externalErrorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.error
                )
            }
            if (hasSavedVideo) {
                Text(
                    text = stringResource(R.string.exercise_reference_saved_video_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = GymSlutTheme.colors.primary
                )
            }
            GymSlutPrimaryButton(
                onClick = { onOpenYouTubeUrl(targetYouTubeUrl) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = if (hasSavedVideo) {
                        Icons.Outlined.PlayCircleOutline
                    } else {
                        Icons.Outlined.Search
                    },
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(spacing.xs))
                Text(
                    text = stringResource(
                        if (hasSavedVideo) {
                            R.string.exercise_reference_watch_youtube
                        } else {
                            R.string.exercise_reference_search_youtube
                        }
                    ),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }

            if (onEditExercise != null) {
                GymSlutSecondaryButton(
                    onClick = onEditExercise,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Text(stringResource(R.string.catalog_edit_exercise_cd))
                }
            }

            if (onDeleteExercise != null) {
                GymSlutDestructiveButton(
                    onClick = onDeleteExercise,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Text(stringResource(R.string.catalog_delete_exercise_cd))
                }
            }
        }
    }

    if (showFullScreen) {
        FullScreenMediaDialog(
            resolvedImage = displayedImage,
            title = displayExerciseName,
            onDismiss = { showFullScreen = false }
        )
    }
}
