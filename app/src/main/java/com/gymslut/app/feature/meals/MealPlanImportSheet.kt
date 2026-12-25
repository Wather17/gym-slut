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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.localization.FoodLocalization
import com.gymslut.app.data.local.localization.localizedLabel
import com.gymslut.app.data.local.localization.localizedSymbol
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
    return foods.filter { food -> food.matchesSearchQuery(normalizedQuery) }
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
    val locale = rememberAppLocale()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var rawJsonText by remember { mutableStateOf("") }
    var fileReadError by remember { mutableStateOf<String?>(null) }
    var pickingItemKey by remember { mutableStateOf<String?>(null) }
    var pickerSearch by remember { mutableStateOf("") }
    val fileTooLargeError = stringResource(R.string.meals_import_file_too_large)
    val fileReadErrorMsg = stringResource(R.string.meals_import_file_read_error)
    val fileOpenErrorMsg = stringResource(R.string.meals_import_file_open_error)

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
                                    throw IllegalArgumentException(fileTooLargeError)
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
                        fileReadError = fileReadErrorMsg
                    }
                }.onFailure { err ->
                    fileReadError = (err as? IllegalArgumentException)?.message ?: fileOpenErrorMsg
                }
            }
        }
    }

    val resolvedImportError = importError?.let { resolveMealMessage(it) }

    if (importPreview == null) {
        GymSlutDialog(
            onDismissRequest = onDismiss,
            title = stringResource(R.string.meals_import_dialog_title),
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    Text(
                        text = stringResource(R.string.meals_import_dialog_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                    GymSlutSecondaryButton(
                        onClick = {
                            openDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                        Spacer(modifier = Modifier.width(spacing.xs))
                        Text(stringResource(R.string.meals_import_open_file))
                    }
                    GymSlutTextField(
                        value = rawJsonText,
                        onValueChange = {
                            rawJsonText = it
                            fileReadError = null
                        },
                        label = { Text(stringResource(R.string.meals_import_json_label)) },
                        singleLine = false,
                        maxLines = 8,
                        errorText = fileReadError ?: resolvedImportError,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                GymSlutPrimaryButton(onClick = { onAnalyzeJson(rawJsonText) }) {
                    Text(stringResource(R.string.meals_import_analyze))
                }
            },
            dismissButton = {
                GymSlutTextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel), color = GymSlutTheme.colors.onSurfaceVariant)
                }
            }
        )
    } else {
        GymSlutDialog(
            onDismissRequest = onDismiss,
            title = stringResource(R.string.meals_import_preview_title),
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
                        label = { Text(stringResource(R.string.meals_field_plan_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        if (importPreview.unresolvedCount > 0) {
                            GymSlutStatusBadge(
                                text = pluralStringResource(
                                    R.plurals.meals_import_badge_pending,
                                    importPreview.unresolvedCount,
                                    importPreview.unresolvedCount
                                ),
                                containerColor = GymSlutTheme.colors.errorContainer,
                                contentColor = GymSlutTheme.colors.onErrorContainer,
                                borderColor = GymSlutTheme.colors.error
                            )
                        }
                        if (importPreview.newFoodCount > 0) {
                            GymSlutStatusBadge(
                                text = pluralStringResource(
                                    R.plurals.meals_import_badge_new_foods,
                                    importPreview.newFoodCount,
                                    importPreview.newFoodCount
                                )
                            )
                        }
                        if (importPreview.matchedLocalCount > 0) {
                            GymSlutStatusBadge(
                                text = pluralStringResource(
                                    R.plurals.meals_import_badge_linked,
                                    importPreview.matchedLocalCount,
                                    importPreview.matchedLocalCount
                                )
                            )
                        }
                    }

                    if (importPreview.unresolvedCount == 0 && importPreview.hasEmptyOption) {
                        Text(
                            text = stringResource(R.string.meals_import_empty_option_error),
                            style = MaterialTheme.typography.bodySmall,
                            color = GymSlutTheme.colors.error
                        )
                    }

                    resolvedImportError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = GymSlutTheme.colors.error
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
                                    text = "${meal.label} (${meal.mealType.localizedLabel(locale)})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                meal.options.forEach { option ->
                                    HorizontalDivider(
                                        thickness = spacing.hairline,
                                        color = GymSlutTheme.colors.outlineVariant
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.meals_import_option_line,
                                            option.name,
                                            option.occurrencesPerWeek
                                        ),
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
                            text = stringResource(R.string.meals_import_activate_on_import),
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
                    Text(
                        stringResource(
                            if (isImporting) R.string.meals_import_confirm_loading
                            else R.string.meals_import_confirm_button
                        )
                    )
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    GymSlutTextButton(onClick = onBackToInput, enabled = !isImporting) {
                        Text(stringResource(R.string.meals_action_back), color = GymSlutTheme.colors.onSurfaceVariant)
                    }
                    GymSlutTextButton(onClick = onDismiss, enabled = !isImporting) {
                        Text(stringResource(R.string.action_cancel), color = GymSlutTheme.colors.onSurfaceVariant)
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
            title = stringResource(R.string.meals_import_link_dialog_title),
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    if (suggestedCandidates.isNotEmpty()) {
                        Text(
                            text = stringResource(
                                R.string.meals_import_ambiguous_candidates,
                                targetItem?.sourceFoodName.orEmpty()
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = GymSlutTheme.colors.onSurfaceVariant
                        )
                    }
                    GymSlutTextField(
                        value = pickerSearch,
                        onValueChange = { pickerSearch = it },
                        label = { Text(stringResource(R.string.meals_import_search_catalog_label)) },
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
                                        text = FoodLocalization.localizedDisplayLabel(food, locale),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.meals_import_local_food_meta,
                                            food.category.localizedLabel(locale),
                                            food.kcal.toInt(),
                                            formatImportQty(food.referenceQuantity),
                                            food.referenceUnit.localizedSymbol(locale)
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GymSlutTheme.colors.onSurfaceVariant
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
                    Text(stringResource(R.string.action_close), color = GymSlutTheme.colors.onSurfaceVariant)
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
    val locale = rememberAppLocale()
    val sourceLabel = if (item.sourceFoodVariant.isNullOrBlank()) {
        item.sourceFoodName
    } else {
        "${item.sourceFoodName} (${item.sourceFoodVariant})"
    }
    val portionLabel = "${formatImportQty(item.quantity)}${item.unit.localizedSymbol(locale)} (${item.prepState.localizedLabel(locale)})"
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
                val localLabel = FoodLocalization.localizedDisplayLabel(action.food, locale)
                Text(
                    text = stringResource(R.string.meals_import_linked_local, localLabel),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.primary
                )
            }
            is MealPlanImportItemAction.CreateNewFood -> {
                Text(
                    text = stringResource(
                        R.string.meals_import_new_food_to_create,
                        action.foodDto.name,
                        action.foodDto.category.localizedLabel(locale),
                        action.foodDto.kcal.toInt()
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.secondary
                )
            }
            MealPlanImportItemAction.PendingResolution -> {
                val msg = when (item.resolution) {
                    is FoodCatalogMatcher.FoodResolution.Ambiguous ->
                        pluralStringResource(
                            R.plurals.meals_import_ambiguous_variants,
                            item.resolution.candidates.size,
                            item.resolution.candidates.size
                        )
                    else -> stringResource(R.string.meals_import_missing_food)
                }
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.error
                )
            }
            MealPlanImportItemAction.IgnoreItem -> {
                Text(
                    text = stringResource(R.string.meals_import_item_ignored),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            verticalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            GymSlutTextButton(onClick = onOpenPicker) {
                Text(stringResource(R.string.meals_import_action_link))
            }
            if (embeddedFood != null && item.action !is MealPlanImportItemAction.CreateNewFood) {
                GymSlutTextButton(onClick = { onCreateNewFood(embeddedFood) }) {
                    Text(stringResource(R.string.meals_import_action_create_new))
                }
            }
            if (item.action !is MealPlanImportItemAction.IgnoreItem) {
                GymSlutTextButton(onClick = onIgnore) {
                    Text(stringResource(R.string.meals_import_action_ignore), color = GymSlutTheme.colors.onSurfaceVariant)
                }
            }
        }
    }
}

private fun formatImportQty(value: Double): String {
    val asLong = value.toLong()
    return if (value == asLong.toDouble()) asLong.toString() else "%.1f".format(value)
}
