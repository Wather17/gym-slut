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
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutBottomSheet
import com.gymslut.app.core.designsystem.components.GymSlutDestructiveButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.core.media.CatalogImageResolver
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.localization.CatalogLocalization
import com.gymslut.app.data.local.localization.localizedLabel
import com.gymslut.app.data.model.ExerciseWithEquipment
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EquipmentDetailSheet(
    equipment: EquipmentEntity,
    linkedExercises: List<ExerciseWithEquipment>,
    fileResolver: (String?) -> File?,
    onDismiss: () -> Unit,
    onEditEquipment: () -> Unit,
    onDeleteEquipment: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    GymSlutBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        EquipmentDetailSheetContent(
            equipment = equipment,
            linkedExercises = linkedExercises,
            fileResolver = fileResolver,
            onEditEquipment = onEditEquipment,
            onDeleteEquipment = onDeleteEquipment
        )
    }
}

@Composable
internal fun EquipmentDetailSheetContent(
    equipment: EquipmentEntity,
    linkedExercises: List<ExerciseWithEquipment>,
    fileResolver: (String?) -> File?,
    onEditEquipment: () -> Unit,
    onDeleteEquipment: (() -> Unit)? = null
) {
    val spacing = GymSlutTheme.spacing
    val locale = rememberAppLocale()
    val displayName = CatalogLocalization.localizeEquipmentName(equipment, locale)
    val displayNotes = CatalogLocalization.localizeEquipmentNotes(equipment, locale)
    val categoryLabel = equipment.category.localizedLabel(locale)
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
            contentDescription = displayName,
            subtitle = categoryLabel,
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
                text = displayName,
                style = MaterialTheme.typography.headlineSmall,
                color = GymSlutTheme.colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(spacing.sm))
            GymSlutStatusBadge(text = categoryLabel)
        }

        equipment.loadIncrementKg?.takeIf { it.isFinite() && it > 0.0 }?.let { increment ->
            GymSlutStatusBadge(
                text = stringResource(
                    R.string.equipment_detail_load_increment_badge,
                    com.gymslut.app.core.workout.ExerciseMetricsFormatter.formatWeightKg(increment)
                )
            )
        }

        if (displayNotes.isNotBlank()) {
            com.gymslut.app.core.designsystem.components.GymSlutInsetSurface(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Text(
                        text = stringResource(R.string.equipment_detail_notes_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                    Text(
                        text = displayNotes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = GymSlutTheme.colors.onSurface
                    )
                }
            }
        }

        com.gymslut.app.core.designsystem.components.GymSlutInsetSurface(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                Text(
                    text = stringResource(R.string.equipment_detail_linked_exercises_title, linkedExercises.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
                if (linkedExercises.isEmpty()) {
                    Text(
                        text = stringResource(R.string.equipment_detail_linked_exercises_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                } else {
                    linkedExercises.take(5).forEach { ex ->
                        Text(
                            text = "• ${CatalogLocalization.localizeExerciseName(ex.exercise, locale)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = GymSlutTheme.colors.onSurface
                        )
                    }
                    if (linkedExercises.size > 5) {
                        val remaining = linkedExercises.size - 5
                        Text(
                            text = pluralStringResource(R.plurals.equipment_detail_more_exercises, remaining, remaining),
                            style = MaterialTheme.typography.labelSmall,
                            color = GymSlutTheme.colors.onSurfaceVariant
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
            Text(stringResource(R.string.equipment_detail_edit_action))
        }

        if (onDeleteEquipment != null) {
            GymSlutDestructiveButton(
                onClick = onDeleteEquipment,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(imageVector = Icons.Outlined.Delete, contentDescription = null)
                Spacer(modifier = Modifier.width(spacing.xs))
                Text(stringResource(R.string.catalog_delete_equipment_cd))
            }
        }
    }

    if (showFullScreen) {
        FullScreenMediaDialog(
            resolvedImage = resolvedImage,
            title = displayName,
            onDismiss = { showFullScreen = false }
        )
    }
}
