package com.gymslut.app.feature.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PlayCircleOutline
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.workout.ExerciseMetricsFormatter
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutFab
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.media.YouTubeLinkHelper
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.WorkoutExerciseDetail
import com.gymslut.app.feature.catalog.ExerciseCatalogPickerDialog
import com.gymslut.app.feature.catalog.ExerciseReferenceSheet
import com.gymslut.app.feature.catalog.ExerciseReferenceUiData
import com.gymslut.app.feature.catalog.snapshotReferenceUiData
import com.gymslut.app.feature.catalog.toReferenceUiData
import kotlinx.coroutines.launch
import java.io.File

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
        onClearFeedbackMessage = viewModel::clearFeedbackMessage,
        onResolveMediaFile = viewModel::resolveMediaFile
    )
}

@Composable
internal fun WorkoutEditorScreenContent(
    state: WorkoutEditorUiState,
    onMoveExercise: (Long, Boolean) -> Unit,
    onRemoveExercise: (Long) -> Unit,
    onUpdatePickerSearch: (String) -> Unit,
    onSelectPickerMuscle: (MuscleGroup?) -> Unit,
    onAddExercise: (
        exerciseId: Long,
        sets: String,
        reps: String,
        restSeconds: String,
        repsMin: String,
        trackingType: ExerciseTrackingType,
        targetDurationRaw: String,
        targetDistanceKmRaw: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onUpdatePrescription: (
        workoutExerciseId: Long,
        sets: String,
        reps: String,
        restSeconds: String,
        repsMin: String,
        trackingType: ExerciseTrackingType,
        targetDurationRaw: String,
        targetDistanceKmRaw: String,
        onSuccess: () -> Unit
    ) -> Unit,
    onClearFormError: () -> Unit,
    onClearFeedbackMessage: () -> Unit,
    onOpenYouTubeUrl: ((String) -> Boolean)? = null,
    onResolveMediaFile: (String?) -> File? = { null }
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    var showPickerDialog by remember { mutableStateOf(false) }
    var selectedCatalogExercise by remember { mutableStateOf<ExerciseWithEquipment?>(null) }
    var editingWorkoutExercise by remember { mutableStateOf<WorkoutExerciseDetail?>(null) }
    var inspectingReference by remember { mutableStateOf<ExerciseReferenceUiData?>(null) }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onClearFeedbackMessage()
        }
    }

    Scaffold(
        containerColor = GymSlutTheme.colors.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            if (state.template != null) {
                GymSlutFab(
                    onClick = {
                        onClearFormError()
                        showPickerDialog = true
                    }
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Adicionar exercício ao treino")
                }
            }
        }
    ) { innerPadding ->
        if (state.isLoading && state.template == null) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                com.gymslut.app.core.designsystem.components.GymSlutLoadingState(
                    rows = 3,
                    contentDescription = "Carregando ficha"
                )
            }
            return@Scaffold
        }
        if (state.template == null) {
            GymSlutEmptyState(
                title = "Ficha não encontrada.",
                modifier = Modifier.padding(innerPadding)
            )
            return@Scaffold
        }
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
                    color = GymSlutTheme.colors.onBackground,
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
                                        color = GymSlutTheme.colors.onSurface
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = item.equipmentName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = GymSlutTheme.colors.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = ExerciseMetricsFormatter.formatPrescription(item, includeRest = true),
                                            style = numeric.metricSmall,
                                            color = GymSlutTheme.colors.primary
                                        )
                                    }
                                }
                                HorizontalDivider(
                                    thickness = spacing.hairline,
                                    color = GymSlutTheme.colors.outlineVariant
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = spacing.xs),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {
                                            inspectingReference = state.catalogById[item.exerciseId]
                                                ?.toReferenceUiData()
                                                ?: snapshotReferenceUiData(
                                                    exerciseName = item.exerciseName,
                                                    equipmentName = item.equipmentName
                                                )
                                        }
                                    ) {
                                        Icon(
                                            Icons.Outlined.PlayCircleOutline,
                                            contentDescription = "Ver guia de execução"
                                        )
                                    }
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
        ExerciseCatalogPickerDialog(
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
            onDismiss = { showPickerDialog = false },
            onInspectExercise = { chosen -> inspectingReference = chosen.toReferenceUiData() }
        )
    }

    inspectingReference?.let { reference ->
        var referenceError by remember(reference) { mutableStateOf<String?>(null) }
        ExerciseReferenceSheet(
            data = reference,
            fileResolver = onResolveMediaFile,
            externalErrorMessage = referenceError,
            onDismiss = {
                referenceError = null
                inspectingReference = null
            },
            onOpenYouTubeUrl = { url ->
                val opened = onOpenYouTubeUrl?.invoke(url)
                    ?: YouTubeLinkHelper.openExternalUrl(context, url)
                referenceError = if (opened) null else "Nenhum aplicativo encontrado para abrir o vídeo."
            }
        )
    }

    selectedCatalogExercise?.let { chosen ->
        val mode = chosen.exercise.trackingType
        val defaultSets = if (mode == ExerciseTrackingType.CARDIO_TIME_DISTANCE) "1" else "3"
        val defaultReps = "10"
        val defaultRest = when (mode) {
            ExerciseTrackingType.DURATION -> "45"
            ExerciseTrackingType.CARDIO_TIME_DISTANCE -> "0"
            else -> "60"
        }
        val defaultDuration = when (mode) {
            ExerciseTrackingType.DURATION -> "45"
            ExerciseTrackingType.CARDIO_TIME_DISTANCE -> "20"
            else -> ""
        }
        PrescriptionDialog(
            title = chosen.exercise.name,
            trackingType = mode,
            initialSets = defaultSets,
            initialReps = defaultReps,
            initialRepsMin = "",
            initialRest = defaultRest,
            initialDuration = defaultDuration,
            initialDistanceKm = "",
            errorText = state.formError,
            onDismiss = {
                onClearFormError()
                selectedCatalogExercise = null
            },
            onConfirm = { sets, reps, repsMin, rest, duration, distance ->
                onAddExercise(chosen.exercise.id, sets, reps, rest, repsMin, mode, duration, distance) {
                    selectedCatalogExercise = null
                }
            }
        )
    }

    editingWorkoutExercise?.let { editing ->
        val mode = editing.trackingType
        val initialDuration = when (mode) {
            ExerciseTrackingType.DURATION -> (editing.targetDurationSeconds ?: 45).toString()
            ExerciseTrackingType.CARDIO_TIME_DISTANCE ->
                ExerciseMetricsFormatter.secondsToMinutesInput(editing.targetDurationSeconds ?: 1200)
            else -> ""
        }
        PrescriptionDialog(
            title = editing.exerciseName,
            trackingType = mode,
            initialSets = editing.targetSets.toString(),
            initialReps = editing.targetReps.toString(),
            initialRepsMin = editing.targetRepsMin?.toString().orEmpty(),
            initialRest = editing.restSeconds.toString(),
            initialDuration = initialDuration,
            initialDistanceKm = ExerciseMetricsFormatter.distanceToInput(editing.targetDistanceKm),
            errorText = state.formError,
            onDismiss = {
                onClearFormError()
                editingWorkoutExercise = null
            },
            onConfirm = { sets, reps, repsMin, rest, duration, distance ->
                onUpdatePrescription(editing.id, sets, reps, rest, repsMin, mode, duration, distance) {
                    editingWorkoutExercise = null
                }
            }
        )
    }
}

@Composable
private fun PrescriptionDialog(
    title: String,
    trackingType: ExerciseTrackingType,
    initialSets: String,
    initialReps: String,
    initialRepsMin: String,
    initialRest: String,
    initialDuration: String,
    initialDistanceKm: String,
    errorText: String?,
    onDismiss: () -> Unit,
    onConfirm: (
        sets: String,
        reps: String,
        repsMin: String,
        restSeconds: String,
        duration: String,
        distanceKm: String
    ) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    var sets by remember(initialSets, trackingType) { mutableStateOf(initialSets) }
    var reps by remember(initialReps, trackingType) { mutableStateOf(initialReps) }
    var repsMin by remember(initialRepsMin, trackingType) { mutableStateOf(initialRepsMin) }
    var rest by remember(initialRest, trackingType) { mutableStateOf(initialRest) }
    var duration by remember(initialDuration, trackingType) { mutableStateOf(initialDuration) }
    var distanceKm by remember(initialDistanceKm, trackingType) { mutableStateOf(initialDistanceKm) }

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = title,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                GymSlutTextField(
                    value = sets,
                    onValueChange = { sets = it },
                    label = {
                        Text(
                            if (trackingType == ExerciseTrackingType.CARDIO_TIME_DISTANCE) {
                                "Blocos / Séries"
                            } else {
                                "Séries"
                            }
                        )
                    },
                    textStyle = numeric.metricMedium,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                when (trackingType) {
                    ExerciseTrackingType.WEIGHT_REPS,
                    ExerciseTrackingType.BODYWEIGHT_REPS -> {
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
                            value = repsMin,
                            onValueChange = { repsMin = it },
                            label = { Text("Mínimo de repetições (opcional)") },
                            textStyle = numeric.metricMedium,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ExerciseTrackingType.DURATION -> {
                        GymSlutTextField(
                            value = duration,
                            onValueChange = { duration = it },
                            label = { Text("Tempo alvo (segundos)") },
                            textStyle = numeric.metricMedium,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ExerciseTrackingType.CARDIO_TIME_DISTANCE -> {
                        GymSlutTextField(
                            value = duration,
                            onValueChange = { duration = it },
                            label = { Text("Tempo (minutos)") },
                            textStyle = numeric.metricMedium,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        GymSlutTextField(
                            value = distanceKm,
                            onValueChange = { distanceKm = it },
                            label = { Text("Distância alvo (km, opcional)") },
                            textStyle = numeric.metricMedium,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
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
            GymSlutTextButton(onClick = { onConfirm(sets, reps, repsMin, rest, duration, distanceKm) }) {
                Text("Salvar")
            }
        },
        dismissButton = {
            GymSlutTextButton(onClick = onDismiss) {
                Text("Cancelar", color = GymSlutTheme.colors.onSurfaceVariant)
            }
        }
    )
}
