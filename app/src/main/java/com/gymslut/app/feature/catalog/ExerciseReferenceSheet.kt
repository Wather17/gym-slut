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
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.media.CatalogImageResolver
import com.gymslut.app.core.media.YouTubeLinkHelper
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.MuscleGroup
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
    val equipmentDefaultImageKey: String? = null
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
    equipmentDefaultImageKey = equipmentDefaultImageKey
)

fun snapshotReferenceUiData(
    exerciseName: String,
    equipmentName: String
): ExerciseReferenceUiData = ExerciseReferenceUiData(
    exerciseName = exerciseName,
    equipmentName = equipmentName
)

private enum class ReferenceMediaTarget(val label: String) {
    EXERCISE("Exercício"),
    EQUIPMENT("Aparelho")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExerciseReferenceSheet(
    data: ExerciseReferenceUiData,
    fileResolver: (String?) -> File? = { null },
    externalErrorMessage: String? = null,
    onDismiss: () -> Unit,
    onOpenYouTubeUrl: (String) -> Unit,
    onEditExercise: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        ExerciseReferenceSheetContent(
            data = data,
            fileResolver = fileResolver,
            externalErrorMessage = externalErrorMessage,
            onOpenYouTubeUrl = onOpenYouTubeUrl,
            onEditExercise = onEditExercise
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
    onEditExercise: (() -> Unit)? = null
) {
    val spacing = GymSlutTheme.spacing
    val hasSavedVideo = !data.youtubeUrl.isNullOrBlank()
    val targetYouTubeUrl = data.youtubeUrl?.takeIf { it.isNotBlank() }
        ?: YouTubeLinkHelper.buildSearchUrl(data.exerciseName)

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
                contentDescription = data.exerciseName,
                subtitle = data.equipmentCategory?.labelPtBr ?: "Guia rápido de execução",
                badgeText = if (displayedImage.isInheritedFromEquipment) "Foto do aparelho" else null,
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
                            label = option.label
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Text(
                text = data.exerciseName,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (data.primaryMuscle != null || data.secondaryMuscle != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    data.primaryMuscle?.let { primary ->
                        GymSlutStatusBadge(text = "Principal: ${primary.labelPtBr}")
                    }
                    data.secondaryMuscle?.let { secondary ->
                        GymSlutStatusBadge(
                            text = "Secundário: ${secondary.labelPtBr}",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            borderColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(spacing.hairline, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                Text(
                    text = "Aparelho",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Text(
                        text = data.equipmentName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    data.equipmentCategory?.let { category ->
                        GymSlutStatusBadge(
                            text = category.labelPtBr,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            borderColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }
                if (data.equipmentNotes.isNotBlank()) {
                    Text(
                        text = data.equipmentNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (data.exerciseNotes.isNotBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(spacing.hairline, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Text(
                        text = "Observações técnicas",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = data.exerciseNotes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            if (!externalErrorMessage.isNullOrBlank()) {
                Text(
                    text = externalErrorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            if (hasSavedVideo) {
                Text(
                    text = "Vídeo salvo",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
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
                    text = if (hasSavedVideo) {
                        "Assistir execução no YouTube"
                    } else {
                        "Buscar execução no YouTube"
                    }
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
                    Text("Editar exercício")
                }
            }
        }
    }

    if (showFullScreen) {
        FullScreenMediaDialog(
            resolvedImage = displayedImage,
            title = data.exerciseName,
            onDismiss = { showFullScreen = false }
        )
    }
}
