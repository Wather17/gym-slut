package com.gymslut.app.feature.meals

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutFab
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.meals.BrlCurrencyFormatter
import com.gymslut.app.core.meals.FoodNutritionCalculator
import com.gymslut.app.core.meals.FoodNutritionResult
import com.gymslut.app.core.meals.FoodUnitCostCalculator
import com.gymslut.app.core.meals.PortionCostResult
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodPriceEntity
import com.gymslut.app.data.local.entity.FoodUnit
import java.math.BigDecimal

@Composable
fun FoodCatalogScreen(
    initialFoodId: Long? = null,
    onInitialFoodOpened: () -> Unit = {},
    viewModel: FoodCatalogViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    FoodCatalogScreenContent(
        state = state,
        onSearchChange = viewModel::updateSearchQuery,
        onSelectCategory = viewModel::selectCategory,
        onClearEditorError = viewModel::clearEditorError,
        onConsumeBanner = viewModel::consumeBannerMessage,
        onSaveFood = viewModel::saveFood,
        onDeleteFood = viewModel::deleteFood,
        onSavePrice = viewModel::savePrice,
        onRemovePrice = viewModel::removePrice,
        initialFoodId = initialFoodId,
        onInitialFoodOpened = onInitialFoodOpened
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FoodCatalogScreenContent(
    state: FoodCatalogUiState,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (FoodCategory?) -> Unit,
    onClearEditorError: () -> Unit,
    onConsumeBanner: () -> Unit,
    onSaveFood: (
        editingFood: FoodItemEntity?,
        name: String,
        variant: String,
        category: FoodCategory,
        rawReferenceQuantity: String,
        referenceUnit: FoodUnit,
        referencePrepState: FoodPrepState,
        rawKcal: String,
        rawProtein: String,
        rawCarbs: String,
        rawFat: String,
        rawGramsPerUnit: String,
        rawGramsPerMl: String,
        rawPreparedPerRawFactor: String,
        notes: String,
        purchaseUnit: FoodUnit?,
        purchasePrepState: FoodPrepState?,
        onSaved: () -> Unit
    ) -> Unit,
    onDeleteFood: (FoodItemEntity) -> Unit,
    onSavePrice: (
        foodItemId: Long,
        rawPriceBrl: String,
        rawPackageQuantity: String,
        packageUnit: FoodUnit,
        packagePrepState: FoodPrepState,
        onSaved: () -> Unit
    ) -> Unit = { _, _, _, _, _, _ -> },
    onRemovePrice: (Long) -> Unit = {},
    initialFoodId: Long? = null,
    onInitialFoodOpened: () -> Unit = {}
) {
    val spacing = GymSlutTheme.spacing
    val snackbarHostState = remember { SnackbarHostState() }
    var inspectingFood by remember { mutableStateOf<FoodItemEntity?>(null) }
    var editingFood by remember { mutableStateOf<FoodItemEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var pendingDeleteFood by remember { mutableStateOf<FoodItemEntity?>(null) }
    var editingPriceFood by remember { mutableStateOf<FoodItemEntity?>(null) }

    LaunchedEffect(state.bannerMessage) {
        state.bannerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onConsumeBanner()
        }
    }

    LaunchedEffect(initialFoodId, state.allFoods) {
        val foodId = initialFoodId ?: return@LaunchedEffect
        state.allFoods.firstOrNull { it.id == foodId }?.let { food ->
            inspectingFood = food
            onInitialFoodOpened()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            GymSlutFab(
                onClick = {
                    onClearEditorError()
                    editingFood = null
                    showEditor = true
                }
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Adicionar alimento")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = spacing.lg)
        ) {
            Spacer(modifier = Modifier.height(spacing.sm))

            GymSlutTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Buscar alimento ou variante...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(spacing.xs))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                contentPadding = PaddingValues(vertical = spacing.xs)
            ) {
                item {
                    GymSlutFilterChip(
                        selected = state.selectedCategory == null,
                        onClick = { onSelectCategory(null) },
                        label = "Todas"
                    )
                }
                items(FoodCategory.entries) { category ->
                    GymSlutFilterChip(
                        selected = state.selectedCategory == category,
                        onClick = {
                            onSelectCategory(if (state.selectedCategory == category) null else category)
                        },
                        label = category.labelPtBr
                    )
                }
            }

            Spacer(modifier = Modifier.height(spacing.xs))

            if (state.filteredFoods.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RestaurantMenu,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (state.allFoods.isEmpty()) {
                                "Nenhum alimento cadastrado."
                            } else {
                                "Nenhum alimento encontrado para esse filtro."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    contentPadding = PaddingValues(bottom = spacing.xxl * 2)
                ) {
                    items(state.filteredFoods, key = { it.id }) { food ->
                        FoodItemCard(
                            food = food,
                            price = state.pricesByFoodId[food.id],
                            onClick = { inspectingFood = food }
                        )
                    }
                }
            }
        }
    }

    inspectingFood?.let { food ->
        FoodDetailDialog(
            food = food,
            price = state.pricesByFoodId[food.id],
            onDismiss = { inspectingFood = null },
            onEdit = {
                inspectingFood = null
                onClearEditorError()
                editingFood = food
                showEditor = true
            },
            onEditPrice = {
                inspectingFood = null
                onClearEditorError()
                editingPriceFood = food
            },
            onRequestDelete = {
                inspectingFood = null
                pendingDeleteFood = food
            }
        )
    }

    editingPriceFood?.let { food ->
        FoodPriceEditorDialog(
            food = food,
            initialPrice = state.pricesByFoodId[food.id],
            errorMessage = state.editorError,
            onDismiss = {
                editingPriceFood = null
                onClearEditorError()
            },
            onSave = { rawPrice, rawQty, unit, prep ->
                onSavePrice(food.id, rawPrice, rawQty, unit, prep) {
                    editingPriceFood = null
                }
            },
            onRemove = {
                editingPriceFood = null
                onRemovePrice(food.id)
            }
        )
    }

    if (showEditor) {
        FoodEditorDialog(
            initialFood = editingFood,
            errorMessage = state.editorError,
            onDismiss = {
                showEditor = false
                onClearEditorError()
            },
            onSave = { name, variant, category, refQty, refUnit, refPrep, kcal, p, c, f, gUnit, gMl, prepFactor, notes, purchaseUnit, purchasePrep ->
                onSaveFood(
                    editingFood,
                    name,
                    variant,
                    category,
                    refQty,
                    refUnit,
                    refPrep,
                    kcal,
                    p,
                    c,
                    f,
                    gUnit,
                    gMl,
                    prepFactor,
                    notes,
                    purchaseUnit,
                    purchasePrep
                ) {
                    showEditor = false
                }
            }
        )
    }

    pendingDeleteFood?.let { food ->
        val label = if (food.variant.isBlank()) food.name else "${food.name} (${food.variant})"
        GymSlutConfirmDialog(
            onDismissRequest = { pendingDeleteFood = null },
            title = "Excluir alimento",
            message = "Remover \"$label\" do seu catálogo pessoal?",
            confirmLabel = "Excluir",
            isDestructive = true,
            onConfirm = {
                pendingDeleteFood = null
                onDeleteFood(food)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FoodItemCard(
    food: FoodItemEntity,
    price: FoodPriceEntity?,
    onClick: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val title = if (food.variant.isBlank()) food.name else "${food.name} — ${food.variant}"

    GymSlutCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                GymSlutStatusBadge(text = food.category.labelPtBr)
            }

            Text(
                text = "Base: ${formatNumber(food.referenceQuantity)} ${food.referenceUnit.symbolPtBr} • ${food.referencePrepState.labelPtBr}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "${formatNumber(food.kcal)} kcal  |  P ${formatNumber(food.proteinGrams)}g  •  C ${formatNumber(food.carbsGrams)}g  •  G ${formatNumber(food.fatGrams)}g",
                style = numeric.metricMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                food.gramsPerUnit?.let { gUnit ->
                    GymSlutStatusBadge(text = "${formatNumber(gUnit)} g/un")
                }
                food.gramsPerMl?.let { gMl ->
                    GymSlutStatusBadge(text = "${formatNumber(gMl)} g/ml")
                }
                food.preparedPerRawFactor?.let { factor ->
                    GymSlutStatusBadge(text = "Rendimento ×${formatNumber(factor)}")
                }
            }

            if (price != null) {
                val unitCost = FoodUnitCostCalculator.unitCostBrl(price)
                Text(
                    text = "${BrlCurrencyFormatter.formatCents(price.priceCents)} / ${formatNumber(price.packageQuantity)} ${price.packageUnit.symbolPtBr} • ${BrlCurrencyFormatter.formatBrl(unitCost)}/${price.packageUnit.symbolPtBr}",
                    style = numeric.metricSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FoodDetailDialog(
    food: FoodItemEntity,
    price: FoodPriceEntity?,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onEditPrice: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    var simQuantity by remember(food.id) { mutableStateOf(formatNumber(food.referenceQuantity)) }
    var simUnit by remember(food.id) { mutableStateOf(food.referenceUnit) }
    var simPrepState by remember(food.id) { mutableStateOf(food.referencePrepState) }

    val parsedQty = FoodCatalogViewModel.parseDecimal(simQuantity)?.takeIf { it >= 0.0 }
    val nutritionResult = parsedQty?.let { qty ->
        FoodNutritionCalculator.calculateForPortion(food, qty, simUnit, simPrepState)
    }

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = if (food.variant.isBlank()) food.name else "${food.name} (${food.variant})",
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                Text(
                    text = "${food.category.labelPtBr} • Base: ${formatNumber(food.referenceQuantity)} ${food.referenceUnit.symbolPtBr} (${food.referencePrepState.labelPtBr})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (food.notes.isNotBlank()) {
                    Text(
                        text = food.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = "Simular porção",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                GymSlutTextField(
                    value = simQuantity,
                    onValueChange = { simQuantity = it },
                    label = { Text("Quantidade") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    FoodUnit.entries.forEach { unit ->
                        GymSlutFilterChip(
                            selected = simUnit == unit,
                            onClick = { simUnit = unit },
                            label = unit.symbolPtBr
                        )
                    }
                    FoodPrepState.entries.forEach { prep ->
                        GymSlutFilterChip(
                            selected = simPrepState == prep,
                            onClick = { simPrepState = prep },
                            label = prep.labelPtBr
                        )
                    }
                }

                when (nutritionResult) {
                    null -> Text(
                        text = "Informe uma quantidade válida (>= 0).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    is FoodNutritionResult.Unavailable -> Text(
                        text = "Conversão indisponível: falta ${nutritionResult.missingFactors.joinToString(", ") { it.labelPtBr }}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    is FoodNutritionResult.Success -> {
                        val s = nutritionResult.summary
                        Text(
                            text = "${formatNumber(s.kcal)} kcal • P ${formatNumber(s.proteinGrams)}g • C ${formatNumber(s.carbsGrams)}g • G ${formatNumber(s.fatGrams)}g",
                            style = numeric.metricMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                val portionCost = parsedQty?.let { qty ->
                    FoodUnitCostCalculator.calculatePortionCost(food, price, qty, simUnit, simPrepState)
                }
                when (portionCost) {
                    is PortionCostResult.Calculated -> Text(
                        text = "Custo estimado da porção: ${BrlCurrencyFormatter.formatBrl(portionCost.costBrl)}",
                        style = numeric.metricSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    PortionCostResult.MissingPrice -> Text(
                        text = "Sem preço de referência cadastrado.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    is PortionCostResult.ConversionUnavailable -> Text(
                        text = "Custo indisponível: falta ${portionCost.missingFactors.joinToString { it.labelPtBr }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    null -> Unit
                }

                GymSlutTextButton(onClick = onEditPrice) {
                    Text(if (price == null) "Cadastrar preço (R$)" else "Atualizar preço (R$)")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    GymSlutTextButton(onClick = onEdit) {
                        Icon(Icons.Outlined.Edit, contentDescription = null)
                        Text(" Editar")
                    }
                    GymSlutTextButton(onClick = onRequestDelete, destructive = true) {
                        Icon(Icons.Outlined.Delete, contentDescription = null)
                        Text(" Excluir")
                    }
                }
            }
        },
        confirmButton = {
            GymSlutTextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FoodPriceEditorDialog(
    food: FoodItemEntity,
    initialPrice: FoodPriceEntity?,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (rawPriceBrl: String, rawPackageQty: String, unit: FoodUnit, prepState: FoodPrepState) -> Unit,
    onRemove: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    var rawPrice by remember(food.id, initialPrice) {
        mutableStateOf(
            initialPrice?.let {
                BrlCurrencyFormatter.formatCents(it.priceCents).removePrefix("R$ ").trim()
            } ?: ""
        )
    }
    var rawQty by remember(food.id, initialPrice) {
        mutableStateOf(initialPrice?.let { formatNumber(it.packageQuantity) } ?: formatNumber(food.referenceQuantity))
    }
    var unit by remember(food.id, initialPrice) { mutableStateOf(initialPrice?.packageUnit ?: food.referenceUnit) }
    var prepState by remember(food.id, initialPrice) {
        mutableStateOf(initialPrice?.packagePrepState ?: food.referencePrepState)
    }

    val previewCents = BrlCurrencyFormatter.parseBrlToCents(rawPrice)
    val previewQty = FoodCatalogViewModel.parseDecimal(rawQty)?.takeIf { it > 0.0 }
    val previewUnitCost = if (previewCents != null && previewQty != null) {
        FoodUnitCostCalculator.unitCostBrl(
            FoodPriceEntity(
                foodItemId = food.id,
                priceCents = previewCents,
                packageQuantity = previewQty,
                packageUnit = unit,
                packagePrepState = prepState
            )
        )
    } else {
        null
    }

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = "Preço de referência (R$) — ${food.name}",
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                GymSlutTextField(
                    value = rawPrice,
                    onValueChange = { rawPrice = it },
                    label = { Text("Preço pago (R$, ex.: 24,00)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = rawQty,
                    onValueChange = { rawQty = it },
                    label = { Text("Quantidade da embalagem") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    FoodUnit.entries.forEach { u ->
                        GymSlutFilterChip(selected = unit == u, onClick = { unit = u }, label = u.symbolPtBr)
                    }
                    FoodPrepState.entries.forEach { p ->
                        GymSlutFilterChip(selected = prepState == p, onClick = { prepState = p }, label = p.labelPtBr)
                    }
                }
                if (previewUnitCost != null && previewCents != null && previewQty != null) {
                    Text(
                        text = "${BrlCurrencyFormatter.formatCents(previewCents)} por ${formatNumber(previewQty)} ${unit.symbolPtBr} • ${BrlCurrencyFormatter.formatBrl(previewUnitCost)}/${unit.symbolPtBr}",
                        style = numeric.metricSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (initialPrice != null) {
                    GymSlutTextButton(onClick = onRemove, destructive = true) {
                        Text("Remover preço")
                    }
                }
            }
        },
        confirmButton = {
            GymSlutTextButton(onClick = { onSave(rawPrice, rawQty, unit, prepState) }) {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FoodEditorDialog(
    initialFood: FoodItemEntity?,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        variant: String,
        category: FoodCategory,
        rawReferenceQuantity: String,
        referenceUnit: FoodUnit,
        referencePrepState: FoodPrepState,
        rawKcal: String,
        rawProtein: String,
        rawCarbs: String,
        rawFat: String,
        rawGramsPerUnit: String,
        rawGramsPerMl: String,
        rawPreparedPerRawFactor: String,
        notes: String,
        purchaseUnit: FoodUnit?,
        purchasePrepState: FoodPrepState?
    ) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    var name by remember(initialFood) { mutableStateOf(initialFood?.name ?: "") }
    var variant by remember(initialFood) { mutableStateOf(initialFood?.variant ?: "") }
    var category by remember(initialFood) { mutableStateOf(initialFood?.category ?: FoodCategory.PROTEIN) }
    var refQty by remember(initialFood) {
        mutableStateOf(initialFood?.let { formatNumber(it.referenceQuantity) } ?: "100")
    }
    var refUnit by remember(initialFood) { mutableStateOf(initialFood?.referenceUnit ?: FoodUnit.GRAM) }
    var refPrep by remember(initialFood) { mutableStateOf(initialFood?.referencePrepState ?: FoodPrepState.RAW) }
    var kcal by remember(initialFood) { mutableStateOf(initialFood?.let { formatNumber(it.kcal) } ?: "") }
    var protein by remember(initialFood) { mutableStateOf(initialFood?.let { formatNumber(it.proteinGrams) } ?: "") }
    var carbs by remember(initialFood) { mutableStateOf(initialFood?.let { formatNumber(it.carbsGrams) } ?: "") }
    var fat by remember(initialFood) { mutableStateOf(initialFood?.let { formatNumber(it.fatGrams) } ?: "") }
    var gramsPerUnit by remember(initialFood) {
        mutableStateOf(initialFood?.gramsPerUnit?.let { formatNumber(it) } ?: "")
    }
    var gramsPerMl by remember(initialFood) {
        mutableStateOf(initialFood?.gramsPerMl?.let { formatNumber(it) } ?: "")
    }
    var prepFactor by remember(initialFood) {
        mutableStateOf(initialFood?.preparedPerRawFactor?.let { formatNumber(it) } ?: "")
    }
    var notes by remember(initialFood) { mutableStateOf(initialFood?.notes ?: "") }
    var hasCustomPurchaseForm by remember(initialFood) {
        mutableStateOf(initialFood?.purchaseUnit != null && initialFood.purchasePrepState != null)
    }
    var purchaseUnit by remember(initialFood) { mutableStateOf(initialFood?.purchaseUnit ?: FoodUnit.GRAM) }
    var purchasePrep by remember(initialFood) {
        mutableStateOf(initialFood?.purchasePrepState ?: FoodPrepState.RAW)
    }

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = if (initialFood == null) "Novo alimento" else "Editar alimento",
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                GymSlutTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome") },
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = variant,
                    onValueChange = { variant = it },
                    label = { Text("Variante / marca (opcional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Categoria", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    FoodCategory.entries.forEach { cat ->
                        GymSlutFilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = cat.labelPtBr
                        )
                    }
                }
                GymSlutTextField(
                    value = refQty,
                    onValueChange = { refQty = it },
                    label = { Text("Quantidade base") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    FoodUnit.entries.forEach { unit ->
                        GymSlutFilterChip(
                            selected = refUnit == unit,
                            onClick = { refUnit = unit },
                            label = unit.symbolPtBr
                        )
                    }
                    FoodPrepState.entries.forEach { prep ->
                        GymSlutFilterChip(
                            selected = refPrep == prep,
                            onClick = { refPrep = prep },
                            label = prep.labelPtBr
                        )
                    }
                }
                GymSlutTextField(
                    value = kcal,
                    onValueChange = { kcal = it },
                    label = { Text("Calorias (kcal)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = protein,
                    onValueChange = { protein = it },
                    label = { Text("Proteínas (g)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = carbs,
                    onValueChange = { carbs = it },
                    label = { Text("Carboidratos (g)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = fat,
                    onValueChange = { fat = it },
                    label = { Text("Gorduras (g)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = gramsPerUnit,
                    onValueChange = { gramsPerUnit = it },
                    label = { Text("Gramas por unidade (opcional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = gramsPerMl,
                    onValueChange = { gramsPerMl = it },
                    label = { Text("Densidade g/ml (opcional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = prepFactor,
                    onValueChange = { prepFactor = it },
                    label = { Text("Rendimento cru → preparado (opcional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Forma de compra (opcional)", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    GymSlutFilterChip(
                        selected = !hasCustomPurchaseForm,
                        onClick = { hasCustomPurchaseForm = false },
                        label = "Usar padrão aplicável"
                    )
                    GymSlutFilterChip(
                        selected = hasCustomPurchaseForm,
                        onClick = { hasCustomPurchaseForm = true },
                        label = "Configurar"
                    )
                }
                if (hasCustomPurchaseForm) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        FoodUnit.entries.forEach { unit ->
                            GymSlutFilterChip(
                                selected = purchaseUnit == unit,
                                onClick = { purchaseUnit = unit },
                                label = unit.symbolPtBr
                            )
                        }
                        FoodPrepState.entries.forEach { prep ->
                            GymSlutFilterChip(
                                selected = purchasePrep == prep,
                                onClick = { purchasePrep = prep },
                                label = prep.labelPtBr
                            )
                        }
                    }
                }
                GymSlutTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observações (opcional)") },
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            GymSlutTextButton(
                onClick = {
                    onSave(
                        name,
                        variant,
                        category,
                        refQty,
                        refUnit,
                        refPrep,
                        kcal,
                        protein,
                        carbs,
                        fat,
                        gramsPerUnit,
                        gramsPerMl,
                        prepFactor,
                        notes,
                        purchaseUnit.takeIf { hasCustomPurchaseForm },
                        purchasePrep.takeIf { hasCustomPurchaseForm }
                    )
                }
            ) {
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

/** Formats a persisted decimal without changing its precision on a later save. */
internal fun formatNumber(value: Double): String = BigDecimal.valueOf(value)
    .stripTrailingZeros()
    .toPlainString()
    .replace('.', ',')
