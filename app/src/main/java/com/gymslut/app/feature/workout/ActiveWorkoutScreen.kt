package com.gymslut.app.feature.workout

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutDestructiveButton
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.core.media.YouTubeLinkHelper
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.localization.CatalogLocalization
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.feature.catalog.ExerciseCatalogPickerDialog
import com.gymslut.app.feature.catalog.ExerciseReferenceSheet
import com.gymslut.app.feature.catalog.ExerciseReferenceUiData
import com.gymslut.app.feature.catalog.toReferenceUiData
import kotlinx.coroutines.launch
import java.io.File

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
        onRirChange = viewModel::updateSetRir,
        onToggleSetType = viewModel::toggleSetType,
        onToggleDiscomfort = viewModel::toggleExerciseDiscomfort,
        onReadinessChange = viewModel::updateSessionReadiness,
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

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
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
    onRirChange: (SessionSetEntity, Int?) -> Unit = { _, _ -> },
    onToggleSetType: (SessionSetEntity) -> Unit = {},
    onToggleDiscomfort: (ActiveExerciseGroup) -> Unit = {},
    onReadinessChange: (com.gymslut.app.data.local.entity.SessionReadiness?) -> Unit = {},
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
                    com.gymslut.app.core.designsystem.components.GymSlutProgressBar(
                        progress = { progress }
                    )
                    androidx.compose.foundation.layout.FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.active_workout_readiness_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = GymSlutTheme.colors.onSurfaceVariant,
                            modifier = Modifier.padding(end = spacing.xxs)
                        )
                        listOf(
                            com.gymslut.app.data.local.entity.SessionReadiness.LOW to R.string.active_workout_readiness_low,
                            com.gymslut.app.data.local.entity.SessionReadiness.NORMAL to R.string.active_workout_readiness_normal,
                            com.gymslut.app.data.local.entity.SessionReadiness.HIGH to R.string.active_workout_readiness_high
                        ).forEach { (value, labelRes) ->
                            com.gymslut.app.core.designsystem.components.GymSlutFilterChip(
                                selected = session.readiness == value,
                                onClick = { onReadinessChange(value) },
                                label = stringResource(labelRes)
                            )
                        }
                    }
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
                    onRirChange = onRirChange,
                    onToggleSetType = onToggleSetType,
                    onToggleDiscomfort = { onToggleDiscomfort(group) },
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
