package com.gymslut.app.feature.meals

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontWeight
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
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.model.MealPlanTransferFoodDto
import com.gymslut.app.data.model.normalizePtBrSearch
import com.gymslut.app.data.repository.FoodCatalogMatcher
import com.gymslut.app.data.repository.MealPlanImportItemAction
import com.gymslut.app.data.repository.MealPlanImportItemPreview
import com.gymslut.app.data.repository.MealPlanImportPreview
import com.gymslut.app.data.repository.MealPlanTransferManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

internal fun filterLocalFoodsForPicker(
    foods: List<FoodItemEntity>,
    query: String
): List<FoodItemEntity> {
    val normalizedQuery = query.trim().normalizePtBrSearch()
    if (normalizedQuery.isEmpty()) return foods
    return foods.filter { food ->
        food.name.normalizePtBrSearch().contains(normalizedQuery) ||
            food.variant.normalizePtBrSearch().contains(normalizedQuery)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MealPlanImportDialog(
    importPreview: MealPlanImportPreview?,
    activateOnImport: Boolean,
    importError: String?,
    isImporting: Boolean,
    localFoods: List<FoodItemEntity>,
    onAnalyzeJson: (String) -> Unit,
    onUpdatePlanName: (String) -> Unit,
    onLinkLocalFood: (itemKey: String, food: FoodItemEntity) -> Unit,
    onCreateNewFood: (itemKey: String, foodDto: MealPlanTransferFoodDto) -> Unit,
    onIgnoreItem: (itemKey: String) -> Unit,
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
    var pickingItemKey by remember { mutableStateOf<String?>(null) }
    var pickerSearch by remember { mutableStateOf("") }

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
                                if (total > MealPlanTransferManager.MAX_IMPORT_BYTES) {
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
            title = "Importar plano alimentar (JSON)",
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    Text(
                        text = "Cole o JSON do plano alimentar (aceita blocos ```json```) ou abra um arquivo .json.",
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
                        label = { Text("JSON do plano alimentar") },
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
            title = "Prévia do plano alimentar",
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

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        if (importPreview.unresolvedCount > 0) {
                            GymSlutStatusBadge(
                                text = "${importPreview.unresolvedCount} PENDÊNCIA(S)",
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                borderColor = MaterialTheme.colorScheme.error
                            )
                        }
                        if (importPreview.newFoodCount > 0) {
                            GymSlutStatusBadge(
                                text = "${importPreview.newFoodCount} NOVO(S) ALIMENTO(S)"
                            )
                        }
                        if (importPreview.matchedLocalCount > 0) {
                            GymSlutStatusBadge(
                                text = "${importPreview.matchedLocalCount} VINCULADO(S)"
                            )
                        }
                    }

                    if (importPreview.unresolvedCount == 0 && importPreview.hasEmptyOption) {
                        Text(
                            text = "Toda combinação precisa manter ao menos 1 alimento válido.",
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

                    importPreview.meals.forEach { meal ->
                        GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(spacing.sm),
                                verticalArrangement = Arrangement.spacedBy(spacing.xs)
                            ) {
                                Text(
                                    text = "${meal.label} (${meal.mealType.labelPtBr})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                meal.options.forEach { option ->
                                    HorizontalDivider(
                                        thickness = spacing.hairline,
                                        color = MaterialTheme.colorScheme.outlineVariant
                                    )
                                    Text(
                                        text = "${option.name} • ${option.occurrencesPerWeek}x/sem",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    option.items.forEach { item ->
                                        MealPlanImportItemRow(
                                            item = item,
                                            onOpenPicker = {
                                                pickerSearch = item.sourceFoodName
                                                pickingItemKey = item.key
                                            },
                                            onCreateNewFood = { dto ->
                                                onCreateNewFood(item.key, dto)
                                            },
                                            onIgnore = { onIgnoreItem(item.key) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Ativar plano ao importar",
                            style = MaterialTheme.typography.bodyMedium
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
                    enabled = importPreview.canConfirm && !isImporting
                ) {
                    Text(if (isImporting) "Importando..." else "Importar plano")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    GymSlutTextButton(onClick = onBackToInput, enabled = !isImporting) {
                        Text("Voltar", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    GymSlutTextButton(onClick = onDismiss, enabled = !isImporting) {
                        Text("Cancelar", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        )
    }

    val activePickingKey = pickingItemKey
    if (activePickingKey != null && importPreview != null) {
        val targetItem = importPreview.allItems.firstOrNull { it.key == activePickingKey }
        val suggestedCandidates = (targetItem?.resolution as? FoodCatalogMatcher.FoodResolution.Ambiguous)
            ?.candidates
            .orEmpty()
        val filteredFoods = remember(localFoods, pickerSearch) {
            filterLocalFoodsForPicker(localFoods, pickerSearch)
        }
        GymSlutDialog(
            onDismissRequest = { pickingItemKey = null },
            title = "Vincular alimento local",
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    if (suggestedCandidates.isNotEmpty()) {
                        Text(
                            text = "Múltiplas variantes encontradas para \"${targetItem?.sourceFoodName}\":",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    GymSlutTextField(
                        value = pickerSearch,
                        onValueChange = { pickerSearch = it },
                        label = { Text("Buscar alimento no catálogo") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        items(filteredFoods, key = { it.id }) { food ->
                            GymSlutCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onLinkLocalFood(activePickingKey, food)
                                        pickingItemKey = null
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(spacing.sm),
                                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                                ) {
                                    Text(
                                        text = if (food.variant.isBlank()) food.name else "${food.name} (${food.variant})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "${food.category.labelPtBr} • ${food.kcal.toInt()} kcal / ${formatImportQty(food.referenceQuantity)}${food.referenceUnit.symbolPtBr}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                GymSlutTextButton(onClick = { pickingItemKey = null }) {
                    Text("Fechar", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MealPlanImportItemRow(
    item: MealPlanImportItemPreview,
    onOpenPicker: () -> Unit,
    onCreateNewFood: (MealPlanTransferFoodDto) -> Unit,
    onIgnore: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val sourceLabel = if (item.sourceFoodVariant.isNullOrBlank()) {
        item.sourceFoodName
    } else {
        "${item.sourceFoodName} (${item.sourceFoodVariant})"
    }
    val portionLabel = "${formatImportQty(item.quantity)}${item.unit.symbolPtBr} (${item.prepState.labelPtBr})"
    val embeddedFood = (item.resolution as? FoodCatalogMatcher.FoodResolution.Missing)?.embeddedFood

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = spacing.xs),
        verticalArrangement = Arrangement.spacedBy(spacing.xs)
    ) {
        Text(
            text = "$sourceLabel • $portionLabel",
            style = MaterialTheme.typography.bodyMedium,
            textDecoration = if (item.action is MealPlanImportItemAction.IgnoreItem) {
                TextDecoration.LineThrough
            } else {
                TextDecoration.None
            }
        )
        when (val action = item.action) {
            is MealPlanImportItemAction.UseLocalFood -> {
                val localLabel = if (action.food.variant.isBlank()) {
                    action.food.name
                } else {
                    "${action.food.name} (${action.food.variant})"
                }
                Text(
                    text = "Vinculado localmente: $localLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            is MealPlanImportItemAction.CreateNewFood -> {
                Text(
                    text = "Novo alimento a cadastrar: ${action.foodDto.name} (${action.foodDto.category.labelPtBr}, ${action.foodDto.kcal.toInt()} kcal)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            MealPlanImportItemAction.PendingResolution -> {
                val msg = when (item.resolution) {
                    is FoodCatalogMatcher.FoodResolution.Ambiguous ->
                        "Ambíguo: ${item.resolution.candidates.size} variantes no catálogo local"
                    else -> "Alimento ausente no catálogo e sem definição em foods[]"
                }
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            MealPlanImportItemAction.IgnoreItem -> {
                Text(
                    text = "Item ignorado na importação",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            GymSlutTextButton(onClick = onOpenPicker) {
                Text("Vincular local")
            }
            if (embeddedFood != null && item.action !is MealPlanImportItemAction.CreateNewFood) {
                GymSlutTextButton(onClick = { onCreateNewFood(embeddedFood) }) {
                    Text("Cadastrar novo")
                }
            }
            if (item.action !is MealPlanImportItemAction.IgnoreItem) {
                GymSlutTextButton(onClick = onIgnore) {
                    Text("Ignorar", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private fun formatImportQty(value: Double): String {
    val asLong = value.toLong()
    return if (value == asLong.toDouble()) asLong.toString() else "%.1f".format(value)
}
