package com.gymslut.app.feature.catalog

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.localization.CatalogLocalization
import com.gymslut.app.data.local.localization.localizedLabel
import com.gymslut.app.data.model.ExerciseWithEquipment

@Composable
internal fun ExerciseCatalogPickerDialog(
    title: String? = null,
    exercises: List<ExerciseWithEquipment>,
    searchQuery: String,
    selectedMuscle: MuscleGroup?,
    onSearchChange: (String) -> Unit,
    onSelectMuscle: (MuscleGroup?) -> Unit,
    onPickExercise: (ExerciseWithEquipment) -> Unit,
    onDismiss: () -> Unit,
    onInspectExercise: ((ExerciseWithEquipment) -> Unit)? = null
) {
    val spacing = GymSlutTheme.spacing
    val locale = rememberAppLocale()
    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = title ?: stringResource(R.string.exercise_picker_default_title),
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                GymSlutTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text(stringResource(R.string.exercise_picker_search_placeholder)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    GymSlutFilterChip(
                        selected = selectedMuscle == null,
                        onClick = { onSelectMuscle(null) },
                        label = stringResource(R.string.label_all)
                    )
                    MuscleGroup.entries.forEach { muscle ->
                        GymSlutFilterChip(
                            selected = selectedMuscle == muscle,
                            onClick = { onSelectMuscle(if (selectedMuscle == muscle) null else muscle) },
                            label = muscle.localizedLabel(locale)
                        )
                    }
                }
                if (exercises.isEmpty()) {
                    Text(
                        text = stringResource(R.string.exercise_picker_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = spacing.md)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        items(exercises, key = { it.exercise.id }) { item ->
                            val displayName = CatalogLocalization.localizeExerciseName(item.exercise, locale)
                            val displayEqName = CatalogLocalization.localizeEquipmentSnapshotName(
                                name = item.equipmentName,
                                isCustom = item.equipmentIsCustom,
                                defaultImageKey = item.equipmentDefaultImageKey,
                                locale = locale
                            )
                            GymSlutCard(
                                onClick = { onPickExercise(item) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            start = spacing.md,
                                            end = if (onInspectExercise != null) spacing.xs else spacing.md,
                                            top = spacing.sm,
                                            bottom = spacing.sm
                                        ),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = GymSlutTheme.colors.onSurface
                                        )
                                        Text(
                                            text = "${item.exercise.primaryMuscle.localizedLabel(locale)} • $displayEqName",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = GymSlutTheme.colors.onSurfaceVariant
                                        )
                                    }
                                    if (onInspectExercise != null) {
                                        IconButton(onClick = { onInspectExercise(item) }) {
                                            Icon(
                                                imageVector = Icons.Outlined.PlayCircleOutline,
                                                contentDescription = stringResource(R.string.exercise_picker_view_guide_cd),
                                                tint = GymSlutTheme.colors.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            GymSlutTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close), color = GymSlutTheme.colors.onSurfaceVariant)
            }
        }
    )
}
