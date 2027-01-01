package com.gymslut.app.feature.plans

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.core.workout.ExerciseMetricsFormatter
import kotlinx.coroutines.CancellationException
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.local.localization.CatalogLocalization
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.filterCatalog
import com.gymslut.app.data.repository.PlanImportPreview
import com.gymslut.app.data.repository.PlanTransferManager
import com.gymslut.app.feature.catalog.ExerciseCatalogPickerDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

@Composable
private fun localizedWeekdayShortName(dayOfWeek: Int): String = when (dayOfWeek) {
    1 -> stringResource(R.string.weekday_short_1)
    2 -> stringResource(R.string.weekday_short_2)
    3 -> stringResource(R.string.weekday_short_3)
    4 -> stringResource(R.string.weekday_short_4)
    5 -> stringResource(R.string.weekday_short_5)
    6 -> stringResource(R.string.weekday_short_6)
    7 -> stringResource(R.string.weekday_short_7)
    else -> dayOfWeek.toString()
}

@Composable
internal fun PlanImportDialog(
    importPreview: PlanImportPreview?,
    activateOnImport: Boolean,
    importError: String?,
    catalogExercises: List<ExerciseWithEquipment>,
    onAnalyzeJson: (String) -> Unit,
    onUpdatePlanName: (String) -> Unit,
    onReplaceUnresolved: (itemKey: String, replacement: ExerciseWithEquipment) -> Unit,
    onIgnoreUnresolved: (itemKey: String) -> Unit,
    onToggleActivateOnImport: (Boolean) -> Unit,
    onBackToInput: () -> Unit,
    onConfirmImport: () -> Unit,
    onDismiss: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val locale = rememberAppLocale()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val fileTooLargeError = stringResource(R.string.plan_import_error_file_too_large)
    val fileReadFailedError = stringResource(R.string.plan_import_error_file_read)
    val fileOpenFailedError = stringResource(R.string.plan_import_error_file_open)
    var rawJsonText by remember { mutableStateOf("") }
    var fileReadError by remember { mutableStateOf<String?>(null) }
    var replacingItemKey by remember { mutableStateOf<String?>(null) }
    var pickerSearch by remember { mutableStateOf("") }
    var pickerMuscle by remember { mutableStateOf<MuscleGroup?>(null) }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val readResult = withContext(Dispatchers.IO) {
                    try {
                        Result.success(
                            context.contentResolver.openInputStream(uri)?.use { stream ->
                                val buffer = ByteArray(8192)
                                val out = ByteArrayOutputStream()
                                var total = 0
                                while (true) {
                                    val read = stream.read(buffer)
                                    if (read <= 0) break
                                    total += read
                                    if (total > PlanTransferManager.MAX_IMPORT_BYTES) {
                                        throw IllegalArgumentException(fileTooLargeError)
                                    }
                                    out.write(buffer, 0, read)
                                }
                                out.toByteArray().toString(StandardCharsets.UTF_8)
                            }
                        )
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        Result.failure(e)
                    }
                }
                readResult.onSuccess { content ->
                    if (content != null) {
                        rawJsonText = content
                        fileReadError = null
                        onAnalyzeJson(content)
                    } else {
                        fileReadError = fileReadFailedError
                    }
                }.onFailure { err ->
                    fileReadError = (err as? IllegalArgumentException)?.message ?: fileOpenFailedError
                }
            }
        }
    }

    if (importPreview == null) {
        GymSlutDialog(
            onDismissRequest = onDismiss,
            title = stringResource(R.string.plan_import_title),
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    Text(
                        text = stringResource(R.string.plan_import_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                    GymSlutSecondaryButton(
                        onClick = {
                            openDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                        Spacer(modifier = Modifier.width(spacing.xs))
                        Text(stringResource(R.string.plan_import_open_file_action))
                    }
                    GymSlutTextField(
                        value = rawJsonText,
                        onValueChange = {
                            rawJsonText = it
                            fileReadError = null
                        },
                        label = { Text(stringResource(R.string.plan_import_json_label)) },
                        singleLine = false,
                        maxLines = 8,
                        errorText = fileReadError ?: importError,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                GymSlutPrimaryButton(onClick = { onAnalyzeJson(rawJsonText) }) {
                    Text(stringResource(R.string.plan_import_analyze_action))
                }
            },
            dismissButton = {
                GymSlutTextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel), color = GymSlutTheme.colors.onSurfaceVariant)
                }
            }
        )
    } else {
        GymSlutDialog(
            onDismissRequest = onDismiss,
            title = stringResource(R.string.plan_import_preview_title),
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    GymSlutTextField(
                        value = importPreview.planName,
                        onValueChange = onUpdatePlanName,
                        label = { Text(stringResource(R.string.plan_import_plan_name_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (importPreview.unresolvedCount > 0) {
                        GymSlutStatusBadge(
                            text = pluralStringResource(
                                R.plurals.plan_import_unresolved_badge,
                                importPreview.unresolvedCount,
                                importPreview.unresolvedCount
                            ),
                            containerColor = GymSlutTheme.colors.errorContainer,
                            contentColor = GymSlutTheme.colors.onErrorContainer,
                            borderColor = GymSlutTheme.colors.error
                        )
                    }
                    if (importPreview.typeErrorCount > 0) {
                        GymSlutStatusBadge(
                            text = pluralStringResource(
                                R.plurals.plan_import_type_error_badge,
                                importPreview.typeErrorCount,
                                importPreview.typeErrorCount
                            ),
                            containerColor = GymSlutTheme.colors.errorContainer,
                            contentColor = GymSlutTheme.colors.onErrorContainer,
                            borderColor = GymSlutTheme.colors.error
                        )
                    }
                    if (importPreview.unresolvedCount == 0 && importPreview.typeErrorCount == 0 && importPreview.hasEmptyWorkout) {
                        Text(
                            text = stringResource(R.string.plan_import_empty_workout_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = GymSlutTheme.colors.error
                        )
                    }

                    importError?.let { err ->
                        com.gymslut.app.core.designsystem.components.GymSlutErrorState(
                            title = stringResource(R.string.plan_import_error_title),
                            description = err
                        )
                    }

                    importPreview.workouts.forEach { workout ->
                        GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(spacing.sm),
                                verticalArrangement = Arrangement.spacedBy(spacing.xs)
                            ) {
                                Text(
                                    text = workout.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = GymSlutTheme.colors.onSurface
                                )
                                HorizontalDivider(
                                    thickness = spacing.hairline,
                                    color = GymSlutTheme.colors.outlineVariant
                                )
                                workout.exercises.forEach { item ->
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(GymSlutTheme.spacing.xxs)
                                    ) {
                                        val label = when {
                                            item.ignored -> stringResource(
                                                R.string.plan_import_item_ignored,
                                                item.sourceName
                                            )
                                            item.resolvedExercise != null -> {
                                                val ex = item.resolvedExercise
                                                val exName = CatalogLocalization.localizeExerciseName(ex.exercise, locale)
                                                val eqName = CatalogLocalization.localizeEquipmentSnapshotName(
                                                    name = ex.equipmentName,
                                                    isCustom = ex.equipmentIsCustom,
                                                    defaultImageKey = ex.equipmentDefaultImageKey,
                                                    locale = locale
                                                )
                                                "$exName ($eqName)"
                                            }
                                            else -> stringResource(
                                                R.string.plan_import_item_not_found,
                                                item.sourceName
                                            )
                                        }
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodySmall,
                                            textDecoration = if (item.ignored) TextDecoration.LineThrough else null,
                                            color = when {
                                                item.ignored -> GymSlutTheme.colors.onSurfaceVariant
                                                item.resolvedExercise == null -> GymSlutTheme.colors.error
                                                else -> GymSlutTheme.colors.onSurface
                                            }
                                        )
                                        val summary = ExerciseMetricsFormatter.formatPrescription(
                                            trackingType = item.effectiveTrackingType,
                                            targetSets = item.sets,
                                            targetReps = item.reps ?: 1,
                                            restSeconds = item.effectiveRestSeconds,
                                            targetDurationSeconds = item.durationSeconds,
                                            targetDistanceKm = item.distanceKm,
                                            includeRest = true,
                                            targetRepsMin = item.repsMin
                                        )
                                        Text(
                                            text = summary,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = GymSlutTheme.colors.onSurfaceVariant
                                        )
                                        item.validationError?.let { typeErr ->
                                            Text(
                                                text = typeErr,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = GymSlutTheme.colors.error
                                            )
                                        }
                                        if (!item.ignored && (item.resolvedExercise == null || item.validationError != null)) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                                            ) {
                                                GymSlutSecondaryButton(
                                                    onClick = {
                                                        pickerSearch = ""
                                                        pickerMuscle = null
                                                        replacingItemKey = item.key
                                                    }
                                                ) {
                                                    Text(stringResource(R.string.plan_import_action_replace))
                                                }
                                                GymSlutTextButton(
                                                    onClick = { onIgnoreUnresolved(item.key) }
                                                ) {
                                                    Text(stringResource(R.string.plan_import_action_ignore))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val activeDays = importPreview.weeklySchedule.entries
                        .filter { it.value != null }
                        .map { (day, name) ->
                            "${localizedWeekdayShortName(day)}: $name"
                        }
                        .joinToString(" • ")
                    Text(
                        text = if (activeDays.isEmpty()) {
                            stringResource(R.string.plan_import_schedule_all_rest)
                        } else {
                            stringResource(R.string.plan_import_schedule_summary, activeDays)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.plan_import_activate_switch),
                            style = MaterialTheme.typography.bodyMedium,
                            color = GymSlutTheme.colors.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = activateOnImport,
                            onCheckedChange = onToggleActivateOnImport
                        )
                    }
                }
            },
            confirmButton = {
                GymSlutPrimaryButton(
                    onClick = onConfirmImport,
                    enabled = importPreview.canConfirm
                ) {
                    Text(stringResource(R.string.plan_import_confirm_action))
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    GymSlutTextButton(onClick = onBackToInput) {
                        Text(stringResource(R.string.plan_import_back_action))
                    }
                    GymSlutTextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_cancel), color = GymSlutTheme.colors.onSurfaceVariant)
                    }
                }
            }
        )
    }

    replacingItemKey?.let { key ->
        ExerciseCatalogPickerDialog(
            title = stringResource(R.string.plan_import_replace_exercise_title),
            exercises = catalogExercises.filterCatalog(pickerSearch, pickerMuscle),
            searchQuery = pickerSearch,
            selectedMuscle = pickerMuscle,
            onSearchChange = { pickerSearch = it },
            onSelectMuscle = { pickerMuscle = it },
            onPickExercise = { chosen ->
                onReplaceUnresolved(key, chosen)
                replacingItemKey = null
            },
            onDismiss = { replacingItemKey = null }
        )
    }
}
