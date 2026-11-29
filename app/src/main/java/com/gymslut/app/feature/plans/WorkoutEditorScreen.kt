package com.gymslut.app.feature.plans

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutFab
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.WorkoutExerciseDetail

@Composable
fun WorkoutEditorScreen(
    viewModel: WorkoutEditorViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    WorkoutEditorScreenContent(
        state = state,
        onMoveExercise = viewModel::moveExercise,
        onRemoveExercise = viewModel::removeExercise,
        onUpdatePickerSearch = viewModel::updatePickerSearch,
        onSelectPickerMuscle = viewModel::selectPickerMuscle,
        onAddExercise = viewModel::addExercise,
        onUpdatePrescription = viewModel::updatePrescription,
        onClearFormError = viewModel::clearFormError,
        onClearFeedbackMessage = viewModel::clearFeedbackMessage
    )
}

@Composable
internal fun WorkoutEditorScreenContent(
    state: WorkoutEditorUiState,
    onMoveExercise: (Long, Boolean) -> Unit,
    onRemoveExercise: (Long) -> Unit,
    onUpdatePickerSearch: (String) -> Unit,
    onSelectPickerMuscle: (MuscleGroup?) -> Unit,
    onAddExercise: (exerciseId: Long, sets: String, reps: String, restSeconds: String, onSuccess: () -> Unit) -> Unit,
    onUpdatePrescription: (workoutExerciseId: Long, sets: String, reps: String, restSeconds: String, onSuccess: () -> Unit) -> Unit,
    onClearFormError: () -> Unit,
    onClearFeedbackMessage: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val snackbarHostState = remember { SnackbarHostState() }

    var showPickerDialog by remember { mutableStateOf(false) }
    var selectedCatalogExercise by remember { mutableStateOf<ExerciseWithEquipment?>(null) }
    var editingWorkoutExercise by remember { mutableStateOf<WorkoutExerciseDetail?>(null) }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onClearFeedbackMessage()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            GymSlutFab(
                onClick = {
                    onClearFormError()
                    showPickerDialog = true
                }
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Adicionar exercício ao treino")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = spacing.lg)
        ) {
            state.template?.let { template ->
                Text(
                    text = template.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = spacing.md)
                )
            }
            Spacer(modifier = Modifier.height(spacing.md))

            if (state.workoutExercises.isEmpty()) {
                GymSlutEmptyState(
                    title = "Ficha vazia",
                    description = "Nenhum exercício nesta ficha. Toque em + para adicionar do catálogo."
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    itemsIndexed(state.workoutExercises, key = { _, item -> item.id }) { index, item ->
                        GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            start = spacing.lg,
                                            end = spacing.lg,
                                            top = spacing.md,
                                            bottom = spacing.sm
                                        ),
                                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                                ) {
                                    Text(
                                        text = item.exerciseName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = item.equipmentName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "${item.targetSets}×${item.targetReps} • ${item.restSeconds}s",
                                            style = numeric.metricSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                HorizontalDivider(
                                    thickness = spacing.hairline,
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = spacing.xs),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        enabled = index > 0,
                                        onClick = { onMoveExercise(item.id, true) }
                                    ) {
                                        Icon(Icons.Outlined.ArrowUpward, contentDescription = "Subir exercício")
                                    }
                                    IconButton(
                                        enabled = index < state.workoutExercises.lastIndex,
                                        onClick = { onMoveExercise(item.id, false) }
                                    ) {
                                        Icon(Icons.Outlined.ArrowDownward, contentDescription = "Descer exercício")
                                    }
                                    IconButton(
                                        onClick = {
                                            onClearFormError()
                                            editingWorkoutExercise = item
                                        }
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Editar prescrição")
                                    }
                                    IconButton(onClick = { onRemoveExercise(item.id) }) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "Remover exercício")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPickerDialog) {
        ExercisePickerDialog(
            exercises = state.catalogExercises,
            searchQuery = state.pickerSearchQuery,
            selectedMuscle = state.pickerMuscleFilter,
            onSearchChange = onUpdatePickerSearch,
            onSelectMuscle = onSelectPickerMuscle,
            onPickExercise = { chosen ->
                onClearFormError()
                selectedCatalogExercise = chosen
                showPickerDialog = false
            },
            onDismiss = { showPickerDialog = false }
        )
    }

    selectedCatalogExercise?.let { chosen ->
        PrescriptionDialog(
            title = chosen.exercise.name,
            initialSets = "3",
            initialReps = "10",
            initialRest = "60",
            errorText = state.formError,
            onDismiss = {
                onClearFormError()
                selectedCatalogExercise = null
            },
            onConfirm = { sets, reps, rest ->
                onAddExercise(chosen.exercise.id, sets, reps, rest) {
                    selectedCatalogExercise = null
                }
            }
        )
    }

    editingWorkoutExercise?.let { editing ->
        PrescriptionDialog(
            title = editing.exerciseName,
            initialSets = editing.targetSets.toString(),
            initialReps = editing.targetReps.toString(),
            initialRest = editing.restSeconds.toString(),
            errorText = state.formError,
            onDismiss = {
                onClearFormError()
                editingWorkoutExercise = null
            },
            onConfirm = { sets, reps, rest ->
                onUpdatePrescription(editing.id, sets, reps, rest) {
                    editingWorkoutExercise = null
                }
            }
        )
    }
}

@Composable
private fun ExercisePickerDialog(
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
        title = "Escolher exercício",
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                GymSlutTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Buscar exercício...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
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
                                Text(item.exercise.name, style = MaterialTheme.typography.titleSmall)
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
        },
        confirmButton = {},
        dismissButton = {
            GymSlutTextButton(onClick = onDismiss) {
                Text("Fechar", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@Composable
private fun PrescriptionDialog(
    title: String,
    initialSets: String,
    initialReps: String,
    initialRest: String,
    errorText: String?,
    onDismiss: () -> Unit,
    onConfirm: (sets: String, reps: String, restSeconds: String) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    var sets by remember(initialSets) { mutableStateOf(initialSets) }
    var reps by remember(initialReps) { mutableStateOf(initialReps) }
    var rest by remember(initialRest) { mutableStateOf(initialRest) }

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = title,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                GymSlutTextField(
                    value = sets,
                    onValueChange = { sets = it },
                    label = { Text("Séries") },
                    textStyle = numeric.metricMedium,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = reps,
                    onValueChange = { reps = it },
                    label = { Text("Repetições") },
                    textStyle = numeric.metricMedium,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = rest,
                    onValueChange = { rest = it },
                    label = { Text("Descanso (segundos)") },
                    textStyle = numeric.metricMedium,
                    errorText = errorText,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            GymSlutTextButton(onClick = { onConfirm(sets, reps, rest) }) {
                Text("Salvar")
            }
        },
        dismissButton = {
            GymSlutTextButton(onClick = onDismiss) {
                Text("Cancelar", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
