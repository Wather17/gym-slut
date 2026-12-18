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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.workout.ExerciseMetricsFormatter
import com.gymslut.app.data.local.entity.MuscleGroup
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

private val dayShortLabels = mapOf(
    1 to "Seg",
    2 to "Ter",
    3 to "Qua",
    4 to "Qui",
    5 to "Sex",
    6 to "Sáb",
    7 to "Dom"
)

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
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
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
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            val buffer = ByteArray(8192)
                            val out = ByteArrayOutputStream()
                            var total = 0
                            while (true) {
                                val read = stream.read(buffer)
                                if (read <= 0) break
                                total += read
                                if (total > PlanTransferManager.MAX_IMPORT_BYTES) {
                                    throw IllegalArgumentException("Arquivo muito grande (limite de 1 MB).")
                                }
                                out.write(buffer, 0, read)
                            }
                            out.toByteArray().toString(StandardCharsets.UTF_8)
                        }
                    }
                }
                readResult.onSuccess { content ->
                    if (content != null) {
                        rawJsonText = content
                        fileReadError = null
                        onAnalyzeJson(content)
                    } else {
                        fileReadError = "Não foi possível ler o arquivo selecionado."
                    }
                }.onFailure { err ->
                    fileReadError = (err as? IllegalArgumentException)?.message
                        ?: "Erro ao abrir o arquivo .json."
                }
            }
        }
    }

    if (importPreview == null) {
        GymSlutDialog(
            onDismissRequest = onDismiss,
            title = "Importar plano em JSON",
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    Text(
                        text = "Cole o JSON gerado por IA (aceita blocos ```json```) ou abra um arquivo .json.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    GymSlutSecondaryButton(
                        onClick = {
                            openDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                        Spacer(modifier = Modifier.width(spacing.xs))
                        Text("Abrir arquivo .json")
                    }
                    GymSlutTextField(
                        value = rawJsonText,
                        onValueChange = {
                            rawJsonText = it
                            fileReadError = null
                        },
                        label = { Text("JSON do plano") },
                        singleLine = false,
                        maxLines = 8,
                        errorText = fileReadError ?: importError,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                GymSlutPrimaryButton(onClick = { onAnalyzeJson(rawJsonText) }) {
                    Text("Analisar plano")
                }
            },
            dismissButton = {
                GymSlutTextButton(onClick = onDismiss) {
                    Text("Cancelar", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    } else {
        GymSlutDialog(
            onDismissRequest = onDismiss,
            title = "Prévia da importação",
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
                        label = { Text("Nome do plano") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (importPreview.unresolvedCount > 0) {
                        GymSlutStatusBadge(
                            text = "${importPreview.unresolvedCount} PENDÊNCIA(S) NO CATÁLOGO",
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            borderColor = MaterialTheme.colorScheme.error
                        )
                    }
                    if (importPreview.typeErrorCount > 0) {
                        GymSlutStatusBadge(
                            text = "${importPreview.typeErrorCount} INCOMPATIBILIDADE(S) DE TIPO",
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            borderColor = MaterialTheme.colorScheme.error
                        )
                    }
                    if (importPreview.unresolvedCount == 0 && importPreview.typeErrorCount == 0 && importPreview.hasEmptyWorkout) {
                        Text(
                            text = "Todo treino precisa manter ao menos 1 exercício.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    importError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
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
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                HorizontalDivider(
                                    thickness = spacing.hairline,
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                                workout.exercises.forEach { item ->
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        val label = when {
                                            item.ignored -> "${item.sourceName} (Ignorado)"
                                            item.resolvedExercise != null ->
                                                "${item.resolvedExercise.exercise.name} (${item.resolvedExercise.equipmentName})"
                                            else -> "${item.sourceName} — não encontrado"
                                        }
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodySmall,
                                            textDecoration = if (item.ignored) TextDecoration.LineThrough else null,
                                            color = when {
                                                item.ignored -> MaterialTheme.colorScheme.onSurfaceVariant
                                                item.resolvedExercise == null -> MaterialTheme.colorScheme.error
                                                else -> MaterialTheme.colorScheme.onSurface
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
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        item.validationError?.let { typeErr ->
                                            Text(
                                                text = typeErr,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.error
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
                                                    Text("Substituir")
                                                }
                                                GymSlutTextButton(
                                                    onClick = { onIgnoreUnresolved(item.key) }
                                                ) {
                                                    Text("Ignorar")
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
                        .joinToString(" • ") { (day, name) ->
                            "${dayShortLabels[day]}: $name"
                        }
                    Text(
                        text = if (activeDays.isEmpty()) {
                            "Cronograma: todos os dias como Descanso"
                        } else {
                            "Cronograma: $activeDays"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Ativar plano ao importar",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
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
                    Text("Importar plano")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    GymSlutTextButton(onClick = onBackToInput) {
                        Text("Voltar")
                    }
                    GymSlutTextButton(onClick = onDismiss) {
                        Text("Cancelar", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        )
    }

    replacingItemKey?.let { key ->
        ExerciseCatalogPickerDialog(
            title = "Substituir exercício",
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
