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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutDestructiveButton
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.core.media.YouTubeLinkHelper
import com.gymslut.app.core.workout.ExerciseMetricsFormatter
import com.gymslut.app.core.workout.ProgressionSuggestionEngine
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.localization.CatalogLocalization
import com.gymslut.app.data.local.localization.localizedLabel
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
            title = stringResource(R.string.active_workout_leave_title),
            message = stringResource(R.string.active_workout_leave_message),
            confirmLabel = stringResource(R.string.active_workout_leave_confirm),
            dismissLabel = stringResource(R.string.active_workout_continue_action),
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
    val locale = rememberAppLocale()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val noVideoAppMessage = stringResource(R.string.catalog_error_no_video_app)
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
                .background(GymSlutTheme.colors.background),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.active_workout_loading),
                style = MaterialTheme.typography.bodyLarge,
                color = GymSlutTheme.colors.onSurfaceVariant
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
        containerColor = GymSlutTheme.colors.background,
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
                            color = GymSlutTheme.colors.onBackground,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = spacing.sm)
                        )
                        Text(
                            text = pluralStringResource(
                                R.plurals.active_workout_sets_progress,
                                state.totalSetsCount,
                                state.completedSetsCount,
                                state.totalSetsCount
                            ),
                            style = numeric.metricSmall,
                            color = GymSlutTheme.colors.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(MaterialTheme.shapes.extraSmall),
                        color = GymSlutTheme.colors.primary,
                        trackColor = GymSlutTheme.colors.surfaceContainerHighest,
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
                    Text(stringResource(R.string.active_workout_add_exercise_button))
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
                        Text(stringResource(R.string.active_workout_action_discard))
                    }
                    GymSlutPrimaryButton(
                        onClick = { showFinishDialog = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.active_workout_action_finish_workout))
                    }
                }
            }
        }
    }

    if (showFinishDialog) {
        val pendingCount = state.totalSetsCount - state.completedSetsCount
        val message = if (pendingCount > 0) {
            pluralStringResource(R.plurals.active_workout_finish_pending_message, pendingCount, pendingCount)
        } else {
            stringResource(R.string.active_workout_finish_message)
        }
        GymSlutConfirmDialog(
            onDismissRequest = { showFinishDialog = false },
            title = stringResource(R.string.active_workout_action_finish_workout),
            message = message,
            confirmLabel = stringResource(R.string.active_workout_action_finish),
            dismissLabel = stringResource(R.string.active_workout_continue_action),
            onConfirm = {
                showFinishDialog = false
                onConfirmFinish()
            }
        )
    }

    if (showDiscardDialog) {
        GymSlutConfirmDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = stringResource(R.string.active_workout_discard_title),
            message = stringResource(R.string.active_workout_discard_message),
            confirmLabel = stringResource(R.string.active_workout_action_discard),
            isDestructive = true,
            onConfirm = {
                showDiscardDialog = false
                onConfirmDiscard()
            }
        )
    }

    if (showAddExercisePicker) {
        ExerciseCatalogPickerDialog(
            title = stringResource(R.string.active_workout_add_exercise_title),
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
        val groupDisplayName = CatalogLocalization.localizeExerciseSnapshotName(
            name = group.exerciseName,
            isCustom = group.referenceData.exerciseIsCustom,
            defaultImageKey = group.referenceData.defaultImageKey,
            locale = locale
        )
        ExerciseCatalogPickerDialog(
            title = stringResource(R.string.active_workout_replace_picker_title, groupDisplayName),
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
                        snackbarHostState.showSnackbar(noVideoAppMessage)
                    }
                }
            }
        )
    }

    pendingReplace?.let { (group, newExercise) ->
        val groupDisplayName = CatalogLocalization.localizeExerciseSnapshotName(
            name = group.exerciseName,
            isCustom = group.referenceData.exerciseIsCustom,
            defaultImageKey = group.referenceData.defaultImageKey,
            locale = locale
        )
        val newDisplayName = CatalogLocalization.localizeExerciseName(newExercise.exercise, locale)
        ExerciseActionConfirmDialog(
            title = stringResource(R.string.active_workout_replace_title),
            message = stringResource(R.string.active_workout_replace_message, groupDisplayName, newDisplayName),
            completedSetsCount = group.completedSetsCount,
            showUpdateTemplateOption = group.existsInTemplate,
            confirmLabel = stringResource(R.string.active_workout_replace_action),
            isDestructive = group.hasCompletedSets,
            onDismiss = { pendingReplace = null },
            onConfirm = { alsoUpdateTemplate ->
                pendingReplace = null
                onReplaceExercise(group, newExercise.exercise.id, alsoUpdateTemplate)
            }
        )
    }

    pendingDeleteGroup?.let { group ->
        val groupDisplayName = CatalogLocalization.localizeExerciseSnapshotName(
            name = group.exerciseName,
            isCustom = group.referenceData.exerciseIsCustom,
            defaultImageKey = group.referenceData.defaultImageKey,
            locale = locale
        )
        ExerciseActionConfirmDialog(
            title = stringResource(R.string.active_workout_delete_exercise_title),
            message = stringResource(R.string.active_workout_delete_exercise_message, groupDisplayName),
            completedSetsCount = group.completedSetsCount,
            showUpdateTemplateOption = group.existsInTemplate,
            confirmLabel = stringResource(R.string.action_delete),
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
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
                if (completedSetsCount > 0) {
                    Text(
                        text = pluralStringResource(
                            R.plurals.active_workout_completed_sets_discard_warning,
                            completedSetsCount,
                            completedSetsCount
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.error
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
                            text = stringResource(R.string.active_workout_also_update_template),
                            style = MaterialTheme.typography.bodyMedium,
                            color = GymSlutTheme.colors.onSurface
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
                Text(stringResource(R.string.action_cancel), color = GymSlutTheme.colors.onSurfaceVariant)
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
    val locale = rememberAppLocale()
    val exercise = exerciseWithEquipment.exercise
    val exerciseDisplayName = CatalogLocalization.localizeExerciseName(exercise, locale)
    val equipmentDisplayName = CatalogLocalization.localizeEquipmentSnapshotName(
        name = exerciseWithEquipment.equipmentName,
        isCustom = exerciseWithEquipment.equipmentIsCustom,
        defaultImageKey = exerciseWithEquipment.equipmentDefaultImageKey,
        locale = locale
    )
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
    val setsError = if (parsedSets == null) stringResource(R.string.active_workout_error_sets_range) else null
    val restError = if (parsedRestSeconds == null) stringResource(R.string.active_workout_error_rest_range) else null
    val isValid = parsedSets != null && parsedRestSeconds != null

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.active_workout_add_exercise_title),
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(
                    text = exerciseDisplayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = GymSlutTheme.colors.onSurface
                )
                Text(
                    text = "$equipmentDisplayName • ${exercise.trackingType.localizedLabel(locale)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
                GymSlutTextField(
                    value = setsText,
                    onValueChange = { setsText = it },
                    label = { Text(stringResource(R.string.workout_editor_sets_label)) },
                    errorText = setsError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = restSecondsText,
                    onValueChange = { restSecondsText = it },
                    label = { Text(stringResource(R.string.active_workout_rest_short_label)) },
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
                            text = stringResource(R.string.active_workout_also_update_template),
                            style = MaterialTheme.typography.bodyMedium,
                            color = GymSlutTheme.colors.onSurface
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
                Text(stringResource(R.string.action_add))
            }
        },
        dismissButton = {
            GymSlutTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = GymSlutTheme.colors.onSurfaceVariant)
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
    val locale = rememberAppLocale()
    val displayExerciseName = CatalogLocalization.localizeExerciseSnapshotName(
        name = group.exerciseName,
        isCustom = group.referenceData.exerciseIsCustom,
        defaultImageKey = group.referenceData.defaultImageKey,
        locale = locale
    )
    val displayEquipmentName = CatalogLocalization.localizeEquipmentSnapshotName(
        name = group.equipmentName,
        isCustom = group.referenceData.equipmentIsCustom,
        defaultImageKey = group.referenceData.equipmentDefaultImageKey,
        locale = locale
    )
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
                        text = displayExerciseName,
                        style = MaterialTheme.typography.titleMedium,
                        color = GymSlutTheme.colors.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$displayEquipmentName •",
                            style = MaterialTheme.typography.bodySmall,
                            color = GymSlutTheme.colors.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(R.string.active_workout_rest_badge, group.restSeconds),
                            style = numeric.metricSmall,
                            color = GymSlutTheme.colors.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (group.exerciseId != null) {
                        IconButton(onClick = { onOpenExerciseHistory(group.exerciseId) }) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = stringResource(
                                    R.string.active_workout_history_cd,
                                    displayExerciseName
                                ),
                                tint = GymSlutTheme.colors.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onInspectReference) {
                        Icon(
                            imageVector = Icons.Outlined.PlayCircleOutline,
                            contentDescription = stringResource(R.string.exercise_picker_view_guide_cd),
                            tint = GymSlutTheme.colors.onSurfaceVariant
                        )
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                imageVector = Icons.Outlined.MoreVert,
                                contentDescription = stringResource(
                                    R.string.active_workout_actions_cd,
                                    displayExerciseName
                                ),
                                tint = GymSlutTheme.colors.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.active_workout_replace_title)) },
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
                                    Text(stringResource(R.string.active_workout_delete_exercise_title))
                                    if (!canDeleteExercise) {
                                        Text(
                                            text = stringResource(R.string.active_workout_cannot_delete_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = GymSlutTheme.colors.onSurfaceVariant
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
                        stringResource(
                            R.string.active_workout_suggestion_increase_load,
                            ExerciseMetricsFormatter.formatPrescription(
                                group.trackingType,
                                group.targetSets,
                                group.targetReps,
                                group.restSeconds,
                                group.targetDurationSeconds,
                                null,
                                includeRest = false,
                                targetRepsMin = group.targetRepsMin
                            ),
                            suggestion.suggestedWeightKg?.let(ExerciseMetricsFormatter::formatWeightKg).orEmpty(),
                            suggestedRepRange
                        )
                    ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_REPS ->
                        stringResource(
                            R.string.active_workout_suggestion_increase_reps,
                            group.targetReps,
                            suggestion.suggestedReps ?: group.targetReps
                        )
                    ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_DURATION ->
                        stringResource(
                            R.string.active_workout_suggestion_increase_duration,
                            group.targetDurationSeconds?.let(ExerciseMetricsFormatter::formatIsometricDuration).orEmpty(),
                            suggestion.suggestedDurationSeconds?.let(ExerciseMetricsFormatter::formatIsometricDuration).orEmpty()
                        )
                    ProgressionSuggestionEngine.Suggestion.Guidance.KEEP_WORKING -> when (group.trackingType) {
                        ExerciseTrackingType.WEIGHT_REPS ->
                            stringResource(
                                R.string.active_workout_suggestion_keep_weight,
                                suggestion.suggestedWeightKg?.let(ExerciseMetricsFormatter::formatWeightKg).orEmpty(),
                                group.targetReps
                            )
                        ExerciseTrackingType.BODYWEIGHT_REPS ->
                            stringResource(
                                R.string.active_workout_suggestion_keep_bodyweight,
                                group.targetReps
                            )
                        ExerciseTrackingType.DURATION ->
                            stringResource(
                                R.string.active_workout_suggestion_keep_duration,
                                group.targetDurationSeconds?.let(ExerciseMetricsFormatter::formatIsometricDuration).orEmpty()
                            )
                        ExerciseTrackingType.CARDIO_TIME_DISTANCE ->
                            stringResource(R.string.active_workout_suggestion_previous_only)
                    }
                    ProgressionSuggestionEngine.Suggestion.Guidance.PREVIOUS_SESSION_ONLY ->
                        stringResource(R.string.active_workout_suggestion_previous_only)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(GymSlutTheme.colors.secondaryContainer, MaterialTheme.shapes.medium)
                        .padding(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSecondaryContainer
                    )
                    if (suggestion.guidance in setOf(
                            ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_LOAD,
                            ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_REPS,
                            ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_DURATION
                        )
                    ) {
                        GymSlutTextButton(onClick = onKeepPreviousProgression) {
                            Text(stringResource(R.string.active_workout_keep_previous_action))
                        }
                    }
                }
            }

            HorizontalDivider(
                thickness = spacing.hairline,
                color = GymSlutTheme.colors.outlineVariant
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
                    color = GymSlutTheme.colors.onSurfaceVariant,
                    modifier = Modifier.width(28.dp),
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
                when (group.trackingType) {
                    ExerciseTrackingType.WEIGHT_REPS -> {
                        Text(
                            text = stringResource(R.string.active_workout_col_kg),
                            style = MaterialTheme.typography.labelSmall,
                            color = GymSlutTheme.colors.onSurfaceVariant,
                            modifier = Modifier.weight(1.3f),
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                        Text(
                            text = stringResource(R.string.active_workout_col_reps),
                            style = MaterialTheme.typography.labelSmall,
                            color = GymSlutTheme.colors.onSurfaceVariant,
                            modifier = Modifier.weight(0.85f),
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }

                    ExerciseTrackingType.BODYWEIGHT_REPS -> {
                        Text(
                            text = stringResource(R.string.active_workout_col_reps),
                            style = MaterialTheme.typography.labelSmall,
                            color = GymSlutTheme.colors.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }

                    ExerciseTrackingType.DURATION -> {
                        Text(
                            text = stringResource(R.string.active_workout_col_duration),
                            style = MaterialTheme.typography.labelSmall,
                            color = GymSlutTheme.colors.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }

                    ExerciseTrackingType.CARDIO_TIME_DISTANCE -> {
                        Text(
                            text = stringResource(R.string.active_workout_col_min),
                            style = MaterialTheme.typography.labelSmall,
                            color = GymSlutTheme.colors.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                        Text(
                            text = stringResource(R.string.active_workout_col_km),
                            style = MaterialTheme.typography.labelSmall,
                            color = GymSlutTheme.colors.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.active_workout_col_ok),
                    style = MaterialTheme.typography.labelSmall,
                    color = GymSlutTheme.colors.onSurfaceVariant,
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
                Text(stringResource(R.string.active_workout_add_set_button))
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
        GymSlutTheme.colors.primaryContainer.copy(alpha = 0.35f)
    } else {
        GymSlutTheme.colors.surface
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
            text = stringResource(R.string.active_workout_set_short_prefix, set.setNumber),
            style = numeric.metricSmall,
            color = if (set.completed) {
                GymSlutTheme.colors.primary
            } else {
                GymSlutTheme.colors.onSurfaceVariant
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
                    contentDescriptionText = stringResource(R.string.active_workout_set_weight_cd, set.setNumber),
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
                    contentDescriptionText = stringResource(R.string.active_workout_set_reps_cd, set.setNumber),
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
                    contentDescriptionText = stringResource(R.string.active_workout_set_reps_cd, set.setNumber),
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
                    contentDescriptionText = stringResource(R.string.active_workout_set_duration_cd, set.setNumber),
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
                    contentDescriptionText = stringResource(R.string.active_workout_set_minutes_cd, set.setNumber),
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
                    contentDescriptionText = stringResource(R.string.active_workout_set_distance_cd, set.setNumber),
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
                    checkedColor = GymSlutTheme.colors.primary,
                    checkmarkColor = GymSlutTheme.colors.onPrimary,
                    uncheckedColor = GymSlutTheme.colors.outline
                )
            )
        }

        if (canRemove) {
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.active_workout_remove_set_cd),
                    tint = GymSlutTheme.colors.onSurfaceVariant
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
              text = stringResource(
                  R.string.active_workout_previous_set_label,
                  progression?.previousSummary ?: "—"
              ),
              style = MaterialTheme.typography.labelSmall,
              color = GymSlutTheme.colors.onSurfaceVariant
          )
          progression?.deltaLabel?.let { delta ->
              Text(
                  text = delta,
                  style = MaterialTheme.typography.labelSmall,
                  color = GymSlutTheme.colors.primary
              )
          }
          if (progression?.isPr == true) {
              val prCd = progression.prReasonLabel?.let {
                  stringResource(R.string.active_workout_pr_with_reason_cd, it)
              } ?: stringResource(R.string.active_workout_pr_cd)
              Text(
                  text = "PR${progression.prReasonLabel?.let { " • $it" }.orEmpty()}",
                  style = MaterialTheme.typography.labelSmall,
                  color = GymSlutTheme.colors.secondary,
                  modifier = Modifier.semantics {
                      contentDescription = prCd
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
        GymSlutTheme.colors.primary
    } else {
        GymSlutTheme.colors.outlineVariant
    }

    Surface(
        modifier = modifier.heightIn(min = spacing.minTouchTarget),
        shape = MaterialTheme.shapes.extraSmall,
        color = GymSlutTheme.colors.surfaceContainerLow,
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
                    color = GymSlutTheme.colors.onSurface,
                    textAlign = TextAlign.Center
                ),
                cursorBrush = SolidColor(GymSlutTheme.colors.primary),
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
                                color = GymSlutTheme.colors.onSurfaceVariant,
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
