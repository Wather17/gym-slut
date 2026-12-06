package com.gymslut.app.feature.catalog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.media.CatalogImageResolver
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.model.ExerciseWithEquipment
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EquipmentDetailSheet(
    equipment: EquipmentEntity,
    linkedExercises: List<ExerciseWithEquipment>,
    fileResolver: (String?) -> File?,
    onDismiss: () -> Unit,
    onEditEquipment: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        EquipmentDetailSheetContent(
            equipment = equipment,
            linkedExercises = linkedExercises,
            fileResolver = fileResolver,
            onEditEquipment = onEditEquipment
        )
    }
}

@Composable
internal fun EquipmentDetailSheetContent(
    equipment: EquipmentEntity,
    linkedExercises: List<ExerciseWithEquipment>,
    fileResolver: (String?) -> File?,
    onEditEquipment: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val resolvedImage = remember(equipment, fileResolver) {
        CatalogImageResolver.resolveEquipment(equipment, fileResolver)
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
        CatalogMediaHero(
            resolvedImage = resolvedImage,
            contentDescription = equipment.name,
            subtitle = equipment.category.labelPtBr,
            onClickExpand = if (resolvedImage.isRealOrEmbedded) {
                { showFullScreen = true }
            } else {
                null
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = equipment.name,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(spacing.sm))
            GymSlutStatusBadge(text = equipment.category.labelPtBr)
        }

        if (equipment.notes.isNotBlank()) {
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
                        text = "Observações de uso",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = equipment.notes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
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
                    text = "Exercícios vinculados (${linkedExercises.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (linkedExercises.isEmpty()) {
                    Text(
                        text = "Nenhum exercício vinculado a este aparelho.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    linkedExercises.take(5).forEach { ex ->
                        Text(
                            text = "• ${ex.exercise.name}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (linkedExercises.size > 5) {
                        Text(
                            text = "+ ${linkedExercises.size - 5} outro(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        GymSlutSecondaryButton(
            onClick = onEditEquipment,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(imageVector = Icons.Outlined.Edit, contentDescription = null)
            Spacer(modifier = Modifier.width(spacing.xs))
            Text("Editar aparelho")
        }
    }

    if (showFullScreen) {
        FullScreenMediaDialog(
            resolvedImage = resolvedImage,
            title = equipment.name,
            onDismiss = { showFullScreen = false }
        )
    }
}
