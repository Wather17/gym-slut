package com.gymslut.app.feature.workout

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutDestructiveButton
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.media.YouTubeLinkHelper
import com.gymslut.app.core.workout.ExerciseMetricsFormatter
import com.gymslut.app.core.workout.ProgressionSuggestionEngine
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.repository.WorkoutPrescriptionSanitizer
import com.gymslut.app.feature.catalog.ExerciseCatalogPickerDialog
import com.gymslut.app.feature.catalog.ExerciseReferenceSheet
import com.gymslut.app.feature.catalog.ExerciseReferenceUiData
import com.gymslut.app.feature.catalog.toReferenceUiData
import kotlinx.coroutines.launch
import java.io.File
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

@Composable
fun ActiveWorkoutScreen(
    onFinished: () -> Unit,
    onDiscarded: () -> Unit,
    onNavigateBack: () -> Unit = {},
    onOpenExerciseHistory: (Long) -> Unit = {},
    viewModel: ActiveWorkoutViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    var showLeaveDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = state.session != null) {
        showLeaveDialog = true
    }

    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    var askedNotificationPermission by remember { mutableStateOf(false) }

    DisposableEffect(view, state.workoutPreferences.keepScreenOn) {
        view.keepScreenOn = state.workoutPreferences.keepScreenOn
        onDispose {
            view.keepScreenOn = false
        }
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.ensureActiveWorkoutNotification()
    }

    LaunchedEffect(state.workoutPreferences.workoutNotificationControlEnabled) {
        if (state.workoutPreferences.workoutNotificationControlEnabled && !askedNotificationPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            askedNotificationPermission = true
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    ActiveWorkoutScreenContent(
        state = state,
        timerState = timerState,
        onOpenExerciseHistory = onOpenExerciseHistory,
        onWeightChange = viewModel::updateSetWeight,
        onRepsChange = viewModel::updateSetReps,
        onDurationSecondsChange = viewModel::updateSetDurationSeconds,
        onCardioMinutesChange = viewModel::updateSetCardioMinutes,
        onDistanceKmChange = viewModel::updateSetDistanceKm,
        onToggleCompleted = { set, restSeconds ->
            if (!set.completed && state.workoutPreferences.hapticFeedbackEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            viewModel.toggleSetCompleted(set, restSeconds)
        },
        onAddExtraSet = viewModel::addExtraSet,
        onRemoveSet = viewModel::removeSet,
        onKeepPreviousProgression = viewModel::keepPreviousProgression,
        onUpdatePickerSearch = viewModel::updatePickerSearch,
        onSelectPickerMuscle = viewModel::selectPickerMuscle,
        onResetPickerFilters = viewModel::resetPickerFilters,
        onReplaceExercise = viewModel::replaceExercise,
        onRemoveExercise = viewModel::removeExercise,
        onAddExercise = viewModel::addExercise,
        onSubtractTimer15s = { viewModel.addTimerSeconds(-15) },
        onAddTimer15s = { viewModel.addTimerSeconds(15) },
        onToggleTimerPause = viewModel::toggleTimerPause,
        onSkipTimer = viewModel::skipTimer,
        onConfirmFinish = { viewModel.finishWorkout(onFinished) },
        onConfirmDiscard = { viewModel.discardWorkout(onDiscarded) },
        onResolveMediaFile = viewModel::resolveMediaFile
    )

    if (showLeaveDialog) {
        GymSlutConfirmDialog(
            onDismissRequest = { showLeaveDialog = false },
            title = "Sair da tela de treino?",
            message = "Sua sessão continua salva em andamento na aba Hoje para retomar quando quiser.",
            confirmLabel = "Sair por agora",
            dismissLabel = "Continuar treino",
            onConfirm = {
                showLeaveDialog = false
                onNavigateBack()
            }
        )
    }
}

@Composable
internal fun ActiveWorkoutScreenContent(
    state: ActiveWorkoutUiState,
    timerState: RestTimerState,
    onOpenExerciseHistory: (Long) -> Unit = {},
    onWeightChange: (SessionSetEntity, String) -> Unit,
    onRepsChange: (SessionSetEntity, String) -> Unit,
    onDurationSecondsChange: (SessionSetEntity, String) -> Unit = { _, _ -> },
    onCardioMinutesChange: (SessionSetEntity, String) -> Unit = { _, _ -> },
    onDistanceKmChange: (SessionSetEntity, String) -> Unit = { _, _ -> },
    onToggleCompleted: (SessionSetEntity, Int) -> Unit,
    onAddExtraSet: (Int) -> Unit,
    onRemoveSet: (Long) -> Unit,
    onKeepPreviousProgression: (Int) -> Unit = {},
    onUpdatePickerSearch: (String) -> Unit = {},
    onSelectPickerMuscle: (MuscleGroup?) -> Unit = {},
    onResetPickerFilters: () -> Unit = {},
    onReplaceExercise: (ActiveExerciseGroup, Long, Boolean) -> Unit = { _, _, _ -> },
    onRemoveExercise: (ActiveExerciseGroup, Boolean) -> Unit = { _, _ -> },
    onAddExercise: (Long, Int, Int, Boolean) -> Unit = { _, _, _, _ -> },
    onSubtractTimer15s: () -> Unit,
    onAddTimer15s: () -> Unit,
    onToggleTimerPause: () -> Unit,
    onSkipTimer: () -> Unit,
    onConfirmFinish: () -> Unit,
    onConfirmDiscard: () -> Unit,
    onOpenYouTubeUrl: ((String) -> Boolean)? = null,
    onResolveMediaFile: (String?) -> File? = { null }
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    var showFinishDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var replacingGroup by remember { mutableStateOf<ActiveExerciseGroup?>(null) }
    var pendingReplace by remember { mutableStateOf<Pair<ActiveExerciseGroup, ExerciseWithEquipment>?>(null) }
    var pendingDeleteGroup by remember { mutableStateOf<ActiveExerciseGroup?>(null) }
    var showAddExercisePicker by remember { mutableStateOf(false) }
    var pendingAddExercise by remember { mutableStateOf<ExerciseWithEquipment?>(null) }
    var inspectingReference by remember { mutableStateOf<ExerciseReferenceUiData?>(null) }

    val session = state.session
    if (session == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Carregando treino...",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val progress = if (state.totalSetsCount > 0) {
        state.completedSetsCount.toFloat() / state.totalSetsCount.toFloat()
    } else {
        0f
    }

    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            RestTimerBar(
                state = timerState,
                onSubtract15s = onSubtractTimer15s,
                onAdd15s = onAddTimer15s,
                onTogglePause = onToggleTimerPause,
                onSkip = onSkipTimer
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = session.workoutNameSnapshot,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = spacing.sm)
                        )
                        Text(
                            text = "${state.completedSetsCount}/${state.totalSetsCount} séries",
                            style = numeric.metricSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(MaterialTheme.shapes.extraSmall),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        drawStopIndicator = {}
                    )
                }
            }

            items(state.exerciseGroups, key = { it.exerciseOrderIndex }) { group ->
                ActiveExerciseCard(
                    group = group,
                    canDeleteExercise = state.canDeleteExercise,
                    onOpenExerciseHistory = { exerciseId -> onOpenExerciseHistory(exerciseId) },
                    onWeightChange = onWeightChange,
                    onRepsChange = onRepsChange,
                    onDurationSecondsChange = onDurationSecondsChange,
                    onCardioMinutesChange = onCardioMinutesChange,
                    onDistanceKmChange = onDistanceKmChange,
                    onToggleCompleted = { set -> onToggleCompleted(set, group.restSeconds) },
                    onAddExtraSet = { onAddExtraSet(group.exerciseOrderIndex) },
                    onRemoveSet = onRemoveSet,
                    onKeepPreviousProgression = { onKeepPreviousProgression(group.exerciseOrderIndex) },
                    onOpenReplacePicker = {
                        onResetPickerFilters()
                        replacingGroup = group
                    },
                    onRequestDelete = { pendingDeleteGroup = group },
                    onInspectReference = { inspectingReference = group.referenceData }
                )
            }

            item {
                GymSlutSecondaryButton(
                    onClick = {
                        onResetPickerFilters()
                        showAddExercisePicker = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("+ Adicionar exercício")
                }
            }

            item {
                Spacer(modifier = Modifier.height(spacing.xs))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    GymSlutDestructiveButton(
                        onClick = { showDiscardDialog = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Descartar")
                    }
                    GymSlutPrimaryButton(
                        onClick = { showFinishDialog = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Finalizar treino")
                    }
                }
            }
        }
    }

    if (showFinishDialog) {
        val pendingCount = state.totalSetsCount - state.completedSetsCount
        val message = if (pendingCount > 0) {
            "Ainda há $pendingCount série(s) não marcada(s) como concluída(s). Deseja finalizar o treino mesmo assim?"
        } else {
            "Concluir e salvar este treino no histórico?"
        }
        GymSlutConfirmDialog(
            onDismissRequest = { showFinishDialog = false },
            title = "Finalizar treino",
            message = message,
            confirmLabel = "Finalizar",
            dismissLabel = "Continuar treino",
            onConfirm = {
                showFinishDialog = false
                onConfirmFinish()
            }
        )
    }

    if (showDiscardDialog) {
        GymSlutConfirmDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = "Descartar treino",
            message = "Tem certeza que deseja descartar esta sessão? Os dados registrados nela serão perdidos.",
            confirmLabel = "Descartar",
            isDestructive = true,
            onConfirm = {
                showDiscardDialog = false
                onConfirmDiscard()
            }
        )
    }

    if (showAddExercisePicker) {
        ExerciseCatalogPickerDialog(
            title = "Adicionar exercício",
            exercises = state.catalogExercises,
            searchQuery = state.pickerSearchQuery,
            selectedMuscle = state.pickerMuscleFilter,
            onSearchChange = onUpdatePickerSearch,
            onSelectMuscle = onSelectPickerMuscle,
            onPickExercise = { chosen ->
                showAddExercisePicker = false
                pendingAddExercise = chosen
            },
            onDismiss = { showAddExercisePicker = false },
            onInspectExercise = { chosen -> inspectingReference = chosen.toReferenceUiData() }
        )
    }

    pendingAddExercise?.let { chosen ->
        AddSessionExerciseConfirmDialog(
            exerciseWithEquipment = chosen,
            showUpdateTemplateOption = session.workoutTemplateId != null,
            onDismiss = { pendingAddExercise = null },
            onConfirm = { targetSets, restSeconds, alsoUpdateTemplate ->
                pendingAddExercise = null
                onAddExercise(chosen.exercise.id, targetSets, restSeconds, alsoUpdateTemplate)
            }
        )
    }

    replacingGroup?.let { group ->
        ExerciseCatalogPickerDialog(
            title = "Substituir ${group.exerciseName}",
            exercises = state.catalogExercises,
            searchQuery = state.pickerSearchQuery,
            selectedMuscle = state.pickerMuscleFilter,
            onSearchChange = onUpdatePickerSearch,
            onSelectMuscle = onSelectPickerMuscle,
            onPickExercise = { chosen ->
                replacingGroup = null
                pendingReplace = group to chosen
            },
            onDismiss = { replacingGroup = null },
            onInspectExercise = { chosen -> inspectingReference = chosen.toReferenceUiData() }
        )
    }

    inspectingReference?.let { reference ->
        ExerciseReferenceSheet(
            data = reference,
            fileResolver = onResolveMediaFile,
            onDismiss = { inspectingReference = null },
            onOpenYouTubeUrl = { url ->
                val opened = onOpenYouTubeUrl?.invoke(url)
                    ?: YouTubeLinkHelper.openExternalUrl(context, url)
                if (!opened) {
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Nenhum aplicativo encontrado para abrir o vídeo.")
                    }
                }
            }
        )
    }

    pendingReplace?.let { (group, newExercise) ->
        ExerciseActionConfirmDialog(
            title = "Substituir exercício",
            message = "Substituir \"${group.exerciseName}\" por \"${newExercise.exercise.name}\"?",
            completedSetsCount = group.completedSetsCount,
            showUpdateTemplateOption = group.existsInTemplate,
            confirmLabel = "Substituir",
            isDestructive = group.hasCompletedSets,
            onDismiss = { pendingReplace = null },
            onConfirm = { alsoUpdateTemplate ->
                pendingReplace = null
                onReplaceExercise(group, newExercise.exercise.id, alsoUpdateTemplate)
            }
        )
    }

    pendingDeleteGroup?.let { group ->
        ExerciseActionConfirmDialog(
            title = "Excluir exercício",
            message = "Remover \"${group.exerciseName}\" deste treino?",
            completedSetsCount = group.completedSetsCount,
            showUpdateTemplateOption = group.existsInTemplate,
            confirmLabel = "Excluir",
            isDestructive = true,
            onDismiss = { pendingDeleteGroup = null },
            onConfirm = { alsoUpdateTemplate ->
                pendingDeleteGroup = null
                onRemoveExercise(group, alsoUpdateTemplate)
            }
        )
    }
}

@Composable
private fun ExerciseActionConfirmDialog(
    title: String,
    message: String,
    completedSetsCount: Int,
    showUpdateTemplateOption: Boolean,
    confirmLabel: String,
    isDestructive: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (alsoUpdateTemplate: Boolean) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    var alsoUpdateTemplate by remember(title, message) { mutableStateOf(false) }

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = title,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (completedSetsCount > 0) {
                    Text(
                        text = "$completedSetsCount série(s) já concluída(s) deste exercício nesta sessão serão descartadas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (showUpdateTemplateOption) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = spacing.minTouchTarget)
                            .clickable { alsoUpdateTemplate = !alsoUpdateTemplate },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        Checkbox(
                            checked = alsoUpdateTemplate,
                            onCheckedChange = { alsoUpdateTemplate = it }
                        )
                        Text(
                            text = "Também atualizar a ficha original",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {
            GymSlutTextButton(
                onClick = { onConfirm(alsoUpdateTemplate) },
                destructive = isDestructive
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            GymSlutTextButton(onClick = onDismiss) {
                Text("Cancelar", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@Composable
private fun AddSessionExerciseConfirmDialog(
    exerciseWithEquipment: ExerciseWithEquipment,
    showUpdateTemplateOption: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (targetSets: Int, restSeconds: Int, alsoUpdateTemplate: Boolean) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val exercise = exerciseWithEquipment.exercise
    val defaultSets = when (exercise.trackingType) {
        ExerciseTrackingType.CARDIO_TIME_DISTANCE -> 1
        ExerciseTrackingType.WEIGHT_REPS,
        ExerciseTrackingType.BODYWEIGHT_REPS,
        ExerciseTrackingType.DURATION -> 3
    }
    val defaultRestSeconds = when (exercise.trackingType) {
        ExerciseTrackingType.WEIGHT_REPS,
        ExerciseTrackingType.BODYWEIGHT_REPS -> WorkoutPrescriptionSanitizer.DEFAULT_WEIGHT_REST_SECONDS
        ExerciseTrackingType.DURATION -> WorkoutPrescriptionSanitizer.DEFAULT_DURATION_SECONDS
        ExerciseTrackingType.CARDIO_TIME_DISTANCE -> 0
    }

    var setsText by remember(exercise.id) { mutableStateOf(defaultSets.toString()) }
    var restSecondsText by remember(exercise.id) { mutableStateOf(defaultRestSeconds.toString()) }
    var alsoUpdateTemplate by remember(exercise.id) { mutableStateOf(false) }

    val parsedSets = setsText.trim().toIntOrNull()?.takeIf { it in 1..20 }
    val parsedRestSeconds = restSecondsText.trim().toIntOrNull()?.takeIf { it in 0..600 }
    val setsError = if (parsedSets == null) "Informe de 1 a 20 séries." else null
    val restError = if (parsedRestSeconds == null) "Informe de 0 a 600 segundos." else null
    val isValid = parsedSets != null && parsedRestSeconds != null

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = "Adicionar exercício",
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(
                    text = exercise.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${exerciseWithEquipment.equipmentName} • ${exercise.trackingType.labelPtBr}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                GymSlutTextField(
                    value = setsText,
                    onValueChange = { setsText = it },
                    label = { Text("Séries") },
                    errorText = setsError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = restSecondsText,
                    onValueChange = { restSecondsText = it },
                    label = { Text("Descanso (s)") },
                    errorText = restError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                if (showUpdateTemplateOption) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = spacing.minTouchTarget)
                            .clickable { alsoUpdateTemplate = !alsoUpdateTemplate },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        Checkbox(
                            checked = alsoUpdateTemplate,
                            onCheckedChange = { alsoUpdateTemplate = it }
                        )
                        Text(
                            text = "Também atualizar a ficha original",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {
            GymSlutTextButton(
                onClick = {
                    if (parsedSets != null && parsedRestSeconds != null) {
                        onConfirm(parsedSets, parsedRestSeconds, alsoUpdateTemplate)
                    }
                },
                enabled = isValid
            ) {
                Text("Adicionar")
            }
        },
        dismissButton = {
            GymSlutTextButton(onClick = onDismiss) {
                Text("Cancelar", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveExerciseCard(
    group: ActiveExerciseGroup,
    canDeleteExercise: Boolean,
    onOpenExerciseHistory: (Long) -> Unit,
    onWeightChange: (SessionSetEntity, String) -> Unit,
    onRepsChange: (SessionSetEntity, String) -> Unit,
    onDurationSecondsChange: (SessionSetEntity, String) -> Unit,
    onCardioMinutesChange: (SessionSetEntity, String) -> Unit,
    onDistanceKmChange: (SessionSetEntity, String) -> Unit,
    onToggleCompleted: (SessionSetEntity) -> Unit,
    onAddExtraSet: () -> Unit,
    onRemoveSet: (Long) -> Unit,
    onKeepPreviousProgression: () -> Unit,
    onOpenReplacePicker: () -> Unit,
    onRequestDelete: () -> Unit,
    onInspectReference: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val canRemove = group.sets.size > 1
    var menuExpanded by remember { mutableStateOf(false) }

    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = group.exerciseName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${group.equipmentName} •",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Descanso ${group.restSeconds}s",
                            style = numeric.metricSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (group.exerciseId != null) {
                        IconButton(onClick = { onOpenExerciseHistory(group.exerciseId) }) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = "Histórico de ${group.exerciseName}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onInspectReference) {
                        Icon(
                            imageVector = Icons.Outlined.PlayCircleOutline,
                            contentDescription = "Ver guia de execução",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = "Ações de ${group.exerciseName}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Substituir exercício") },
                            leadingIcon = {
                                Icon(Icons.Outlined.SwapHoriz, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                onOpenReplacePicker()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text("Excluir exercício")
                                    if (!canDeleteExercise) {
                                        Text(
                                            text = "Use Descartar para cancelar o treino",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            },
                            leadingIcon = {
                                Icon(Icons.Outlined.Delete, contentDescription = null)
                            },
                            enabled = canDeleteExercise,
                            onClick = {
                                menuExpanded = false
                                onRequestDelete()
                            }
                        )
                    }
                }
            }
            }

            group.progressionSuggestion?.let { suggestion ->
                val suggestedRepRange = group.targetRepsMin
                    ?.takeIf { it < group.targetReps }
                    ?.let { "$it–${group.targetReps}" }
                    ?: suggestion.suggestedReps?.toString().orEmpty()
                val message = when (suggestion.guidance) {
                    ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_LOAD ->
                        "Meta ${ExerciseMetricsFormatter.formatPrescription(group.trackingType, group.targetSets, group.targetReps, group.restSeconds, group.targetDurationSeconds, null, includeRest = false, targetRepsMin = group.targetRepsMin)} batida • Sugestão: ${suggestion.suggestedWeightKg?.let(ExerciseMetricsFormatter::formatWeightKg)} kg ($suggestedRepRange reps)"
                    ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_REPS ->
                        "Meta de ${group.targetReps} reps batida • Sugestão: ${suggestion.suggestedReps} reps"
                    ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_DURATION ->
                        "Meta de ${group.targetDurationSeconds?.let(ExerciseMetricsFormatter::formatIsometricDuration)} batida • Sugestão: ${suggestion.suggestedDurationSeconds?.let(ExerciseMetricsFormatter::formatIsometricDuration)}"
                    ProgressionSuggestionEngine.Suggestion.Guidance.KEEP_WORKING -> when (group.trackingType) {
                        ExerciseTrackingType.WEIGHT_REPS ->
                            "Mantenha ${suggestion.suggestedWeightKg?.let(ExerciseMetricsFormatter::formatWeightKg)} kg e busque ${group.targetReps} reps em todas as séries antes de subir."
                        ExerciseTrackingType.BODYWEIGHT_REPS ->
                            "Continue buscando ${group.targetReps} reps em todas as séries antes de avançar."
                        ExerciseTrackingType.DURATION ->
                            "Mantenha ${group.targetDurationSeconds?.let(ExerciseMetricsFormatter::formatIsometricDuration)} em todas as séries antes de avançar."
                        ExerciseTrackingType.CARDIO_TIME_DISTANCE ->
                            "Resumo da última sessão disponível."
                    }
                    ProgressionSuggestionEngine.Suggestion.Guidance.PREVIOUS_SESSION_ONLY ->
                        "Resumo da última sessão disponível."
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.medium)
                        .padding(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    if (suggestion.guidance in setOf(
                            ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_LOAD,
                            ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_REPS,
                            ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_DURATION
                        )
                    ) {
                        GymSlutTextButton(onClick = onKeepPreviousProgression) {
                            Text("Manter anterior")
                        }
                    }
                }
            }

            HorizontalDivider(
                thickness = spacing.hairline,
                color = MaterialTheme.colorScheme.outlineVariant
            )

            // Cabeçalho único de colunas (ergonomia Hevy)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                Text(
                    text = "#",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(28.dp),
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
                when (group.trackingType) {
                    ExerciseTrackingType.WEIGHT_REPS -> {
                        Text(
                            text = "KG",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1.3f),
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                        Text(
                            text = "REPS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(0.85f),
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }

                    ExerciseTrackingType.BODYWEIGHT_REPS -> {
                        Text(
                            text = "REPS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }

                    ExerciseTrackingType.DURATION -> {
                        Text(
                            text = "TEMPO (s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }

                    ExerciseTrackingType.CARDIO_TIME_DISTANCE -> {
                        Text(
                            text = "MIN",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                        Text(
                            text = "KM",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
                Text(
                    text = "OK",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(48.dp),
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
                if (canRemove) {
                    Spacer(modifier = Modifier.width(48.dp))
                }
            }

            group.sets.forEach { set ->
                key(set.id) {
                    ActiveSetRow(
                        set = set,
                        trackingType = group.trackingType,
                        progression = group.progressionBySetId[set.id],
                        canRemove = canRemove,
                        onWeightChange = { onWeightChange(set, it) },
                        onRepsChange = { onRepsChange(set, it) },
                        onDurationSecondsChange = { onDurationSecondsChange(set, it) },
                        onCardioMinutesChange = { onCardioMinutesChange(set, it) },
                        onDistanceKmChange = { onDistanceKmChange(set, it) },
                        onToggleCompleted = { onToggleCompleted(set) },
                        onRemove = { onRemoveSet(set.id) }
                    )
                }
            }

            GymSlutTextButton(
                onClick = onAddExtraSet,
                modifier = Modifier.align(Alignment.Start)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(spacing.xs))
                Text("Adicionar série")
            }
        }
    }
}

@Composable
private fun ActiveSetRow(
    set: SessionSetEntity,
    trackingType: ExerciseTrackingType,
    progression: com.gymslut.app.core.workout.WorkoutSetProgressionEvaluator.SetProgression?,
    canRemove: Boolean,
    onWeightChange: (String) -> Unit,
    onRepsChange: (String) -> Unit,
    onDurationSecondsChange: (String) -> Unit,
    onCardioMinutesChange: (String) -> Unit,
    onDistanceKmChange: (String) -> Unit,
    onToggleCompleted: () -> Unit,
    onRemove: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    var weightText by remember(set.id) { mutableStateOf(formatWeightInput(set.weightKg)) }
    var repsText by remember(set.id) { mutableStateOf(set.reps.toString()) }
    var durationSecondsText by remember(set.id) {
        mutableStateOf((set.durationSeconds ?: 45).toString())
    }
    var cardioMinutesText by remember(set.id) {
        mutableStateOf(ExerciseMetricsFormatter.secondsToMinutesInput(set.durationSeconds ?: 1200))
    }
    var distanceKmText by remember(set.id) {
        mutableStateOf(ExerciseMetricsFormatter.distanceToInput(set.distanceKm))
    }

    val rowBackground = if (set.completed) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBackground, MaterialTheme.shapes.small)
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(spacing.xs)
      ) {
        Text(
            text = "S${set.setNumber}",
            style = numeric.metricSmall,
            color = if (set.completed) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.width(28.dp),
            textAlign = TextAlign.Center,
            maxLines = 1
        )

        when (trackingType) {
            ExerciseTrackingType.WEIGHT_REPS -> {
                CompactNumericInput(
                    value = weightText,
                    onValueChange = { value ->
                        weightText = value
                        onWeightChange(value)
                    },
                    onFocusLost = {
                        if (ActiveWorkoutViewModel.parseWeight(weightText) == null) {
                            weightText = formatWeightInput(set.weightKg)
                        }
                    },
                    placeholder = "0",
                    contentDescriptionText = "Carga em kg da série ${set.setNumber}",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1.3f)
                )

                CompactNumericInput(
                    value = repsText,
                    onValueChange = { value ->
                        repsText = value
                        onRepsChange(value)
                    },
                    onFocusLost = {
                        val parsed = repsText.trim().toIntOrNull()?.takeIf { it >= 0 }
                        if (parsed == null) {
                            repsText = set.reps.toString()
                        }
                    },
                    placeholder = "0",
                    contentDescriptionText = "Repetições da série ${set.setNumber}",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(0.85f)
                )
            }

            ExerciseTrackingType.BODYWEIGHT_REPS -> {
                CompactNumericInput(
                    value = repsText,
                    onValueChange = { value ->
                        repsText = value
                        onRepsChange(value)
                    },
                    onFocusLost = {
                        val parsed = repsText.trim().toIntOrNull()?.takeIf { it >= 0 }
                        if (parsed == null) {
                            repsText = set.reps.toString()
                        }
                    },
                    placeholder = "0",
                    contentDescriptionText = "Repetições da série ${set.setNumber}",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f)
                )
            }

            ExerciseTrackingType.DURATION -> {
                CompactNumericInput(
                    value = durationSecondsText,
                    onValueChange = { value ->
                        durationSecondsText = value
                        onDurationSecondsChange(value)
                    },
                    onFocusLost = {
                        val parsed = durationSecondsText.trim().toIntOrNull()?.takeIf { it >= 0 }
                        if (parsed == null) {
                            durationSecondsText = (set.durationSeconds ?: 45).toString()
                        }
                    },
                    placeholder = "45",
                    contentDescriptionText = "Tempo em segundos da série ${set.setNumber}",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f)
                )
            }

            ExerciseTrackingType.CARDIO_TIME_DISTANCE -> {
                CompactNumericInput(
                    value = cardioMinutesText,
                    onValueChange = { value ->
                        cardioMinutesText = value
                        onCardioMinutesChange(value)
                    },
                    onFocusLost = {
                        val parsed = ExerciseMetricsFormatter.parseDecimalInput(cardioMinutesText)
                            ?.takeIf { it >= 0.0 }
                        if (parsed == null) {
                            cardioMinutesText = ExerciseMetricsFormatter.secondsToMinutesInput(
                                set.durationSeconds ?: 1200
                            )
                        }
                    },
                    placeholder = "20",
                    contentDescriptionText = "Minutos da série ${set.setNumber}",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f)
                )

                CompactNumericInput(
                    value = distanceKmText,
                    onValueChange = { value ->
                        distanceKmText = value
                        onDistanceKmChange(value)
                    },
                    onFocusLost = {
                        val trimmed = distanceKmText.trim()
                        if (trimmed.isNotEmpty()) {
                            val parsed = ExerciseMetricsFormatter.parseDecimalInput(trimmed)
                                ?.takeIf { it >= 0.0 }
                            if (parsed == null) {
                                distanceKmText = ExerciseMetricsFormatter.distanceToInput(set.distanceKm)
                            }
                        }
                    },
                    placeholder = "—",
                    contentDescriptionText = "Distância em km da série ${set.setNumber}",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Box(
            modifier = Modifier.width(48.dp),
            contentAlignment = Alignment.Center
        ) {
            Checkbox(
                checked = set.completed,
                onCheckedChange = { onToggleCompleted() },
                colors = CheckboxDefaults.colors(
                    checkedColor = MaterialTheme.colorScheme.primary,
                    checkmarkColor = MaterialTheme.colorScheme.onPrimary,
                    uncheckedColor = MaterialTheme.colorScheme.outline
                )
            )
        }

        if (canRemove) {
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Remover série",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
                }
            }

            Row(
          modifier = Modifier
              .fillMaxWidth()
              .padding(start = 28.dp, bottom = spacing.xs),
          horizontalArrangement = Arrangement.spacedBy(spacing.sm),
          verticalAlignment = Alignment.CenterVertically
      ) {
          Text(
              text = "Ant: ${progression?.previousSummary ?: "—"}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          progression?.deltaLabel?.let { delta ->
              Text(
                  text = delta,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary
              )
          }
          if (progression?.isPr == true) {
              Text(
                  text = "PR${progression.prReasonLabel?.let { " • $it" }.orEmpty()}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.tertiary,
                  modifier = Modifier.semantics {
                      contentDescription = "Novo recorde pessoal${progression.prReasonLabel?.let { ": $it" }.orEmpty()}"
                  }
              )
          }
      }
    }
}

@Composable
private fun CompactNumericInput(
    value: String,
    onValueChange: (String) -> Unit,
    onFocusLost: () -> Unit = {},
    placeholder: String,
    contentDescriptionText: String,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val isLargeFont = LocalDensity.current.fontScale >= 1.3f
    val inputTextStyle = if (isLargeFont) numeric.metricSmall else numeric.metricMedium
    var isFocused by remember { mutableStateOf(false) }

    val borderColor = if (isFocused) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        modifier = modifier.heightIn(min = spacing.minTouchTarget),
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = if (isFocused) 1.5.dp else spacing.hairline,
            color = borderColor
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.xs, vertical = spacing.sm),
            contentAlignment = Alignment.Center
        ) {
            BasicTextField(
                value = value,
                onValueChange = { candidate ->
                    if (isValidNumericInputCandidate(candidate, keyboardType)) {
                        onValueChange(candidate)
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                textStyle = inputTextStyle.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focusState ->
                        if (isFocused && !focusState.isFocused) {
                            onFocusLost()
                        }
                        isFocused = focusState.isFocused
                    }
                    .semantics { contentDescription = contentDescriptionText },
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = inputTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }
    }
}

private fun isValidNumericInputCandidate(candidate: String, keyboardType: KeyboardType): Boolean {
    if (candidate.isEmpty()) return true
    return if (keyboardType == KeyboardType.Number) {
        candidate.all { it.isDigit() }
    } else {
        var separators = 0
        candidate.all { ch ->
            when {
                ch.isDigit() -> true
                ch == '.' || ch == ',' -> {
                    separators++
                    separators <= 1
                }
                else -> false
            }
        }
    }
}

internal fun formatWeightInput(weightKg: Double): String {
    if (!weightKg.isFinite() || weightKg < 0.0) return "0"
    return DecimalFormat("0.##", DecimalFormatSymbols(Locale.US)).apply {
        roundingMode = RoundingMode.HALF_UP
    }.format(weightKg)
}
