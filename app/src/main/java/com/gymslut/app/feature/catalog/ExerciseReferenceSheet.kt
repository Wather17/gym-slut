package com.gymslut.app.feature.catalog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FitnessCenter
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.media.YouTubeLinkHelper
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.model.ExerciseWithEquipment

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
    val youtubeUrl: String? = null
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
    youtubeUrl = exercise.youtubeUrl
)

fun snapshotReferenceUiData(
    exerciseName: String,
    equipmentName: String
): ExerciseReferenceUiData = ExerciseReferenceUiData(
    exerciseName = exerciseName,
    equipmentName = equipmentName
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExerciseReferenceSheet(
    data: ExerciseReferenceUiData,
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
            onOpenYouTubeUrl = onOpenYouTubeUrl,
            onEditExercise = onEditExercise
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExerciseReferenceSheetContent(
    data: ExerciseReferenceUiData,
    onOpenYouTubeUrl: (String) -> Unit,
    onEditExercise: (() -> Unit)? = null
) {
    val spacing = GymSlutTheme.spacing
    val hasSavedVideo = !data.youtubeUrl.isNullOrBlank()
    val targetYouTubeUrl = data.youtubeUrl?.takeIf { it.isNotBlank() }
        ?: YouTubeLinkHelper.buildSearchUrl(data.exerciseName)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.lg)
            .padding(bottom = spacing.xl),
        verticalArrangement = Arrangement.spacedBy(spacing.md)
    ) {
            // Slot superior estruturado para mídia/cabeçalho (extensível para fotos em #71).
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(108.dp),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(spacing.hairline, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(spacing.md),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FitnessCenter,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = data.equipmentCategory?.labelPtBr ?: "Guia rápido de execução",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
}
