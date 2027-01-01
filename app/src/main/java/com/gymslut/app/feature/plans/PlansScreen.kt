package com.gymslut.app.feature.plans

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutFab
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.data.local.entity.TrainingPlanEntity
import com.gymslut.app.data.model.ExerciseWithEquipment

@Composable
fun PlansScreen(
    onOpenPlan: (Long) -> Unit,
    viewModel: PlansViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    PlansScreenContent(
        state = state,
        onOpenPlan = onOpenPlan,
        onActivatePlan = viewModel::activatePlan,
        onSavePlan = viewModel::savePlan,
        onDeletePlan = viewModel::deletePlan,
        onClearFormError = viewModel::clearFormError,
        onClearFeedbackMessage = viewModel::clearFeedbackMessage,
        onAnalyzeImportJson = viewModel::analyzeImportJson,
        onUpdateImportPlanName = viewModel::updateImportPlanName,
        onReplaceUnresolved = viewModel::replaceUnresolvedExercise,
        onIgnoreUnresolved = viewModel::ignoreUnresolvedExercise,
        onToggleActivateOnImport = viewModel::setActivateOnImport,
        onClearImportSession = viewModel::clearImportSession,
        onConfirmImport = viewModel::confirmImport,
        onSelectAiPromptWindow = viewModel::setAiPromptWindow,
        onToggleAiPromptActivePlan = viewModel::setAiPromptIncludeActivePlan,
        onToggleAiPromptLoadAndSignals = viewModel::setAiPromptIncludeLoadAndSignals,
        onRequestAiPrompt = viewModel::buildAiPromptWithOptions,
        onNotifyPromptCopied = viewModel::notifyPromptCopied
    )
}

@Composable
internal fun PlansScreenContent(
    state: PlansUiState,
    onOpenPlan: (Long) -> Unit,
    onActivatePlan: (TrainingPlanEntity) -> Unit,
    onSavePlan: (editingId: Long?, name: String, onSuccess: () -> Unit) -> Unit,
    onDeletePlan: (TrainingPlanEntity) -> Unit,
    onClearFormError: () -> Unit,
    onClearFeedbackMessage: () -> Unit,
    onAnalyzeImportJson: (String) -> Unit = {},
    onUpdateImportPlanName: (String) -> Unit = {},
    onReplaceUnresolved: (String, ExerciseWithEquipment) -> Unit = { _, _ -> },
    onIgnoreUnresolved: (String) -> Unit = {},
    onToggleActivateOnImport: (Boolean) -> Unit = {},
    onClearImportSession: () -> Unit = {},
    onConfirmImport: (() -> Unit) -> Unit = {},
    onSelectAiPromptWindow: (com.gymslut.app.core.workout.HistoryWindow) -> Unit = {},
    onToggleAiPromptActivePlan: (Boolean) -> Unit = {},
    onToggleAiPromptLoadAndSignals: (Boolean) -> Unit = {},
    onRequestAiPrompt: ((String, Boolean) -> Unit) -> Unit = {},
    onNotifyPromptCopied: (Boolean) -> Unit = {}
) {
    val spacing = GymSlutTheme.spacing
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val promptClipboardLabel = stringResource(R.string.plans_ai_prompt_clipboard_label)

    var showPlanDialog by remember { mutableStateOf(false) }
    var showImportDialog by rememberSaveable { mutableStateOf(false) }
    var showAiPromptSheet by remember { mutableStateOf(false) }
    var editingPlan by remember { mutableStateOf<TrainingPlanEntity?>(null) }
    var deletingPlan by remember { mutableStateOf<TrainingPlanEntity?>(null) }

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
            GymSlutFab(
                onClick = {
                    onClearFormError()
                    editingPlan = null
                    showPlanDialog = true
                }
            ) {
                Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.plans_new_plan_cd))
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(GymSlutTheme.colors.background)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(androidx.compose.foundation.layout.IntrinsicSize.Max)
                    .padding(horizontal = spacing.lg, vertical = spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                GymSlutSecondaryButton(
                    onClick = {
                        onClearImportSession()
                        showImportDialog = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("plans_import_json_button")
                ) {
                    Icon(Icons.Outlined.FileUpload, contentDescription = null)
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Text(
                        text = stringResource(R.string.plans_action_import_json),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
                GymSlutSecondaryButton(
                    onClick = { showAiPromptSheet = true },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("plans_ai_prompt_button")
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Text(
                        text = stringResource(R.string.plans_action_ai_prompt),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
            if (state.plans.isEmpty()) {
                GymSlutEmptyState(
                    title = stringResource(R.string.plans_empty_title),
                    description = stringResource(R.string.plans_empty_description),
                    modifier = Modifier
                        .fillMaxSize()
                        .background(GymSlutTheme.colors.background)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(spacing.lg, spacing.xs, spacing.lg, 88.dp),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                items(state.plans, key = { it.id }) { plan ->
                    GymSlutCard(
                        onClick = { onOpenPlan(plan.id) },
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
                                .padding(horizontal = spacing.sm, vertical = spacing.md),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { onActivatePlan(plan) }) {
                                Icon(
                                    imageVector = if (plan.isActive) {
                                        Icons.Outlined.CheckCircle
                                    } else {
                                        Icons.Outlined.RadioButtonUnchecked
                                    },
                                    contentDescription = stringResource(
                                        if (plan.isActive) {
                                            R.string.plans_active_plan_cd
                                        } else {
                                            R.string.plans_activate_plan_cd
                                        }
                                    ),
                                    tint = if (plan.isActive) {
                                        GymSlutTheme.colors.primary
                                    } else {
                                        GymSlutTheme.colors.onSurfaceVariant
                                    }
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = spacing.xs)
                            ) {
                                Text(
                                    text = plan.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = GymSlutTheme.colors.onSurface
                                )
                                if (plan.isActive) {
                                    Spacer(modifier = Modifier.height(spacing.xs))
                                    GymSlutStatusBadge(text = stringResource(R.string.plans_active_badge))
                                }
                            }
                            IconButton(
                                onClick = {
                                    onClearFormError()
                                    editingPlan = plan
                                    showPlanDialog = true
                                }
                            ) {
                                Icon(
                                    Icons.Outlined.Edit,
                                    contentDescription = stringResource(R.string.plans_rename_plan_cd),
                                    tint = GymSlutTheme.colors.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { deletingPlan = plan }) {
                                Icon(
                                    Icons.Outlined.Delete,
                                    contentDescription = stringResource(R.string.plans_delete_plan_cd),
                                    tint = GymSlutTheme.colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }

    if (showImportDialog) {
        PlanImportDialog(
            importPreview = state.importPreview,
            activateOnImport = state.activateOnImport,
            importError = state.importError,
            catalogExercises = state.catalogExercises,
            onAnalyzeJson = onAnalyzeImportJson,
            onUpdatePlanName = onUpdateImportPlanName,
            onReplaceUnresolved = onReplaceUnresolved,
            onIgnoreUnresolved = onIgnoreUnresolved,
            onToggleActivateOnImport = onToggleActivateOnImport,
            onBackToInput = onClearImportSession,
            onConfirmImport = {
                onConfirmImport { showImportDialog = false }
            },
            onDismiss = {
                onClearImportSession()
                showImportDialog = false
            }
        )
    }

    if (showAiPromptSheet) {
        AiPromptSheet(
            options = state.aiPromptOptions,
            previewStats = state.aiPromptPreviewStats,
            activePlanName = state.activePlanName,
            onSelectWindow = onSelectAiPromptWindow,
            onToggleIncludeActivePlan = onToggleAiPromptActivePlan,
            onToggleIncludeLoadAndSignals = onToggleAiPromptLoadAndSignals,
            onCopyPrompt = {
                onRequestAiPrompt { prompt, includedHistory ->
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText(promptClipboardLabel, prompt))
                    onNotifyPromptCopied(includedHistory)
                    showAiPromptSheet = false
                }
            },
            onDismiss = { showAiPromptSheet = false }
        )
    }

    if (showPlanDialog) {
        PlanNameDialog(
            initialName = editingPlan?.name ?: "",
            title = stringResource(
                if (editingPlan == null) R.string.plans_new_plan_title else R.string.plans_rename_plan_title
            ),
            errorText = state.formError,
            onDismiss = {
                onClearFormError()
                showPlanDialog = false
            },
            onConfirm = { name ->
                onSavePlan(editingPlan?.id, name) {
                    showPlanDialog = false
                }
            }
        )
    }

    deletingPlan?.let { target ->
        GymSlutConfirmDialog(
            onDismissRequest = { deletingPlan = null },
            title = stringResource(R.string.plans_delete_plan_title),
            message = stringResource(R.string.plans_delete_plan_message, target.name),
            confirmLabel = stringResource(R.string.action_delete),
            isDestructive = true,
            onConfirm = {
                onDeletePlan(target)
                deletingPlan = null
            }
        )
    }
}

@Composable
internal fun PlanNameDialog(
    initialName: String,
    title: String,
    errorText: String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = title,
        text = {
            GymSlutTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.label_name)) },
                errorText = errorText,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            GymSlutTextButton(onClick = { onConfirm(name) }) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            GymSlutTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = GymSlutTheme.colors.onSurfaceVariant)
            }
        }
    )
}
