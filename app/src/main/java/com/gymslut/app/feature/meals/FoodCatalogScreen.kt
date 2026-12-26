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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutFab
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.locale.rememberAppLocale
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
import com.gymslut.app.data.local.localization.FoodLocalization
import com.gymslut.app.data.local.localization.localizedLabel
import com.gymslut.app.data.local.localization.localizedSymbol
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
    val locale = rememberAppLocale()
    val snackbarHostState = remember { SnackbarHostState() }
    var inspectingFood by remember { mutableStateOf<FoodItemEntity?>(null) }
    var editingFood by remember { mutableStateOf<FoodItemEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var pendingDeleteFood by remember { mutableStateOf<FoodItemEntity?>(null) }
    var editingPriceFood by remember { mutableStateOf<FoodItemEntity?>(null) }

    val resolvedBanner = state.bannerMessage?.let { resolveMealMessage(it) }
    LaunchedEffect(state.bannerMessage) {
        resolvedBanner?.let { msg ->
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
                Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.meals_food_fab_add_cd))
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
                placeholder = { Text(stringResource(R.string.meals_food_search_placeholder)) },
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
                        label = stringResource(R.string.meals_filter_all_categories)
                    )
                }
                items(FoodCategory.entries) { category ->
                    GymSlutFilterChip(
                        selected = state.selectedCategory == category,
                        onClick = {
                            onSelectCategory(if (state.selectedCategory == category) null else category)
                        },
                        label = category.localizedLabel(locale)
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
                            tint = GymSlutTheme.colors.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(
                                if (state.allFoods.isEmpty()) R.string.meals_food_empty_catalog
                                else R.string.meals_food_empty_filter
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = GymSlutTheme.colors.onSurfaceVariant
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
        val label = FoodLocalization.localizedDisplayLabel(food, locale)
        GymSlutConfirmDialog(
            onDismissRequest = { pendingDeleteFood = null },
            title = stringResource(R.string.meals_food_delete_title),
            message = stringResource(R.string.meals_food_delete_message, label),
            confirmLabel = stringResource(R.string.action_delete),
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
    val locale = rememberAppLocale()
    val title = localizedFoodTitleDash(food, locale)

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
                GymSlutStatusBadge(text = food.category.localizedLabel(locale))
            }

            Text(
                text = stringResource(
                    R.string.meals_food_base_info,
                    MealDisplayFormatters.formatNumber(food.referenceQuantity, locale),
                    food.referenceUnit.localizedSymbol(locale),
                    food.referencePrepState.localizedLabel(locale)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = GymSlutTheme.colors.onSurfaceVariant
            )

            Text(
                text = stringResource(
                    R.string.meals_macros_line,
                    MealDisplayFormatters.formatNumber(food.kcal, locale),
                    MealDisplayFormatters.formatNumber(food.proteinGrams, locale),
                    MealDisplayFormatters.formatNumber(food.carbsGrams, locale),
                    MealDisplayFormatters.formatNumber(food.fatGrams, locale)
                ),
                style = numeric.metricMedium,
                color = GymSlutTheme.colors.onSurface
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                food.gramsPerUnit?.let { gUnit ->
                    GymSlutStatusBadge(text = stringResource(R.string.meals_food_badge_g_per_unit, MealDisplayFormatters.formatNumber(gUnit, locale)))
                }
                food.gramsPerMl?.let { gMl ->
                    GymSlutStatusBadge(text = stringResource(R.string.meals_food_badge_g_per_ml, MealDisplayFormatters.formatNumber(gMl, locale)))
                }
                food.preparedPerRawFactor?.let { factor ->
                    GymSlutStatusBadge(text = stringResource(R.string.meals_food_badge_yield, MealDisplayFormatters.formatNumber(factor, locale)))
                }
            }

            if (price != null) {
                val unitCost = FoodUnitCostCalculator.unitCostBrl(price)
                val pkgUnitSymbol = price.packageUnit.localizedSymbol(locale)
                Text(
                    text = stringResource(
                        R.string.meals_food_price_line,
                        BrlCurrencyFormatter.formatCents(price.priceCents),
                        MealDisplayFormatters.formatNumber(price.packageQuantity, locale),
                        pkgUnitSymbol,
                        BrlCurrencyFormatter.formatBrl(unitCost),
                        pkgUnitSymbol
                    ),
                    style = numeric.metricSmall,
                    color = GymSlutTheme.colors.primary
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
    val locale = rememberAppLocale()
    var simQuantity by remember(food.id) { mutableStateOf(formatNumber(food.referenceQuantity)) }
    var simUnit by remember(food.id) { mutableStateOf(food.referenceUnit) }
    var simPrepState by remember(food.id) { mutableStateOf(food.referencePrepState) }

    val parsedQty = FoodCatalogViewModel.parseDecimal(simQuantity)?.takeIf { it >= 0.0 }
    val nutritionResult = parsedQty?.let { qty ->
        FoodNutritionCalculator.calculateForPortion(food, qty, simUnit, simPrepState)
    }

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = FoodLocalization.localizedDisplayLabel(food, locale),
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                Text(
                    text = stringResource(
                        R.string.meals_food_detail_meta,
                        food.category.localizedLabel(locale),
                        MealDisplayFormatters.formatNumber(food.referenceQuantity, locale),
                        food.referenceUnit.localizedSymbol(locale),
                        food.referencePrepState.localizedLabel(locale)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
                val localizedNotes = FoodLocalization.localizedNotes(food, locale)
                if (localizedNotes.isNotBlank()) {
                    Text(
                        text = localizedNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                }

                Text(
                    text = stringResource(R.string.meals_food_simulate_portion),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                GymSlutTextField(
                    value = simQuantity,
                    onValueChange = { simQuantity = it },
                    label = { Text(stringResource(R.string.meals_field_quantity)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    FoodUnit.entries.forEach { unit ->
                        GymSlutFilterChip(
                            selected = simUnit == unit,
                            onClick = { simUnit = unit },
                            label = unit.localizedSymbol(locale)
                        )
                    }
                    FoodPrepState.entries.forEach { prep ->
                        GymSlutFilterChip(
                            selected = simPrepState == prep,
                            onClick = { simPrepState = prep },
                            label = prep.localizedLabel(locale)
                        )
                    }
                }

                when (nutritionResult) {
                    null -> Text(
                        text = stringResource(R.string.meals_food_invalid_qty),
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.error
                    )
                    is FoodNutritionResult.Unavailable -> {
                        val missing = nutritionResult.missingFactors.map { it.localizedLabel() }.joinToString(", ")
                        Text(
                            text = stringResource(R.string.meals_conversion_unavailable_missing_dot, missing),
                            style = MaterialTheme.typography.bodySmall,
                            color = GymSlutTheme.colors.error
                        )
                    }
                    is FoodNutritionResult.Success -> {
                        val s = nutritionResult.summary
                        Text(
                            text = stringResource(
                                R.string.meals_macros_compact,
                                MealDisplayFormatters.formatNumber(s.kcal, locale),
                                MealDisplayFormatters.formatNumber(s.proteinGrams, locale),
                                MealDisplayFormatters.formatNumber(s.carbsGrams, locale),
                                MealDisplayFormatters.formatNumber(s.fatGrams, locale)
                            ),
                            style = numeric.metricMedium,
                            color = GymSlutTheme.colors.primary
                        )
                    }
                }

                val portionCost = parsedQty?.let { qty ->
                    FoodUnitCostCalculator.calculatePortionCost(food, price, qty, simUnit, simPrepState)
                }
                when (portionCost) {
                    is PortionCostResult.Calculated -> Text(
                        text = stringResource(R.string.meals_food_portion_cost, BrlCurrencyFormatter.formatBrl(portionCost.costBrl)),
                        style = numeric.metricSmall,
                        color = GymSlutTheme.colors.primary
                    )
                    PortionCostResult.MissingPrice -> Text(
                        text = stringResource(R.string.meals_food_missing_price),
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                    is PortionCostResult.ConversionUnavailable -> {
                        val missing = portionCost.missingFactors.map { it.localizedLabel() }.joinToString()
                        Text(
                            text = stringResource(R.string.meals_food_cost_unavailable, missing),
                            style = MaterialTheme.typography.bodySmall,
                            color = GymSlutTheme.colors.error
                        )
                    }
                    null -> Unit
                }

                GymSlutTextButton(onClick = onEditPrice) {
                    Text(
                        stringResource(
                            if (price == null) R.string.meals_food_price_add
                            else R.string.meals_food_price_update
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    GymSlutTextButton(onClick = onEdit) {
                        Icon(Icons.Outlined.Edit, contentDescription = null)
                        Text(" " + stringResource(R.string.action_edit))
                    }
                    GymSlutTextButton(onClick = onRequestDelete, destructive = true) {
                        Icon(Icons.Outlined.Delete, contentDescription = null)
                        Text(" " + stringResource(R.string.action_delete))
                    }
                }
            }
        },
        confirmButton = {
            GymSlutTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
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
    val locale = rememberAppLocale()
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
        title = stringResource(R.string.meals_food_price_dialog_title, FoodLocalization.localizedName(food, locale)),
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                val resolvedError = errorMessage?.takeIf { it.isNotBlank() }?.let { resolveMealMessage(it) }
                if (!resolvedError.isNullOrBlank()) {
                    Text(
                        text = resolvedError,
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.error
                    )
                }
                GymSlutTextField(
                    value = rawPrice,
                    onValueChange = { rawPrice = it },
                    label = { Text(stringResource(R.string.meals_food_price_paid_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = rawQty,
                    onValueChange = { rawQty = it },
                    label = { Text(stringResource(R.string.meals_food_price_package_qty_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    FoodUnit.entries.forEach { u ->
                        GymSlutFilterChip(selected = unit == u, onClick = { unit = u }, label = u.localizedSymbol(locale))
                    }
                    FoodPrepState.entries.forEach { p ->
                        GymSlutFilterChip(selected = prepState == p, onClick = { prepState = p }, label = p.localizedLabel(locale))
                    }
                }
                if (previewUnitCost != null && previewCents != null && previewQty != null) {
                    val unitSymbol = unit.localizedSymbol(locale)
                    Text(
                        text = stringResource(
                            R.string.meals_food_price_preview,
                            BrlCurrencyFormatter.formatCents(previewCents),
                            MealDisplayFormatters.formatNumber(previewQty, locale),
                            unitSymbol,
                            BrlCurrencyFormatter.formatBrl(previewUnitCost),
                            unitSymbol
                        ),
                        style = numeric.metricSmall,
                        color = GymSlutTheme.colors.primary
                    )
                }
                if (initialPrice != null) {
                    GymSlutTextButton(onClick = onRemove, destructive = true) {
                        Text(stringResource(R.string.meals_food_price_remove))
                    }
                }
            }
        },
        confirmButton = {
            GymSlutTextButton(onClick = { onSave(rawPrice, rawQty, unit, prepState) }) {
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
    val locale = rememberAppLocale()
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
        title = stringResource(
            if (initialFood == null) R.string.meals_food_new_title else R.string.meals_food_edit_title
        ),
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                val resolvedError = errorMessage?.takeIf { it.isNotBlank() }?.let { resolveMealMessage(it) }
                if (!resolvedError.isNullOrBlank()) {
                    Text(
                        text = resolvedError,
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.error
                    )
                }
                GymSlutTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.label_name)) },
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = variant,
                    onValueChange = { variant = it },
                    label = { Text(stringResource(R.string.meals_food_field_variant)) },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(stringResource(R.string.label_category), style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    FoodCategory.entries.forEach { cat ->
                        GymSlutFilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = cat.localizedLabel(locale)
                        )
                    }
                }
                GymSlutTextField(
                    value = refQty,
                    onValueChange = { refQty = it },
                    label = { Text(stringResource(R.string.meals_food_field_base_qty)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    FoodUnit.entries.forEach { unit ->
                        GymSlutFilterChip(
                            selected = refUnit == unit,
                            onClick = { refUnit = unit },
                            label = unit.localizedSymbol(locale)
                        )
                    }
                    FoodPrepState.entries.forEach { prep ->
                        GymSlutFilterChip(
                            selected = refPrep == prep,
                            onClick = { refPrep = prep },
                            label = prep.localizedLabel(locale)
                        )
                    }
                }
                GymSlutTextField(
                    value = kcal,
                    onValueChange = { kcal = it },
                    label = { Text(stringResource(R.string.meals_food_field_kcal)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = protein,
                    onValueChange = { protein = it },
                    label = { Text(stringResource(R.string.meals_food_field_protein)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = carbs,
                    onValueChange = { carbs = it },
                    label = { Text(stringResource(R.string.meals_food_field_carbs)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = fat,
                    onValueChange = { fat = it },
                    label = { Text(stringResource(R.string.meals_food_field_fat)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = gramsPerUnit,
                    onValueChange = { gramsPerUnit = it },
                    label = { Text(stringResource(R.string.meals_food_field_g_per_unit)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = gramsPerMl,
                    onValueChange = { gramsPerMl = it },
                    label = { Text(stringResource(R.string.meals_food_field_g_per_ml)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = prepFactor,
                    onValueChange = { prepFactor = it },
                    label = { Text(stringResource(R.string.meals_food_field_yield)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(stringResource(R.string.meals_food_purchase_form_label), style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    GymSlutFilterChip(
                        selected = !hasCustomPurchaseForm,
                        onClick = { hasCustomPurchaseForm = false },
                        label = stringResource(R.string.meals_food_purchase_default)
                    )
                    GymSlutFilterChip(
                        selected = hasCustomPurchaseForm,
                        onClick = { hasCustomPurchaseForm = true },
                        label = stringResource(R.string.meals_food_purchase_custom)
                    )
                }
                if (hasCustomPurchaseForm) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        FoodUnit.entries.forEach { unit ->
                            GymSlutFilterChip(
                                selected = purchaseUnit == unit,
                                onClick = { purchaseUnit = unit },
                                label = unit.localizedSymbol(locale)
                            )
                        }
                        FoodPrepState.entries.forEach { prep ->
                            GymSlutFilterChip(
                                selected = purchasePrep == prep,
                                onClick = { purchasePrep = prep },
                                label = prep.localizedLabel(locale)
                            )
                        }
                    }
                }
                GymSlutTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.meals_field_notes_optional)) },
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

/** Formats a persisted decimal without changing its precision on a later save. */
internal fun formatNumber(value: Double): String = BigDecimal.valueOf(value)
    .stripTrailingZeros()
    .toPlainString()
    .replace('.', ',')
