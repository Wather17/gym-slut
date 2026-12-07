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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSectionHeader
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.time.WeekdayLabels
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
            onNotifyJsonSaveFailed("Conteúdo de exportação indisponível.")
            return@rememberLauncherForActivityResult
        }
        coroutineScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openOutputStream(uri)
                        ?: throw IOException("Não foi possível abrir o arquivo de destino.")
                    stream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }
                onNotifyJsonSaved()
            } catch (e: Exception) {
                onNotifyJsonSaveFailed(e.message ?: "Não foi possível salvar o arquivo JSON.")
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
        containerColor = MaterialTheme.colorScheme.background,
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
                    Icon(Icons.Outlined.Add, contentDescription = "Adicionar treino")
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
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (plan == null) {
            GymSlutEmptyState(
                title = "Plano não encontrado.",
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
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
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
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (plan.isActive) {
                                    GymSlutStatusBadge(text = "PLANO ATIVO")
                                } else {
                                    Text(
                                        text = "Plano inativo",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (!plan.isActive) {
                                GymSlutPrimaryButton(onClick = onActivatePlan) {
                                    Text("Ativar")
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
                        Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                        Text("Exportar JSON")
                    }
                    Spacer(modifier = Modifier.height(spacing.md))
                    GymSlutSectionHeader(title = "Treinos da divisão")
                }

                if (state.templates.isEmpty()) {
                    item {
                        GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Nenhum treino cadastrado neste plano. Toque em + para criar (ex.: Treino A).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "Editar ficha",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                HorizontalDivider(
                                    thickness = spacing.hairline,
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = spacing.xs),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        enabled = index > 0,
                                        onClick = { onMoveWorkoutTemplate(template, true) }
                                    ) {
                                        Icon(Icons.Outlined.ArrowUpward, contentDescription = "Subir treino")
                                    }
                                    IconButton(
                                        enabled = index < state.templates.lastIndex,
                                        onClick = { onMoveWorkoutTemplate(template, false) }
                                    ) {
                                        Icon(Icons.Outlined.ArrowDownward, contentDescription = "Descer treino")
                                    }
                                    IconButton(
                                        onClick = {
                                            onClearFormError()
                                            editingTemplate = template
                                            showTemplateDialog = true
                                        }
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Renomear treino")
                                    }
                                    IconButton(onClick = { deletingTemplate = template }) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "Excluir treino")
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(spacing.md))
                    GymSlutSectionHeader(title = "Cronograma semanal")
                }

                items((1..7).toList(), key = { day -> "schedule_$day" }) { day ->
                    val assignedId = state.scheduleByDay[day]
                    val assignedName = state.templates.firstOrNull { it.id == assignedId }?.name ?: "Descanso"
                    ScheduleDayRow(
                        dayLabel = WeekdayLabels.fullName(day),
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
            title = "Exportar plano em JSON",
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Text(
                        text = "Copie o JSON para pedir ajustes a uma IA ou salve um arquivo .json portátil.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    GymSlutPrimaryButton(
                        onClick = {
                            onRequestExportJson { json, _ ->
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Plano Gym Slut JSON", json))
                                onNotifyJsonCopied()
                                showExportDialog = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Copiar JSON")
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
                        Text("Salvar arquivo .json")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                com.gymslut.app.core.designsystem.components.GymSlutTextButton(
                    onClick = { showExportDialog = false }
                ) {
                    Text("Fechar", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    if (showTemplateDialog) {
        PlanNameDialog(
            initialName = editingTemplate?.name ?: "",
            title = if (editingTemplate == null) "Novo treino" else "Renomear treino",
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
            title = "Excluir treino",
            message = "Deseja excluir \"${target.name}\"?",
            confirmLabel = "Excluir",
            isDestructive = true,
            onConfirm = {
                onDeleteWorkoutTemplate(target)
                deletingTemplate = null
            }
        )
    }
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
                color = MaterialTheme.colorScheme.onSurface,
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
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Descanso") },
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
