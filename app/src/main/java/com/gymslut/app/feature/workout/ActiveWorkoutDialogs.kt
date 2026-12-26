package com.gymslut.app.feature.workout

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.localization.CatalogLocalization
import com.gymslut.app.data.local.localization.localizedLabel
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.repository.WorkoutPrescriptionSanitizer

@Composable
internal fun ExerciseActionConfirmDialog(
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
internal fun AddSessionExerciseConfirmDialog(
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
