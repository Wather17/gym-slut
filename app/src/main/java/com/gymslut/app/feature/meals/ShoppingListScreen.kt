package com.gymslut.app.feature.meals

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.core.meals.ShoppingListItem
import com.gymslut.app.data.local.entity.FoodCategory
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.FoodPrepState
import com.gymslut.app.data.local.entity.FoodUnit
import com.gymslut.app.data.local.entity.ShoppingPriority
import com.gymslut.app.data.local.localization.FoodLocalization
import com.gymslut.app.data.local.localization.localizedLabel
import com.gymslut.app.data.local.localization.localizedSymbol
import java.util.Locale
import kotlin.math.round

@Composable
fun ShoppingListScreen(
    viewModel: ShoppingListViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ShoppingListScreenContent(
        state = state,
        onSelectPeriod = viewModel::selectPeriodWeeks,
        onPickerSearchChange = viewModel::updatePickerSearch,
        onPickerCategorySelect = viewModel::selectPickerCategory,
        onResetPickerFilters = viewModel::resetPickerFilters,
        onConsumeBanner = viewModel::consumeBannerMessage,
        onTogglePlannedChecked = viewModel::togglePlannedItemChecked,
        onTogglePriority = viewModel::togglePriority,
        onAddManualItem = viewModel::addManualItem,
        onToggleManualChecked = viewModel::toggleManualItemChecked,
        onRemoveManualItem = viewModel::removeManualItem,
        onStartNewTrip = viewModel::startNewShoppingTrip
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ShoppingListScreenContent(
    state: ShoppingListUiState,
    onSelectPeriod: (Int) -> Unit,
    onPickerSearchChange: (String) -> Unit,
    onPickerCategorySelect: (FoodCategory?) -> Unit,
    onResetPickerFilters: () -> Unit,
    onConsumeBanner: () -> Unit,
    onTogglePlannedChecked: (String, Boolean) -> Unit,
    onTogglePriority: (Long, ShoppingPriority) -> Unit,
    onAddManualItem: (FoodItemEntity, String, FoodUnit?, FoodPrepState?) -> Unit,
    onToggleManualChecked: (Long, Boolean) -> Unit,
    onRemoveManualItem: (Long) -> Unit,
    onStartNewTrip: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val locale = rememberAppLocale()
    val snackbarHostState = remember { SnackbarHostState() }
    var showManualPicker by remember { mutableStateOf(false) }

    val resolvedBanner = state.bannerMessage?.let { resolveMealMessage(it) }
    LaunchedEffect(state.bannerMessage) {
        resolvedBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onConsumeBanner()
        }
    }

    val isCompletelyEmpty = state.listResult.essentialItems.isEmpty() &&
        state.listResult.optionalPlannedItems.isEmpty() &&
        state.listResult.manualOptionalItems.isEmpty()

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
            item {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text(
                        text = state.activePlanName
                            ?.let { stringResource(R.string.meals_shopping_active_plan, it) }
                            ?: stringResource(R.string.meals_shopping_no_active_plan),
                        style = MaterialTheme.typography.labelLarge,
                        color = GymSlutTheme.colors.primary
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        listOf(1, 2, 4).forEach { weeks ->
                            GymSlutFilterChip(
                                selected = state.periodWeeks == weeks,
                                onClick = { onSelectPeriod(weeks) },
                                label = pluralStringResource(R.plurals.meals_shopping_period_weeks, weeks, weeks)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        GymSlutSecondaryButton(
                            onClick = {
                                onResetPickerFilters()
                                showManualPicker = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("shopping_add_manual_button")
                        ) {
                            Text(
                                text = stringResource(R.string.meals_shopping_add_manual),
                                textAlign = TextAlign.Center
                            )
                        }
                        GymSlutSecondaryButton(
                            onClick = onStartNewTrip,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("shopping_new_trip_button")
                        ) {
                            Text(
                                text = stringResource(R.string.meals_shopping_new_trip),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            if (isCompletelyEmpty) {
                item(key = "shopping_empty_state") {
                    GymSlutEmptyState(
                        title = stringResource(R.string.meals_shopping_empty_title),
                        description = stringResource(R.string.meals_shopping_empty_description)
                    )
                }
            } else {
                if (!state.listResult.hasPlannedFrequencies) {
                    item {
                        GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(R.string.meals_shopping_no_frequencies),
                                style = MaterialTheme.typography.bodyMedium,
                                color = GymSlutTheme.colors.onSurfaceVariant,
                                modifier = Modifier.padding(spacing.lg)
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = stringResource(R.string.meals_shopping_essentials_header, state.listResult.essentialItems.size),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                items(state.listResult.essentialItems, key = { it.entryKey }) { item ->
                    ShoppingPlannedRow(
                        item = item,
                        onCheckedChange = { onTogglePlannedChecked(item.entryKey, it) },
                        onTogglePriority = { onTogglePriority(item.food.id, item.priority) }
                    )
                }

                item {
                    val totalOpt = state.listResult.optionalPlannedItems.size + state.listResult.manualOptionalItems.size
                    Text(
                        text = stringResource(R.string.meals_shopping_optionals_header, totalOpt),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                items(state.listResult.optionalPlannedItems, key = { it.entryKey }) { item ->
                    ShoppingPlannedRow(
                        item = item,
                        onCheckedChange = { onTogglePlannedChecked(item.entryKey, it) },
                        onTogglePriority = { onTogglePriority(item.food.id, item.priority) }
                    )
                }
            }
            items(state.listResult.manualOptionalItems, key = { "manual_${it.manualItem.id}" }) { entry ->
                GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        Checkbox(
                            checked = entry.manualItem.checked,
                            onCheckedChange = { onToggleManualChecked(entry.manualItem.id, it) }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(FoodLocalization.localizedName(entry.food, locale), style = MaterialTheme.typography.titleSmall)
                                GymSlutStatusBadge(text = stringResource(R.string.meals_shopping_badge_manual))
                            }
                            entry.manualItem.quantity?.let { qty ->
                                val unitLabel = entry.manualItem.unit?.localizedSymbol(locale) ?: ""
                                val prepLabel = entry.manualItem.prepState?.localizedLabel(locale)?.let { " ($it)" } ?: ""
                                Text(
                                    text = "${formatShopNum(qty)} $unitLabel$prepLabel",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GymSlutTheme.colors.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { onRemoveManualItem(entry.manualItem.id) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.meals_shopping_remove_manual_cd))
                        }
                    }
                }
            }
        }
    }

    if (showManualPicker) {
        var pickedFood by remember { mutableStateOf<FoodItemEntity?>(null) }
        var manualQty by remember { mutableStateOf("") }
        var manualUnit by remember { mutableStateOf<FoodUnit?>(null) }
        var manualPrep by remember { mutableStateOf<FoodPrepState?>(null) }

        GymSlutDialog(
            onDismissRequest = { showManualPicker = false },
            title = if (pickedFood == null) {
                stringResource(R.string.meals_shopping_add_manual_title)
            } else {
                FoodLocalization.localizedName(pickedFood!!, locale)
            },
            text = {
                if (pickedFood == null) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        GymSlutTextField(
                            value = state.pickerSearch,
                            onValueChange = onPickerSearchChange,
                            placeholder = { Text(stringResource(R.string.meals_search_food_placeholder)) },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            item {
                                GymSlutFilterChip(
                                    selected = state.pickerCategory == null,
                                    onClick = { onPickerCategorySelect(null) },
                                    label = stringResource(R.string.meals_filter_all_categories)
                                )
                            }
                            items(FoodCategory.entries) { cat ->
                                GymSlutFilterChip(
                                    selected = state.pickerCategory == cat,
                                    onClick = { onPickerCategorySelect(if (state.pickerCategory == cat) null else cat) },
                                    label = cat.localizedLabel(locale)
                                )
                            }
                        }
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                        ) {
                            items(state.catalogFoods, key = { it.id }) { food ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            pickedFood = food
                                            manualUnit = food.referenceUnit
                                            manualPrep = food.referencePrepState
                                        }
                                        .padding(vertical = spacing.sm),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(FoodLocalization.localizedName(food, locale), style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        food.category.localizedLabel(locale),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GymSlutTheme.colors.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        GymSlutTextField(
                            value = manualQty,
                            onValueChange = { manualQty = it },
                            label = { Text(stringResource(R.string.meals_field_quantity_optional)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            FoodUnit.entries.forEach { u ->
                                GymSlutFilterChip(selected = manualUnit == u, onClick = { manualUnit = u }, label = u.localizedSymbol(locale))
                            }
                            FoodPrepState.entries.forEach { p ->
                                GymSlutFilterChip(selected = manualPrep == p, onClick = { manualPrep = p }, label = p.localizedLabel(locale))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (pickedFood != null) {
                    GymSlutTextButton(
                        onClick = {
                            onAddManualItem(pickedFood!!, manualQty, manualUnit, manualPrep)
                            showManualPicker = false
                        }
                    ) {
                        Text(stringResource(R.string.action_add))
                    }
                }
            },
            dismissButton = {
                GymSlutTextButton(onClick = { showManualPicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun ShoppingPlannedRow(
    item: ShoppingListItem,
    onCheckedChange: (Boolean) -> Unit,
    onTogglePriority: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val locale = rememberAppLocale()
    val qtyText = item.portions.joinToString(" + ") { portion ->
        "${formatShopNum(portion.quantity)} ${portion.unit.localizedSymbol(locale)} (${portion.prepState.localizedLabel(locale)})"
    }

    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            Checkbox(checked = item.checked, onCheckedChange = onCheckedChange)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Text(
                    text = FoodLocalization.localizedDisplayLabel(item.food, locale),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = qtyText,
                    style = numeric.metricSmall,
                    color = GymSlutTheme.colors.onSurface
                )
                if (item.hasPendingConversion) {
                    Text(
                        text = stringResource(R.string.meals_shopping_pending_conversion),
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.error
                    )
                }
            }
            GymSlutTextButton(onClick = onTogglePriority) {
                Text(
                    stringResource(
                        if (item.priority == ShoppingPriority.ESSENTIAL) {
                            R.string.meals_shopping_move_optional
                        } else {
                            R.string.meals_shopping_make_essential
                        }
                    )
                )
            }
        }
    }
}

private fun formatShopNum(value: Double): String {
    val rounded = round(value * 10.0) / 10.0
    return if (rounded % 1.0 == 0.0) {
        rounded.toLong().toString()
    } else {
        String.format(Locale.forLanguageTag("pt-BR"), "%.1f", rounded)
    }
}
