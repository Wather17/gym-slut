package com.gymslut.app.feature.workout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.core.workout.ExerciseMetricsFormatter
import com.gymslut.app.core.workout.ProgressionSuggestionEngine
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.SessionReadiness
import com.gymslut.app.data.local.entity.SessionSetEntity
import com.gymslut.app.data.local.entity.SessionSetType
import com.gymslut.app.data.local.localization.CatalogLocalization
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ActiveExerciseCard(
    group: ActiveExerciseGroup,
    canDeleteExercise: Boolean,
    onOpenExerciseHistory: (Long) -> Unit,
    onWeightChange: (SessionSetEntity, String) -> Unit,
    onRepsChange: (SessionSetEntity, String) -> Unit,
    onDurationSecondsChange: (SessionSetEntity, String) -> Unit,
    onCardioMinutesChange: (SessionSetEntity, String) -> Unit,
    onDistanceKmChange: (SessionSetEntity, String) -> Unit,
    onRirChange: (SessionSetEntity, Int?) -> Unit = { _, _ -> },
    onToggleSetType: (SessionSetEntity) -> Unit = {},
    onToggleDiscomfort: () -> Unit = {},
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
                    verticalArrangement = Arrangement.spacedBy(GymSlutTheme.spacing.xxs)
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
                        if (group.hasDiscomfort) {
                            GymSlutStatusBadge(
                                text = stringResource(R.string.active_workout_discomfort_badge)
                            )
                        }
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
                                text = {
                                    Text(
                                        stringResource(
                                            if (group.hasDiscomfort) {
                                                R.string.active_workout_discomfort_clear
                                            } else {
                                                R.string.active_workout_discomfort_mark
                                            }
                                        )
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Outlined.WarningAmber, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onToggleDiscomfort()
                                }
                            )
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
                        if (group.trackingType == ExerciseTrackingType.WEIGHT_REPS) {
                            stringResource(
                                R.string.active_workout_suggestion_increase_reps_weighted,
                                suggestion.suggestedWeightKg?.let(ExerciseMetricsFormatter::formatWeightKg).orEmpty(),
                                suggestion.suggestedReps ?: group.targetReps,
                                suggestedRepRange
                            )
                        } else {
                            stringResource(
                                R.string.active_workout_suggestion_increase_reps,
                                group.targetReps,
                                suggestion.suggestedReps ?: group.targetReps
                            )
                        }
                    ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_DURATION ->
                        stringResource(
                            R.string.active_workout_suggestion_increase_duration,
                            group.targetDurationSeconds?.let(ExerciseMetricsFormatter::formatIsometricDuration).orEmpty(),
                            suggestion.suggestedDurationSeconds?.let(ExerciseMetricsFormatter::formatIsometricDuration).orEmpty()
                        )
                    ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE -> {
                        val targetLabel = when (group.trackingType) {
                            ExerciseTrackingType.WEIGHT_REPS ->
                                "${suggestion.suggestedWeightKg?.let(ExerciseMetricsFormatter::formatWeightKg).orEmpty()} kg"
                            ExerciseTrackingType.BODYWEIGHT_REPS ->
                                "${suggestion.suggestedReps ?: group.targetReps} reps"
                            ExerciseTrackingType.DURATION ->
                                (suggestion.suggestedDurationSeconds ?: group.targetDurationSeconds)
                                    ?.let(ExerciseMetricsFormatter::formatIsometricDuration).orEmpty()
                            ExerciseTrackingType.CARDIO_TIME_DISTANCE -> ""
                        }
                        when (suggestion.consolidationReason) {
                            ProgressionSuggestionEngine.Suggestion.ConsolidationReason.LONG_BREAK ->
                                stringResource(R.string.active_workout_suggestion_consolidate_long_break, targetLabel)
                            ProgressionSuggestionEngine.Suggestion.ConsolidationReason.EXCESSIVE_REST ->
                                stringResource(R.string.active_workout_suggestion_consolidate_excessive_rest, targetLabel)
                            ProgressionSuggestionEngine.Suggestion.ConsolidationReason.DISCOMFORT_REPORTED ->
                                stringResource(R.string.active_workout_suggestion_consolidate_discomfort, targetLabel)
                            ProgressionSuggestionEngine.Suggestion.ConsolidationReason.LOW_RIR ->
                                stringResource(R.string.active_workout_suggestion_consolidate_low_rir, targetLabel)
                            ProgressionSuggestionEngine.Suggestion.ConsolidationReason.RECENTLY_KEPT_PREVIOUS ->
                                stringResource(R.string.active_workout_suggestion_consolidate_cooldown, targetLabel)
                            else ->
                                stringResource(
                                    R.string.active_workout_suggestion_consolidate_sessions,
                                    suggestion.consolidatedSessions ?: 1,
                                    suggestion.requiredSessions ?: 2,
                                    targetLabel
                                )
                        }
                    }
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
                val withOrder = if (suggestion.orderChangedContext) {
                    "$message ${stringResource(R.string.active_workout_suggestion_order_changed)}"
                } else {
                    message
                }
                val finalMessage = if (
                    suggestion.readinessContext == SessionReadiness.LOW &&
                    suggestion.guidance in setOf(
                        ProgressionSuggestionEngine.Suggestion.Guidance.KEEP_WORKING,
                        ProgressionSuggestionEngine.Suggestion.Guidance.CONSOLIDATE
                    )
                ) {
                    "$withOrder ${stringResource(R.string.active_workout_suggestion_low_readiness)}"
                } else {
                    withOrder
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(GymSlutTheme.colors.secondaryContainer, MaterialTheme.shapes.medium)
                        .border(spacing.hairline, GymSlutTheme.colors.outline, MaterialTheme.shapes.medium)
                        .padding(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Text(
                        text = finalMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSecondaryContainer
                    )
                    if (suggestion.guidance in setOf(
                            ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_LOAD,
                            ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_REPS,
                            ProgressionSuggestionEngine.Suggestion.Guidance.INCREASE_DURATION
                        )
                    ) {
                        val focusManager = LocalFocusManager.current
                        GymSlutTextButton(
                            onClick = {
                                focusManager.clearFocus()
                                onKeepPreviousProgression()
                            }
                        ) {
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
                        onRirChange = { onRirChange(set, it) },
                        onToggleSetType = { onToggleSetType(set) },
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
    onRirChange: (Int?) -> Unit,
    onToggleSetType: () -> Unit,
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
    var weightFocused by remember(set.id) { mutableStateOf(false) }
    var repsFocused by remember(set.id) { mutableStateOf(false) }
    var durationFocused by remember(set.id) { mutableStateOf(false) }
    var cardioMinutesFocused by remember(set.id) { mutableStateOf(false) }
    var distanceFocused by remember(set.id) { mutableStateOf(false) }

    LaunchedEffect(set.id, set.weightKg, weightFocused) {
        if (!weightFocused && ActiveWorkoutViewModel.parseWeight(weightText) != set.weightKg) {
            weightText = formatWeightInput(set.weightKg)
        }
    }
    LaunchedEffect(set.id, set.reps, repsFocused) {
        if (!repsFocused && repsText.trim().toIntOrNull() != set.reps) {
            repsText = set.reps.toString()
        }
    }
    LaunchedEffect(set.id, set.durationSeconds, durationFocused) {
        val targetDuration = set.durationSeconds ?: 45
        if (!durationFocused && durationSecondsText.trim().toIntOrNull() != targetDuration) {
            durationSecondsText = targetDuration.toString()
        }
    }
    LaunchedEffect(set.id, set.durationSeconds, cardioMinutesFocused) {
        val targetSeconds = set.durationSeconds ?: 1200
        val currentSeconds = ExerciseMetricsFormatter.parseDecimalInput(cardioMinutesText)
            ?.let { Math.round(it * 60.0).toInt() }
        if (!cardioMinutesFocused && currentSeconds != targetSeconds) {
            cardioMinutesText = ExerciseMetricsFormatter.secondsToMinutesInput(targetSeconds)
        }
    }
    LaunchedEffect(set.id, set.distanceKm, distanceFocused) {
        if (!distanceFocused && ExerciseMetricsFormatter.parseDecimalInput(distanceKmText) != set.distanceKm) {
            distanceKmText = ExerciseMetricsFormatter.distanceToInput(set.distanceKm)
        }
    }

    val rowBackground = if (set.completed) {
        GymSlutTheme.colors.primaryContainer.copy(alpha = 0.35f) // ds-ignore: subtle completed set row tint
    } else {
        GymSlutTheme.colors.surface
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBackground, MaterialTheme.shapes.small)
            .padding(vertical = GymSlutTheme.spacing.xxs),
        verticalArrangement = Arrangement.spacedBy(GymSlutTheme.spacing.xxs)
    ) {
      Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(spacing.xs)
      ) {
        val isWarmup = set.setType == SessionSetType.WARMUP
        val setLabel = if (isWarmup) {
            stringResource(R.string.active_workout_set_warmup_short)
        } else {
            stringResource(R.string.active_workout_set_short_prefix, set.setNumber)
        }
        val setToggleCd = if (isWarmup) {
            stringResource(R.string.active_workout_set_toggle_working_cd)
        } else {
            stringResource(R.string.active_workout_set_toggle_warmup_cd, set.setNumber)
        }
        Box(
            modifier = Modifier
                .width(28.dp)
                .heightIn(min = spacing.minTouchTarget)
                .clickable(onClick = onToggleSetType)
                .semantics { contentDescription = setToggleCd },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = setLabel,
                style = numeric.metricSmall,
                color = when {
                    isWarmup -> GymSlutTheme.colors.onSurfaceVariant
                    set.completed -> GymSlutTheme.colors.primary
                    else -> GymSlutTheme.colors.onSurfaceVariant
                },
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }

        when (trackingType) {
            ExerciseTrackingType.WEIGHT_REPS -> {
                CompactNumericInput(
                    value = weightText,
                    onValueChange = { value ->
                        weightText = value
                        onWeightChange(value)
                    },
                    onFocusChange = { weightFocused = it },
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
                    onFocusChange = { repsFocused = it },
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
                    onFocusChange = { repsFocused = it },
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
                    onFocusChange = { durationFocused = it },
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
                    onFocusChange = { cardioMinutesFocused = it },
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
                    onFocusChange = { distanceFocused = it },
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

            val supportsRir = set.setType != SessionSetType.WARMUP && (
                trackingType == ExerciseTrackingType.WEIGHT_REPS ||
                    trackingType == ExerciseTrackingType.BODYWEIGHT_REPS
                )
            var rirMenuExpanded by remember(set.id) { mutableStateOf(false) }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = spacing.xl + spacing.xs, bottom = spacing.xs),
                verticalArrangement = Arrangement.spacedBy(spacing.xxs)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FlowRow(
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(min = 96.dp),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(spacing.xxs)
                    ) {
                        Text(
                            text = stringResource(
                                R.string.active_workout_previous_set_label,
                                progression?.previousSummary ?: "—"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = GymSlutTheme.colors.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        )
                        progression?.deltaLabel?.let { delta ->
                            Text(
                                text = delta,
                                style = MaterialTheme.typography.labelSmall,
                                color = GymSlutTheme.colors.primary
                            )
                        }
                    }
                    if (supportsRir) {
                        val rirLabel = set.rir?.let { rir ->
                            val formatted = if (rir >= 4) "4+" else rir.toString()
                            stringResource(R.string.active_workout_rir_value, formatted)
                        } ?: stringResource(R.string.active_workout_rir_none)
                        val rirCd = stringResource(R.string.active_workout_rir_cd, set.setNumber)
                        Box(
                            contentAlignment = Alignment.Center
                        ) {
                            Box {
                                Text(
                                    text = rirLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (set.rir != null) {
                                        GymSlutTheme.colors.primary
                                    } else {
                                        GymSlutTheme.colors.onSurfaceVariant
                                    },
                                    modifier = Modifier
                                        .border(
                                            spacing.hairline,
                                            if (set.rir != null) GymSlutTheme.colors.primary else GymSlutTheme.colors.outlineVariant,
                                            MaterialTheme.shapes.extraSmall
                                        )
                                        .clickable { rirMenuExpanded = true }
                                        .padding(horizontal = spacing.xs, vertical = spacing.xxs)
                                        .semantics { contentDescription = rirCd }
                                )
                                DropdownMenu(
                                    expanded = rirMenuExpanded,
                                    onDismissRequest = { rirMenuExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.active_workout_rir_clear)) },
                                        onClick = {
                                            rirMenuExpanded = false
                                            onRirChange(null)
                                        }
                                    )
                                    (0..4).forEach { value ->
                                        val label = if (value == 4) "4+" else value.toString()
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.active_workout_rir_value, label)) },
                                            onClick = {
                                                rirMenuExpanded = false
                                                onRirChange(value)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (progression?.isPr == true) {
                    val prCd = progression.prReasonLabel?.let {
                        stringResource(R.string.active_workout_pr_with_reason_cd, it)
                    } ?: stringResource(R.string.active_workout_pr_cd)
                    Text(
                        text = "PR${progression.prReasonLabel?.let { " • $it" }.orEmpty()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = GymSlutTheme.colors.secondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = prCd }
                    )
                }
            }
    }
}

@Composable
private fun CompactNumericInput(
    value: String,
    onValueChange: (String) -> Unit,
    onFocusChange: (Boolean) -> Unit = {},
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

    com.gymslut.app.core.designsystem.components.GymSlutInsetSurface(
        modifier = modifier.heightIn(min = spacing.minTouchTarget),
        shape = MaterialTheme.shapes.extraSmall,
        borderColor = borderColor,
        borderWidth = if (isFocused) 1.5.dp else spacing.hairline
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
                        onFocusChange(focusState.isFocused)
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
