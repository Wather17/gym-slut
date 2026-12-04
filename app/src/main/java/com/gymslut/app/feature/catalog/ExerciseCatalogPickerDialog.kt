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
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.model.ExerciseWithEquipment

@Composable
internal fun ExerciseCatalogPickerDialog(
    title: String = "Escolher exercício",
    exercises: List<ExerciseWithEquipment>,
    searchQuery: String,
    selectedMuscle: MuscleGroup?,
    onSearchChange: (String) -> Unit,
    onSelectMuscle: (MuscleGroup?) -> Unit,
    onPickExercise: (ExerciseWithEquipment) -> Unit,
    onDismiss: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = title,
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                GymSlutTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Buscar exercício...") },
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
                        label = "Todos"
                    )
                    MuscleGroup.entries.forEach { muscle ->
                        GymSlutFilterChip(
                            selected = selectedMuscle == muscle,
                            onClick = { onSelectMuscle(if (selectedMuscle == muscle) null else muscle) },
                            label = muscle.labelPtBr
                        )
                    }
                }
                if (exercises.isEmpty()) {
                    Text(
                        text = "Nenhum exercício encontrado para os filtros atuais.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            GymSlutCard(
                                onClick = { onPickExercise(item) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(spacing.md)) {
                                    Text(
                                        text = item.exercise.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${item.exercise.primaryMuscle.labelPtBr} • ${item.equipmentName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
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
                Text("Fechar", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
