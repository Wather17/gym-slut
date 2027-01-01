package com.gymslut.app.feature.plans

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import kotlinx.coroutines.CancellationException
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutFab
import com.gymslut.app.core.designsystem.components.GymSlutLoadingState
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSectionHeader
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.data.local.entity.WorkoutTemplateEntity

@Composable
fun PlanDetailScreen(
    onOpenWorkoutEditor: (Long) -> Unit,
    viewModel: PlanDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    PlanDetailScreenContent(
        state = state,
        onOpenWorkoutEditor = onOpenWorkoutEditor,
        onActivatePlan = viewModel::activatePlan,
        onMoveWorkoutTemplate = viewModel::moveWorkoutTemplate,
        onSaveWorkoutTemplate = viewModel::saveWorkoutTemplate,
        onDeleteWorkoutTemplate = viewModel::deleteWorkoutTemplate,
        onSetScheduleDay = viewModel::setScheduleDay,
        onClearFormError = viewModel::clearFormError,
        onClearFeedbackMessage = viewModel::clearFeedbackMessage,
        onRequestExportJson = viewModel::exportPlanJson,
        onConsumePendingExportJson = viewModel::consumePendingExportJson,
        onClearPendingExportJson = viewModel::clearPendingExportJson,
        onNotifyJsonCopied = viewModel::notifyJsonCopied,
        onNotifyJsonSaved = viewModel::notifyJsonSaved,
        onNotifyJsonSaveFailed = viewModel::notifyJsonSaveFailed
    )
}

@Composable
internal fun PlanDetailScreenContent(
    state: PlanDetailUiState,
    onOpenWorkoutEditor: (Long) -> Unit,
    onActivatePlan: () -> Unit,
    onMoveWorkoutTemplate: (WorkoutTemplateEntity, Boolean) -> Unit,
    onSaveWorkoutTemplate: (editingId: Long?, name: String, onSuccess: () -> Unit) -> Unit,
    onDeleteWorkoutTemplate: (WorkoutTemplateEntity) -> Unit,
    onSetScheduleDay: (Int, Long?) -> Unit,
    onClearFormError: () -> Unit,
    onClearFeedbackMessage: () -> Unit,
    onRequestExportJson: ((String, String) -> Unit) -> Unit = {},
    onConsumePendingExportJson: () -> String? = { null },
    onClearPendingExportJson: () -> Unit = {},
    onNotifyJsonCopied: () -> Unit = {},
    onNotifyJsonSaved: () -> Unit = {},
    onNotifyJsonSaveFailed: (String?) -> Unit = {}
) {
    val spacing = GymSlutTheme.spacing
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val exportUnavailableMessage = stringResource(R.string.plan_detail_error_export_unavailable)
    val openDestinationErrorMessage = stringResource(R.string.plan_detail_error_open_destination)
    val saveJsonErrorMessage = stringResource(R.string.plan_detail_error_save_json)
    val exportClipboardLabel = stringResource(R.string.plan_detail_export_clipboard_label)

    var showTemplateDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var editingTemplate by remember { mutableStateOf<WorkoutTemplateEntity?>(null) }
    var deletingTemplate by remember { mutableStateOf<WorkoutTemplateEntity?>(null) }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = onConsumePendingExportJson()
        if (uri == null) {
            onClearPendingExportJson()
            return@rememberLauncherForActivityResult
        }
        if (json == null) {
            onNotifyJsonSaveFailed(exportUnavailableMessage)
            return@rememberLauncherForActivityResult
        }
        coroutineScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openOutputStream(uri)
                        ?: throw IOException(openDestinationErrorMessage)
                    stream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }
                onNotifyJsonSaved()
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                onNotifyJsonSaveFailed(e.message ?: saveJsonErrorMessage)
            }
        }
    }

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
            if (state.plan != null) {
                GymSlutFab(
                    onClick = {
                        onClearFormError()
                        editingTemplate = null
                        showTemplateDialog = true
                    }
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.plan_detail_add_workout_cd))
                }
            }
        }
    ) { innerPadding ->
        val plan = state.plan
        if (state.isLoading && plan == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                GymSlutLoadingState(
                    rows = 3,
                    contentDescription = stringResource(R.string.plan_detail_loading_cd)
                )
            }
        } else if (plan == null) {
            GymSlutEmptyState(
                title = stringResource(R.string.plan_detail_not_found),
                modifier = Modifier.padding(innerPadding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(spacing.lg, spacing.md, spacing.lg, 88.dp),
                verticalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                item {
                    GymSlutCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = if (plan.isActive) {
                            GymSlutTheme.colors.primary
                        } else {
                            GymSlutTheme.colors.outlineVariant
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(spacing.lg),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.md)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(spacing.xs)
                            ) {
                                Text(
                                    text = plan.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = GymSlutTheme.colors.onSurface
                                )
                                if (plan.isActive) {
                                    GymSlutStatusBadge(text = stringResource(R.string.plans_active_badge))
                                } else {
                                    Text(
                                        text = stringResource(R.string.plan_detail_inactive_label),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = GymSlutTheme.colors.onSurfaceVariant
                                    )
                                }
                            }
                            if (!plan.isActive) {
                                GymSlutPrimaryButton(onClick = onActivatePlan) {
                                    Text(stringResource(R.string.plan_detail_activate_action))
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(spacing.sm))
                    GymSlutSecondaryButton(
                        onClick = { showExportDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.FileDownload, contentDescription = null)
                        Spacer(modifier = Modifier.padding(horizontal = GymSlutTheme.spacing.xs))
                        Text(stringResource(R.string.plan_detail_export_json_action))
                    }
                    Spacer(modifier = Modifier.height(spacing.md))
                    GymSlutSectionHeader(title = stringResource(R.string.plan_detail_section_workouts))
                }

                if (state.templates.isEmpty()) {
                    item {
                        GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(R.string.plan_detail_empty_workouts),
                                style = MaterialTheme.typography.bodyMedium,
                                color = GymSlutTheme.colors.onSurfaceVariant,
                                modifier = Modifier.padding(spacing.lg)
                            )
                        }
                    }
                } else {
                    itemsIndexed(state.templates, key = { _, t -> t.id }) { index, template ->
                        GymSlutCard(
                            onClick = { onOpenWorkoutEditor(template.id) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            start = spacing.lg,
                                            end = spacing.lg,
                                            top = spacing.md,
                                            bottom = spacing.sm
                                        ),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = template.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = GymSlutTheme.colors.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = stringResource(R.string.plan_detail_edit_template_label),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GymSlutTheme.colors.primary
                                    )
                                }
                                HorizontalDivider(
                                    thickness = spacing.hairline,
                                    color = GymSlutTheme.colors.outlineVariant
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = spacing.lg, end = spacing.xs),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val summary = state.templateSummaries[template.id]
                                    Text(
                                        text = summary?.let {
                                            stringResource(
                                                R.string.plan_detail_template_summary,
                                                it.exerciseCount,
                                                it.totalSets
                                            )
                                        }.orEmpty(),
                                        style = GymSlutTheme.numericTypography.metricSmall,
                                        color = GymSlutTheme.colors.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        enabled = index > 0,
                                        onClick = { onMoveWorkoutTemplate(template, true) }
                                    ) {
                                        Icon(
                                            Icons.Outlined.ArrowUpward,
                                            contentDescription = stringResource(R.string.plan_detail_move_up_cd)
                                        )
                                    }
                                    IconButton(
                                        enabled = index < state.templates.lastIndex,
                                        onClick = { onMoveWorkoutTemplate(template, false) }
                                    ) {
                                        Icon(
                                            Icons.Outlined.ArrowDownward,
                                            contentDescription = stringResource(R.string.plan_detail_move_down_cd)
                                        )
                                    }
                                    Box {
                                        var menuExpanded by remember { mutableStateOf(false) }
                                        IconButton(onClick = { menuExpanded = true }) {
                                            Icon(
                                                Icons.Outlined.MoreVert,
                                                contentDescription = stringResource(R.string.plan_detail_more_options_cd)
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = menuExpanded,
                                            onDismissRequest = { menuExpanded = false },
                                            containerColor = GymSlutTheme.colors.surfaceContainerHigh,
                                            border = androidx.compose.foundation.BorderStroke(
                                                spacing.hairline,
                                                GymSlutTheme.colors.outlineVariant
                                            )
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text(stringResource(R.string.plan_detail_rename_workout_cd)) },
                                                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                                                onClick = {
                                                    menuExpanded = false
                                                    onClearFormError()
                                                    editingTemplate = template
                                                    showTemplateDialog = true
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = stringResource(R.string.plan_detail_delete_workout_cd),
                                                        color = GymSlutTheme.colors.error
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Outlined.Delete,
                                                        contentDescription = null,
                                                        tint = GymSlutTheme.colors.error
                                                    )
                                                },
                                                onClick = {
                                                    menuExpanded = false
                                                    deletingTemplate = template
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(spacing.md))
                    GymSlutSectionHeader(title = stringResource(R.string.plan_detail_section_schedule))
                }

                items((1..7).toList(), key = { day -> "schedule_$day" }) { day ->
                    val assignedId = state.scheduleByDay[day]
                    val assignedName = state.templates.firstOrNull { it.id == assignedId }?.name
                        ?: stringResource(R.string.plan_detail_rest_day)
                    ScheduleDayRow(
                        dayLabel = localizedWeekdayFullName(day),
                        assignedLabel = assignedName,
                        hasWorkout = assignedId != null,
                        templates = state.templates,
                        onSelectTemplate = { templateId ->
                            onSetScheduleDay(day, templateId)
                        }
                    )
                }
            }
        }
    }

    if (showExportDialog) {
        GymSlutDialog(
            onDismissRequest = { showExportDialog = false },
            title = stringResource(R.string.plan_detail_export_dialog_title),
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Text(
                        text = stringResource(R.string.plan_detail_export_dialog_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                    GymSlutPrimaryButton(
                        onClick = {
                            onRequestExportJson { json, _ ->
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText(exportClipboardLabel, json))
                                onNotifyJsonCopied()
                                showExportDialog = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.plan_detail_export_copy_action))
                    }
                    GymSlutSecondaryButton(
                        onClick = {
                            onRequestExportJson { _, fileName ->
                                showExportDialog = false
                                createDocumentLauncher.launch(fileName)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.plan_detail_export_save_file_action))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                com.gymslut.app.core.designsystem.components.GymSlutTextButton(
                    onClick = { showExportDialog = false }
                ) {
                    Text(stringResource(R.string.action_close), color = GymSlutTheme.colors.onSurfaceVariant)
                }
            }
        )
    }

    if (showTemplateDialog) {
        PlanNameDialog(
            initialName = editingTemplate?.name ?: "",
            title = stringResource(
                if (editingTemplate == null) {
                    R.string.plan_detail_new_workout_title
                } else {
                    R.string.plan_detail_rename_workout_title
                }
            ),
            errorText = state.formError,
            onDismiss = {
                onClearFormError()
                showTemplateDialog = false
            },
            onConfirm = { name ->
                onSaveWorkoutTemplate(editingTemplate?.id, name) {
                    showTemplateDialog = false
                }
            }
        )
    }

    deletingTemplate?.let { target ->
        GymSlutConfirmDialog(
            onDismissRequest = { deletingTemplate = null },
            title = stringResource(R.string.plan_detail_delete_workout_title),
            message = stringResource(R.string.plan_detail_delete_workout_message, target.name),
            confirmLabel = stringResource(R.string.action_delete),
            isDestructive = true,
            onConfirm = {
                onDeleteWorkoutTemplate(target)
                deletingTemplate = null
            }
        )
    }
}

@Composable
private fun localizedWeekdayFullName(dayOfWeek: Int): String = when (dayOfWeek) {
    1 -> stringResource(R.string.weekday_full_1)
    2 -> stringResource(R.string.weekday_full_2)
    3 -> stringResource(R.string.weekday_full_3)
    4 -> stringResource(R.string.weekday_full_4)
    5 -> stringResource(R.string.weekday_full_5)
    6 -> stringResource(R.string.weekday_full_6)
    7 -> stringResource(R.string.weekday_full_7)
    else -> stringResource(R.string.weekday_full_fallback, dayOfWeek)
}

@Composable
private fun ScheduleDayRow(
    dayLabel: String,
    assignedLabel: String,
    hasWorkout: Boolean,
    templates: List<WorkoutTemplateEntity>,
    onSelectTemplate: (Long?) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    var expanded by remember { mutableStateOf(false) }

    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Text(
                text = dayLabel,
                style = MaterialTheme.typography.bodyLarge,
                color = GymSlutTheme.colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            Box {
                GymSlutSecondaryButton(
                    onClick = { expanded = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = assignedLabel,
                        color = if (hasWorkout) {
                            GymSlutTheme.colors.primary
                        } else {
                            GymSlutTheme.colors.onSurfaceVariant
                        }
                    )
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.plan_detail_rest_day)) },
                        onClick = {
                            onSelectTemplate(null)
                            expanded = false
                        }
                    )
                    templates.forEach { template ->
                        DropdownMenuItem(
                            text = { Text(template.name) },
                            onClick = {
                                onSelectTemplate(template.id)
                                expanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}
