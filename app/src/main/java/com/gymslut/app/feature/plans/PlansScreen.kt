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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
        onBuildAiPrompt = viewModel::buildAiPrompt,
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
    onBuildAiPrompt: () -> String = { "" },
    onNotifyPromptCopied: () -> Unit = {}
) {
    val spacing = GymSlutTheme.spacing
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showPlanDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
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
        containerColor = MaterialTheme.colorScheme.background,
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
                Icon(Icons.Outlined.Add, contentDescription = "Novo plano")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.lg, vertical = spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                GymSlutSecondaryButton(
                    onClick = {
                        onClearImportSession()
                        showImportDialog = true
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.FileUpload, contentDescription = null)
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Text("Importar JSON")
                }
                GymSlutSecondaryButton(
                    onClick = {
                        val prompt = onBuildAiPrompt()
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Prompt Gym Slut", prompt))
                        onNotifyPromptCopied()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Text("Prompt para IA")
                }
            }
            if (state.plans.isEmpty()) {
                GymSlutEmptyState(
                    title = "Nenhum plano cadastrado",
                    description = "Toque em + para criar sua primeira divisão de treinos ou importe um JSON.",
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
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
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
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
                                    contentDescription = if (plan.isActive) "Plano ativo" else "Ativar plano",
                                    tint = if (plan.isActive) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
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
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (plan.isActive) {
                                    Spacer(modifier = Modifier.height(spacing.xs))
                                    GymSlutStatusBadge(text = "PLANO ATIVO")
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
                                    contentDescription = "Renomear plano",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { deletingPlan = plan }) {
                                Icon(
                                    Icons.Outlined.Delete,
                                    contentDescription = "Excluir plano",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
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

    if (showPlanDialog) {
        PlanNameDialog(
            initialName = editingPlan?.name ?: "",
            title = if (editingPlan == null) "Novo plano de treino" else "Renomear plano",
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
            title = "Excluir plano",
            message = "Deseja excluir \"${target.name}\" e todas as suas fichas?",
            confirmLabel = "Excluir",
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
                label = { Text("Nome") },
                errorText = errorText,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            GymSlutTextButton(onClick = { onConfirm(name) }) {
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
