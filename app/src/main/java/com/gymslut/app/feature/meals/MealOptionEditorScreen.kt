package com.gymslut.app.feature.meals

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapHoriz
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.meals.FoodNutritionResult
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.MealPracticality
import java.util.Locale

@Composable
fun MealOptionEditorScreen(
    onSaved: () -> Unit,
    viewModel: MealOptionEditorViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MealOptionEditorScreenContent(
        state = state,
        onNameChange = viewModel::updateName,
        onOccurrencesChange = viewModel::updateOccurrences,
        onPrepTimeChange = viewModel::updatePrepTime,
        onPracticalityChange = viewModel::updatePracticality,
        onYieldServingsChange = viewModel::updateYieldServings,
        onNotesChange = viewModel::updateNotes,
        onPickerSearchChange = viewModel::updatePickerSearch,
        onPickerCategorySelect = viewModel::selectPickerCategory,
        onResetPickerFilters = viewModel::resetPickerFilters,
        onAddFood = viewModel::addFoodItem,
        onItemQuantityChange = viewModel::updateItemQuantity,
        onItemUnitChange = viewModel::updateItemUnit,
        onItemPrepStateChange = viewModel::updateItemPrepState,
        onRemoveItem = viewModel::removeItem,
        onApplySubstituteInPlace = viewModel::applySubstituteInPlace,
        onSaveSubstituteAsVariation = viewModel::saveSubstituteAsVariation,
        onConsumeBanner = viewModel::consumeBannerMessage,
        onSave = { viewModel.save(onSaved) }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MealOptionEditorScreenContent(
    state: MealOptionEditorUiState,
    onNameChange: (String) -> Unit,
    onOccurrencesChange: (String) -> Unit,
    onPrepTimeChange: (String) -> Unit,
    onPracticalityChange: (MealPracticality?) -> Unit,
    onYieldServingsChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onPickerSearchChange: (String) -> Unit,
    onPickerCategorySelect: (FoodCategory?) -> Unit,
    onResetPickerFilters: () -> Unit,
    onAddFood: (FoodItemEntity) -> Unit,
    onItemQuantityChange: (Long, String) -> Unit,
    onItemUnitChange: (Long, FoodUnit) -> Unit,
    onItemPrepStateChange: (Long, FoodPrepState) -> Unit,
    onRemoveItem: (Long) -> Unit,
    onApplySubstituteInPlace: (Long, FoodItemEntity, Double, FoodUnit, FoodPrepState) -> Unit = { _, _, _, _, _ -> },
    onSaveSubstituteAsVariation: (Long, FoodItemEntity, Double, FoodUnit, FoodPrepState) -> Unit = { _, _, _, _, _ -> },
    onConsumeBanner: () -> Unit = {},
    onSave: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val snackbarHostState = remember { SnackbarHostState() }
    var showFoodPicker by remember { mutableStateOf(false) }
    var substitutingItem by remember { mutableStateOf<MealOptionEditorItemUi?>(null) }

    LaunchedEffect(state.bannerMessage) {
        state.bannerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onConsumeBanner()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .padding(horizontal = spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
        contentPadding = PaddingValues(vertical = spacing.md)
    ) {
        if (state.slotLabel.isNotBlank()) {
            item {
                Text(
                    text = "Refeição: ${state.slotLabel}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (!state.errorMessage.isNullOrBlank()) {
            item {
                Text(
                    text = state.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        item {
            GymSlutTextField(
                value = state.name,
                onValueChange = onNameChange,
                label = { Text("Nome da combinação (ex.: Opção A)") },
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                GymSlutTextField(
                    value = state.occurrencesText,
                    onValueChange = onOccurrencesChange,
                    label = { Text("Vezes / semana (0..21)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                GymSlutTextField(
                    value = state.prepTimeText,
                    onValueChange = onPrepTimeChange,
                    label = { Text("Preparo min (opc.)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Text("Praticidade (opcional)", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    MealPracticality.entries.forEach { level ->
                        GymSlutFilterChip(
                            selected = state.practicality == level,
                            onClick = {
                                onPracticalityChange(if (state.practicality == level) null else level)
                            },
                            label = level.labelPtBr
                        )
                    }
                }
                GymSlutTextField(
                    value = state.yieldServingsText,
                    onValueChange = onYieldServingsChange,
                    label = { Text("Rendimento em porções (opcional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = state.notes,
                    onValueChange = onNotesChange,
                    label = { Text("Observações (opcional)") },
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        state.previewNutrition?.let { nut ->
            item {
                GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(spacing.md),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        Text(
                            text = if (nut.isComplete) "Resumo nutricional" else "Resumo nutricional (parcial)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${formatEditorNum(nut.totalSummary.kcal)} kcal • P ${formatEditorNum(nut.totalSummary.proteinGrams)}g • C ${formatEditorNum(nut.totalSummary.carbsGrams)}g • G ${formatEditorNum(nut.totalSummary.fatGrams)}g",
                            style = numeric.metricMedium,
                            color = if (nut.isComplete) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Ingredientes (${state.items.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        items(state.items, key = { it.localId }) { itemUi ->
            val foodTitle = if (itemUi.food.variant.isBlank()) {
                itemUi.food.name
            } else {
                "${itemUi.food.name} (${itemUi.food.variant})"
            }
            GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = foodTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { substitutingItem = itemUi }) {
                            Icon(Icons.Outlined.SwapHoriz, contentDescription = "Substituir ${itemUi.food.name}")
                        }
                        IconButton(onClick = { onRemoveItem(itemUi.localId) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Remover ingrediente")
                        }
                    }

                    GymSlutTextField(
                        value = itemUi.quantityText,
                        onValueChange = { onItemQuantityChange(itemUi.localId, it) },
                        label = { Text("Quantidade") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        FoodUnit.entries.forEach { unit ->
                            GymSlutFilterChip(
                                selected = itemUi.unit == unit,
                                onClick = { onItemUnitChange(itemUi.localId, unit) },
                                label = unit.symbolPtBr
                            )
                        }
                        FoodPrepState.entries.forEach { prep ->
                            GymSlutFilterChip(
                                selected = itemUi.prepState == prep,
                                onClick = { onItemPrepStateChange(itemUi.localId, prep) },
                                label = prep.labelPtBr
                            )
                        }
                    }

                    when (val res = itemUi.nutritionResult) {
                        is FoodNutritionResult.Unavailable -> Text(
                            text = "Conversão indisponível: falta ${res.missingFactors.joinToString { it.labelPtBr }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        is FoodNutritionResult.Success -> Text(
                            text = "${formatEditorNum(res.summary.kcal)} kcal • P ${formatEditorNum(res.summary.proteinGrams)}g • C ${formatEditorNum(res.summary.carbsGrams)}g • G ${formatEditorNum(res.summary.fatGrams)}g",
                            style = numeric.metricSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        null -> Text(
                            text = "Informe uma quantidade > 0.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        item {
            GymSlutSecondaryButton(
                onClick = {
                    onResetPickerFilters()
                    showFoodPicker = true
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("+ Adicionar alimento")
            }
        }

        item {
            GymSlutPrimaryButton(
                onClick = onSave,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Salvar combinação")
            }
        }
    }
    }

    substitutingItem?.let { itemUi ->
        val parsedQty = FoodCatalogViewModel.parseDecimal(itemUi.quantityText)?.takeIf { it > 0.0 } ?: 1.0
        IngredientSubstituteSheet(
            sourceItem = itemUi,
            sourceQuantity = parsedQty,
            allFoods = state.allFoods.ifEmpty { state.catalogFoods },
            canSaveAsVariation = state.isEditing,
            onDismiss = { substitutingItem = null },
            onApplyInPlace = { candidate, qty, unit, prep ->
                substitutingItem = null
                onApplySubstituteInPlace(itemUi.localId, candidate, qty, unit, prep)
            },
            onSaveAsVariation = { candidate, qty, unit, prep ->
                substitutingItem = null
                onSaveSubstituteAsVariation(itemUi.localId, candidate, qty, unit, prep)
            }
        )
    }

    if (showFoodPicker) {
        GymSlutDialog(
            onDismissRequest = { showFoodPicker = false },
            title = "Selecionar alimento",
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    GymSlutTextField(
                        value = state.pickerSearch,
                        onValueChange = onPickerSearchChange,
                        placeholder = { Text("Buscar alimento...") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        item {
                            GymSlutFilterChip(
                                selected = state.pickerCategory == null,
                                onClick = { onPickerCategorySelect(null) },
                                label = "Todas"
                            )
                        }
                        items(FoodCategory.entries) { cat ->
                            GymSlutFilterChip(
                                selected = state.pickerCategory == cat,
                                onClick = { onPickerCategorySelect(if (state.pickerCategory == cat) null else cat) },
                                label = cat.labelPtBr
                            )
                        }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        items(state.catalogFoods, key = { it.id }) { food ->
                            val label = if (food.variant.isBlank()) food.name else "${food.name} — ${food.variant}"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showFoodPicker = false
                                        onAddFood(food)
                                    }
                                    .padding(vertical = spacing.sm),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(label, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    food.category.labelPtBr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                GymSlutTextButton(onClick = { showFoodPicker = false }) {
                    Text("Fechar")
                }
            }
        )
    }
}

private fun formatEditorNum(value: Double): String {
    val rounded = kotlin.math.round(value * 10.0) / 10.0
    return if (rounded % 1.0 == 0.0) {
        rounded.toLong().toString()
    } else {
        String.format(Locale.forLanguageTag("pt-BR"), "%.1f", rounded)
    }
}
