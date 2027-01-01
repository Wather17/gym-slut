package com.gymslut.app.feature.meals

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import java.io.IOException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.core.meals.BrlCurrencyFormatter
import com.gymslut.app.core.meals.FoodNutritionResult
import com.gymslut.app.core.meals.NutritionTargetCalculator
import com.gymslut.app.data.local.entity.ActivityLevel
import com.gymslut.app.data.local.entity.BiologicalSex
import com.gymslut.app.data.local.entity.MetabolicProfileEntity
import com.gymslut.app.data.local.entity.NutritionGoal
import com.gymslut.app.core.time.WeekdayLabels
import com.gymslut.app.data.local.entity.MealOptionEntity
import com.gymslut.app.data.local.entity.MealSlotEntity
import com.gymslut.app.data.local.entity.MealType
import com.gymslut.app.data.local.localization.FoodLocalization
import com.gymslut.app.data.local.localization.localizedLabel
import com.gymslut.app.data.local.localization.localizedSymbol
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun MealPlanDetailScreen(
    onEditOption: (slotId: Long, optionId: Long?) -> Unit,
    viewModel: MealPlanDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MealPlanDetailScreenContent(
        state = state,
        onEditOption = onEditOption,
        onConsumeBanner = viewModel::consumeBannerMessage,
        onAddSlot = viewModel::addSlot,
        onDeleteSlot = viewModel::deleteSlot,
        onAdjustOccurrences = viewModel::adjustOccurrences,
        onSwapOccurrence = viewModel::swapOccurrence,
        onDuplicateOption = viewModel::duplicateOption,
        onDeleteOption = viewModel::deleteOption,
        onSelectDay = viewModel::selectDay,
        onAssignOptionToDay = viewModel::assignOptionToDay,
        onDistributeWeek = viewModel::distributeWeek,
        onSaveNutritionTargets = viewModel::saveNutritionTargets,
        onSaveMetabolicProfile = viewModel::saveMetabolicProfile,
        onRequestExportJson = viewModel::exportPlanJson,
        onConsumePendingExportJson = viewModel::consumePendingExportJson,
        onClearPendingExportJson = viewModel::clearPendingExportJson,
        onNotifyJsonCopied = viewModel::notifyJsonCopied,
        onNotifyJsonSaved = viewModel::notifyJsonSaved,
        onNotifyJsonSaveFailed = viewModel::notifyJsonSaveFailed
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MealPlanDetailScreenContent(
    state: MealPlanDetailUiState,
    onEditOption: (slotId: Long, optionId: Long?) -> Unit,
    onConsumeBanner: () -> Unit,
    onAddSlot: (MealType, String) -> Unit,
    onDeleteSlot: (Long) -> Unit,
    onAdjustOccurrences: (MealOptionEntity, Int) -> Unit,
    onSwapOccurrence: (Long, Long) -> Unit,
    onDuplicateOption: (Long, Long) -> Unit,
    onDeleteOption: (Long) -> Unit,
    onSelectDay: (Int) -> Unit = {},
    onAssignOptionToDay: (Long, Long?) -> Unit = { _, _ -> },
    onDistributeWeek: (Long) -> Unit = {},
    onSaveNutritionTargets: (Double?, Double?, Double?, Double?) -> Unit = { _, _, _, _ -> },
    onSaveMetabolicProfile: (MetabolicProfileEntity) -> Unit = {},
    onRequestExportJson: ((String, String) -> Unit) -> Unit = {},
    onConsumePendingExportJson: () -> String? = { null },
    onClearPendingExportJson: () -> Unit = {},
    onNotifyJsonCopied: () -> Unit = {},
    onNotifyJsonSaved: () -> Unit = {},
    onNotifyJsonSaveFailed: (String?) -> Unit = {}
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val locale = rememberAppLocale()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showAddSlotDialog by remember { mutableStateOf(false) }
    var pendingDeleteSlot by remember { mutableStateOf<MealSlotEntity?>(null) }
    var pendingDeleteOption by remember { mutableStateOf<MealOptionEntity?>(null) }
    var swapSource by remember { mutableStateOf<Pair<MealSlotDetailUi, MealOptionEntity>?>(null) }
    var duplicateSource by remember { mutableStateOf<MealOptionEntity?>(null) }
    var showingMenu by remember { mutableStateOf(false) }
    var showTargetsDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    val exportContentUnavailableMsg = stringResource(R.string.meals_detail_export_content_unavailable)
    val exportOpenFailedMsg = stringResource(R.string.meals_detail_export_open_failed)
    val exportClipboardLabel = stringResource(R.string.meals_export_clipboard_label)

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = onConsumePendingExportJson()
        if (uri == null) {
            onClearPendingExportJson()
            return@rememberLauncherForActivityResult
        }
        if (json == null) {
            onNotifyJsonSaveFailed(exportContentUnavailableMsg)
            return@rememberLauncherForActivityResult
        }
        coroutineScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val output = context.contentResolver.openOutputStream(uri)
                        ?: throw IOException(exportOpenFailedMsg)
                    output.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }
                onNotifyJsonSaved()
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (error: Exception) {
                onNotifyJsonSaveFailed(error.message)
            }
        }
    }

    val resolvedBanner = state.bannerMessage?.let { resolveMealMessage(it) }
    LaunchedEffect(state.bannerMessage) {
        resolvedBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onConsumeBanner()
        }
    }

    val plan = state.plan
    if (plan == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.meals_detail_loading), color = GymSlutTheme.colors.onSurfaceVariant)
        }
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
            contentPadding = PaddingValues(vertical = spacing.md)
        ) {
            item {
                GymSlutCard(modifier = Modifier.fillMaxWidth()) {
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
                                text = plan.name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { showExportDialog = true }) {
                                Icon(Icons.Outlined.FileDownload, contentDescription = stringResource(R.string.meals_detail_export_json_cd))
                            }
                            if (plan.isActive) {
                                GymSlutStatusBadge(text = stringResource(R.string.meals_badge_active))
                            }
                        }
                        state.planWeeklyAverage?.let { avg ->
                            val suffix = if (avg.isComplete) "" else stringResource(R.string.meals_detail_partial_suffix)
                            val macros = stringResource(
                                R.string.meals_macros_compact,
                                formatMealDisplayNum(avg.dailyAverageSummary.kcal, locale),
                                formatMealDisplayNum(avg.dailyAverageSummary.proteinGrams, locale),
                                formatMealDisplayNum(avg.dailyAverageSummary.carbsGrams, locale),
                                formatMealDisplayNum(avg.dailyAverageSummary.fatGrams, locale)
                            )
                            Text(
                                text = stringResource(R.string.meals_detail_weekly_avg, suffix, macros),
                                style = numeric.metricSmall,
                                color = if (avg.isComplete) GymSlutTheme.colors.primary else GymSlutTheme.colors.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            GymSlutFilterChip(
                                selected = showingMenu,
                                onClick = { showingMenu = true },
                                label = stringResource(R.string.meals_detail_view_menu)
                            )
                            GymSlutFilterChip(
                                selected = !showingMenu,
                                onClick = { showingMenu = false },
                                label = stringResource(R.string.meals_detail_view_meals)
                            )
                        }
                    }
                }
            }

            item {
                MealPlanNutritionTargetsCard(
                    plan = plan,
                    summary = state.targetComparisonSummary,
                    selectedDay = state.selectedDay,
                    isDailyMenu = state.targetComparisonIsDailyMenu,
                    isComplete = state.targetComparisonIsComplete,
                    onConfigure = { showTargetsDialog = true }
                )
            }

            if (showingMenu) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            (1..7).forEach { day ->
                                GymSlutFilterChip(
                                    selected = day == state.selectedDay,
                                    onClick = { onSelectDay(day) },
                                    label = WeekdayLabels.shortName(day, locale)
                                )
                            }
                        }
                        state.dailyMenu?.let { menu ->
                            val partialSuffix = if (menu.isComplete) "" else stringResource(R.string.meals_detail_partial_suffix)
                            val macros = stringResource(
                                R.string.meals_macros_compact,
                                formatMealDisplayNum(menu.total.kcal, locale),
                                formatMealDisplayNum(menu.total.proteinGrams, locale),
                                formatMealDisplayNum(menu.total.carbsGrams, locale),
                                formatMealDisplayNum(menu.total.fatGrams, locale)
                            )
                            Text(
                                text = "${WeekdayLabels.fullName(menu.dayOfWeek, locale)} • $macros$partialSuffix",
                                style = numeric.metricSmall
                            )
                            menu.entries.forEach { entry ->
                                GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(spacing.md), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                                        Text(entry.slot.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            entry.option?.name ?: stringResource(R.string.meals_detail_free_unassigned),
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                                            GymSlutFilterChip(
                                                selected = entry.option == null,
                                                onClick = { onAssignOptionToDay(entry.slot.id, null) },
                                                label = stringResource(R.string.meals_detail_free)
                                            )
                                            state.slots.firstOrNull { it.slot.id == entry.slot.id }?.options.orEmpty().forEach { option ->
                                                GymSlutFilterChip(
                                                    selected = option.option.id == entry.option?.id,
                                                    onClick = { onAssignOptionToDay(entry.slot.id, option.option.id) },
                                                    label = option.option.name
                                                )
                                            }
                                        }
                                        val options = state.slots.firstOrNull { it.slot.id == entry.slot.id }?.options.orEmpty()
                                        if (state.daySchedules.none { it.mealSlotId == entry.slot.id } &&
                                            options.any { it.option.occurrencesPerWeek > 0 }
                                        ) {
                                            GymSlutTextButton(onClick = { onDistributeWeek(entry.slot.id) }) {
                                                Text(stringResource(R.string.meals_detail_distribute_week))
                                            }
                                        }
                                        entry.nutrition?.let { nutrition ->
                                            Text(
                                                text = stringResource(
                                                    R.string.meals_macros_compact,
                                                    formatMealDisplayNum(nutrition.totalSummary.kcal, locale),
                                                    formatMealDisplayNum(nutrition.totalSummary.proteinGrams, locale),
                                                    formatMealDisplayNum(nutrition.totalSummary.carbsGrams, locale),
                                                    formatMealDisplayNum(nutrition.totalSummary.fatGrams, locale)
                                                ),
                                                style = numeric.metricSmall
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
            items(state.slots, key = { it.slot.id }) { slotUi ->
                GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = slotUi.slot.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stringResource(
                                        R.string.meals_detail_slot_meta,
                                        slotUi.slot.mealType.localizedLabel(locale),
                                        slotUi.weeklyAverage.totalWeeklyOccurrences
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GymSlutTheme.colors.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onEditOption(slotUi.slot.id, null) }) {
                                Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.meals_detail_add_option_cd))
                            }
                            if (state.slots.size > 1) {
                                IconButton(onClick = { pendingDeleteSlot = slotUi.slot }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.meals_detail_remove_slot_cd))
                                }
                            }
                        }

                        if (slotUi.options.isEmpty()) {
                            Text(
                                text = stringResource(R.string.meals_detail_no_options),
                                style = MaterialTheme.typography.bodySmall,
                                color = GymSlutTheme.colors.onSurfaceVariant
                            )
                        } else {
                            slotUi.options.forEach { optionUi ->
                                val opt = optionUi.option
                                val nut = optionUi.nutrition
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = spacing.xs),
                                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = opt.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        GymSlutStatusBadge(text = stringResource(R.string.meals_detail_occurrences_badge, opt.occurrencesPerWeek))
                                    }

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                                    ) {
                                        opt.prepTimeMinutes?.let { mins ->
                                            GymSlutStatusBadge(text = stringResource(R.string.meals_detail_prep_time_badge, mins))
                                        }
                                        opt.practicalityLevel?.let { level ->
                                            GymSlutStatusBadge(text = level.localizedLabel(locale))
                                        }
                                        opt.yieldServings?.let { yield ->
                                            GymSlutStatusBadge(
                                                text = pluralStringResource(
                                                    R.plurals.meals_option_yield_servings,
                                                    kotlin.math.ceil(yield).toInt().coerceAtLeast(1),
                                                    formatMealDisplayNum(yield, locale)
                                                )
                                            )
                                        }
                                        if (!nut.isComplete) {
                                            GymSlutStatusBadge(text = stringResource(R.string.meals_detail_partial_unavailable))
                                        }
                                    }

                                    Text(
                                        text = if (nut.isComplete) {
                                            stringResource(
                                                R.string.meals_macros_compact,
                                                formatMealDisplayNum(nut.totalSummary.kcal, locale),
                                                formatMealDisplayNum(nut.totalSummary.proteinGrams, locale),
                                                formatMealDisplayNum(nut.totalSummary.carbsGrams, locale),
                                                formatMealDisplayNum(nut.totalSummary.fatGrams, locale)
                                            )
                                        } else {
                                            stringResource(
                                                R.string.meals_detail_partial_totals,
                                                formatMealDisplayNum(nut.totalSummary.kcal, locale),
                                                nut.unavailableItems.joinToString { FoodLocalization.localizedName(it.food, locale) }
                                            )
                                        },
                                        style = numeric.metricSmall,
                                        color = if (nut.isComplete) GymSlutTheme.colors.onSurface else GymSlutTheme.colors.onSurfaceVariant
                                    )

                                    optionUi.budget?.let { budget ->
                                        val costLabel = stringResource(
                                            if (budget.isPartial) R.string.meals_detail_cost_partial
                                            else R.string.meals_detail_cost_estimated,
                                            BrlCurrencyFormatter.formatBrl(budget.totalCostBrl)
                                        )
                                        Text(
                                            text = costLabel,
                                            style = numeric.metricSmall,
                                            color = if (budget.isPartial) GymSlutTheme.colors.onSurfaceVariant else GymSlutTheme.colors.primary
                                        )
                                    }

                                    nut.itemBreakdowns.forEach { entry ->
                                        val warn = if (entry.result is FoodNutritionResult.Unavailable) {
                                            stringResource(R.string.meals_detail_item_unavailable_suffix)
                                        } else {
                                            ""
                                        }
                                        Text(
                                            text = stringResource(
                                                R.string.meals_detail_item_line,
                                                FoodLocalization.localizedName(entry.food, locale),
                                                formatMealDisplayNum(entry.item.quantity, locale),
                                                entry.item.unit.localizedSymbol(locale),
                                                entry.item.prepState.localizedLabel(locale),
                                                warn
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (warn.isEmpty()) GymSlutTheme.colors.onSurfaceVariant else GymSlutTheme.colors.onSurfaceVariant
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            GymSlutTextButton(
                                                onClick = { onAdjustOccurrences(opt, -1) },
                                                enabled = state.daySchedules.none { it.mealSlotId == slotUi.slot.id } &&
                                                    opt.occurrencesPerWeek > 0
                                            ) {
                                                Text("-1×")
                                            }
                                            GymSlutTextButton(
                                                onClick = { onAdjustOccurrences(opt, 1) },
                                                enabled = state.daySchedules.none { it.mealSlotId == slotUi.slot.id } &&
                                                    opt.occurrencesPerWeek < 21
                                            ) {
                                                Text("+1×")
                                            }
                                        }
                                        Row {
                                            if (opt.occurrencesPerWeek >= 1 && slotUi.options.size > 1) {
                                                IconButton(onClick = { swapSource = slotUi to opt }) {
                                                    Icon(Icons.Outlined.SwapHoriz, contentDescription = stringResource(R.string.meals_detail_swap_occurrence_cd))
                                                }
                                            }
                                            IconButton(onClick = { duplicateSource = opt }) {
                                                Icon(Icons.Outlined.ContentCopy, contentDescription = stringResource(R.string.meals_detail_duplicate_option_cd))
                                            }
                                            IconButton(onClick = { onEditOption(slotUi.slot.id, opt.id) }) {
                                                Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.meals_detail_edit_option_cd))
                                            }
                                            IconButton(onClick = { pendingDeleteOption = opt }) {
                                                Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.meals_detail_delete_option_cd))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }

            item {
                GymSlutSecondaryButton(
                    onClick = { showAddSlotDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.meals_detail_add_slot_button))
                }
            }
        }
    }

    if (showAddSlotDialog) {
        val defaultSlotLabel = stringResource(R.string.meals_slot_default_label)
        var selectedType by remember { mutableStateOf(MealType.SNACK) }
        var label by remember { mutableStateOf(defaultSlotLabel) }
        GymSlutDialog(
            onDismissRequest = { showAddSlotDialog = false },
            title = stringResource(R.string.meals_detail_new_slot_title),
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        MealType.entries.forEach { type ->
                            val typeLabel = type.localizedLabel(locale)
                            GymSlutFilterChip(
                                selected = selectedType == type,
                                onClick = {
                                    selectedType = type
                                    if (label.isBlank() || MealType.entries.any { it.labelPtBr == label || it.localizedLabel(locale) == label }) {
                                        label = typeLabel
                                    }
                                },
                                label = typeLabel
                            )
                        }
                    }
                    GymSlutTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text(stringResource(R.string.meals_detail_slot_name_label)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                GymSlutTextButton(
                    onClick = {
                        showAddSlotDialog = false
                        onAddSlot(selectedType, label)
                    },
                    enabled = label.trim().isNotEmpty()
                ) {
                    Text(stringResource(R.string.action_add))
                }
            },
            dismissButton = {
                GymSlutTextButton(onClick = { showAddSlotDialog = false }) {
                    Text(stringResource(R.string.action_cancel), color = GymSlutTheme.colors.onSurfaceVariant)
                }
            }
        )
    }

    swapSource?.let { (slotUi, sourceOpt) ->
        val targets = slotUi.options.map { it.option }.filter { it.id != sourceOpt.id }
        GymSlutDialog(
            onDismissRequest = { swapSource = null },
            title = stringResource(R.string.meals_detail_swap_title),
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text(
                        text = stringResource(R.string.meals_detail_swap_message, sourceOpt.name),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    targets.forEach { target ->
                        GymSlutTextButton(
                            onClick = {
                                swapSource = null
                                onSwapOccurrence(sourceOpt.id, target.id)
                            }
                        ) {
                            Text(
                                stringResource(
                                    R.string.meals_detail_swap_target,
                                    target.name,
                                    target.occurrencesPerWeek
                                )
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                GymSlutTextButton(onClick = { swapSource = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    duplicateSource?.let { sourceOpt ->
        GymSlutDialog(
            onDismissRequest = { duplicateSource = null },
            title = stringResource(R.string.meals_detail_duplicate_title),
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text(
                        text = stringResource(R.string.meals_detail_duplicate_message, sourceOpt.name),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    state.slots.forEach { slotUi ->
                        GymSlutTextButton(
                            onClick = {
                                duplicateSource = null
                                onDuplicateOption(sourceOpt.id, slotUi.slot.id)
                            }
                        ) {
                            Text(slotUi.slot.label)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                GymSlutTextButton(onClick = { duplicateSource = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    pendingDeleteSlot?.let { slot ->
        GymSlutConfirmDialog(
            onDismissRequest = { pendingDeleteSlot = null },
            title = stringResource(R.string.meals_detail_remove_slot_title),
            message = stringResource(R.string.meals_detail_remove_slot_message, slot.label),
            confirmLabel = stringResource(R.string.action_remove),
            isDestructive = true,
            onConfirm = {
                pendingDeleteSlot = null
                onDeleteSlot(slot.id)
            }
        )
    }

    pendingDeleteOption?.let { opt ->
        GymSlutConfirmDialog(
            onDismissRequest = { pendingDeleteOption = null },
            title = stringResource(R.string.meals_detail_delete_option_title),
            message = stringResource(R.string.meals_detail_delete_option_message, opt.name),
            confirmLabel = stringResource(R.string.action_delete),
            isDestructive = true,
            onConfirm = {
                pendingDeleteOption = null
                onDeleteOption(opt.id)
            }
        )
    }

    if (showExportDialog) {
        GymSlutDialog(
            onDismissRequest = { showExportDialog = false },
            title = stringResource(R.string.meals_export_dialog_title),
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Text(
                        stringResource(R.string.meals_export_dialog_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                    GymSlutSecondaryButton(
                        onClick = {
                            onRequestExportJson { json, _ ->
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(
                                    ClipData.newPlainText(exportClipboardLabel, json)
                                )
                                onNotifyJsonCopied()
                                showExportDialog = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.meals_export_copy_json))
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
                        Text(stringResource(R.string.meals_export_save_file))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                GymSlutTextButton(onClick = { showExportDialog = false }) {
                    Text(stringResource(R.string.action_close), color = GymSlutTheme.colors.onSurfaceVariant)
                }
            }
        )
    }

    if (showTargetsDialog) {
        MealPlanTargetsDialog(
            plan = plan,
            metabolicProfile = state.metabolicProfile,
            latestWeightKg = state.latestWeightKg,
            onDismiss = { showTargetsDialog = false },
            onSaveTargets = { kcal, protein, carbs, fat ->
                onSaveNutritionTargets(kcal, protein, carbs, fat)
                showTargetsDialog = false
            },
            onSaveProfile = onSaveMetabolicProfile
        )
    }
}

@Composable
private fun MealPlanNutritionTargetsCard(
    plan: com.gymslut.app.data.local.entity.MealPlanEntity,
    summary: com.gymslut.app.core.meals.NutritionSummary?,
    selectedDay: Int,
    isDailyMenu: Boolean,
    isComplete: Boolean,
    onConfigure: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val locale = rememberAppLocale()
    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.meals_targets_card_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                GymSlutTextButton(onClick = onConfigure) {
                    Text(
                        stringResource(
                            if (plan.targetKcal == null && plan.targetProteinGrams == null &&
                                plan.targetCarbsGrams == null && plan.targetFatGrams == null
                            ) R.string.meals_targets_configure else R.string.meals_targets_edit
                        )
                    )
                }
            }

            val energyLabel = stringResource(R.string.meals_targets_energy)
            val proteinLabel = stringResource(R.string.meals_targets_protein)
            val carbsLabel = stringResource(R.string.meals_targets_carbs)
            val fatLabel = stringResource(R.string.meals_targets_fat)
            val targets = listOf(
                Triple(energyLabel, plan.targetKcal, "kcal" to summary?.kcal),
                Triple(proteinLabel, plan.targetProteinGrams, "g" to summary?.proteinGrams),
                Triple(carbsLabel, plan.targetCarbsGrams, "g" to summary?.carbsGrams),
                Triple(fatLabel, plan.targetFatGrams, "g" to summary?.fatGrams)
            )
            val configuredTargets = targets.filter { it.second != null }
            if (configuredTargets.isEmpty()) {
                Text(
                    stringResource(R.string.meals_targets_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
            } else if (summary == null) {
                Text(
                    stringResource(R.string.meals_targets_no_options),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
            } else {
                val baseSubtitle = if (isDailyMenu) {
                    stringResource(R.string.meals_targets_subtitle_menu, WeekdayLabels.fullName(selectedDay, locale))
                } else {
                    stringResource(R.string.meals_targets_subtitle_avg)
                }
                val partialDot = if (isComplete) "" else stringResource(R.string.meals_targets_partial_dot)
                Text(
                    text = baseSubtitle + partialDot,
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
                configuredTargets.forEach { (label, target, unitAndActual) ->
                    val (unit, rawActual) = unitAndActual
                    val actual = rawActual ?: 0.0
                    val targetValue = checkNotNull(target)
                    val difference = actual - targetValue
                    val delta = (if (difference > 0.0) "+" else "") + formatMealDisplayNum(difference, locale)
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        Text(
                            stringResource(
                                R.string.meals_targets_progress_line,
                                label,
                                formatMealDisplayNum(actual, locale),
                                formatMealDisplayNum(targetValue, locale),
                                unit,
                                delta
                            ),
                            style = numeric.metricSmall
                        )
                        com.gymslut.app.core.designsystem.components.GymSlutProgressBar(
                            progress = {
                                if (targetValue <= 0.0) {
                                    if (actual <= 0.0) 1f else 0f
                                } else {
                                    (actual / targetValue).toFloat().coerceIn(0f, 1f)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MealPlanTargetsDialog(
    plan: com.gymslut.app.data.local.entity.MealPlanEntity,
    metabolicProfile: MetabolicProfileEntity?,
    latestWeightKg: Double?,
    onDismiss: () -> Unit,
    onSaveTargets: (Double?, Double?, Double?, Double?) -> Unit,
    onSaveProfile: (MetabolicProfileEntity) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val locale = rememberAppLocale()
    var kcalText by remember(plan.id) {
        mutableStateOf(plan.targetKcal?.let(::formatMealNum).orEmpty())
    }
    var proteinText by remember(plan.id) {
        mutableStateOf(plan.targetProteinGrams?.let(::formatMealNum).orEmpty())
    }
    var carbsText by remember(plan.id) {
        mutableStateOf(plan.targetCarbsGrams?.let(::formatMealNum).orEmpty())
    }
    var fatText by remember(plan.id) {
        mutableStateOf(plan.targetFatGrams?.let(::formatMealNum).orEmpty())
    }
    var sex by remember(plan.id) {
        mutableStateOf(metabolicProfile?.biologicalSex ?: BiologicalSex.MALE)
    }
    var ageText by remember(plan.id) {
        mutableStateOf(metabolicProfile?.ageYears?.toString() ?: "30")
    }
    var heightText by remember(plan.id) {
        mutableStateOf(metabolicProfile?.heightCm?.toString() ?: "170")
    }
    var activity by remember(plan.id) {
        mutableStateOf(metabolicProfile?.activityLevel ?: ActivityLevel.MODERATE)
    }
    var goal by remember(plan.id) {
        mutableStateOf(metabolicProfile?.goal ?: NutritionGoal.MAINTENANCE)
    }
    var weightText by remember(plan.id) {
        mutableStateOf(latestWeightKg?.let(::formatMealNum).orEmpty())
    }
    var formError by remember { mutableStateOf<String?>(null) }
    var calculatorWarnings by remember { mutableStateOf<List<String>>(emptyList()) }
    var calculationPreview by remember { mutableStateOf<String?>(null) }

    fun parseOptional(value: String): Double? =
        value.trim().takeIf { it.isNotEmpty() }?.replace(',', '.')?.toDoubleOrNull()

    fun isValidOptional(value: String): Boolean {
        if (value.isBlank()) return true
        val parsed = parseOptional(value) ?: return false
        return parsed.isFinite() && parsed >= 0.0
    }

    val profileAge = ageText.toIntOrNull()
    val profileHeight = heightText.toIntOrNull()
    val profileIsValid = profileAge != null && profileAge in 14..100 &&
        profileHeight != null && profileHeight in 100..250
    val parsedWeight = parseOptional(weightText)
    val targetsAreValid = listOf(kcalText, proteinText, carbsText, fatText).all(::isValidOptional)

    val invalidProfileMsg = stringResource(R.string.meals_metabolic_invalid_profile)
    val missingFieldsMsg = stringResource(R.string.meals_metabolic_missing_fields)
    val calcErrorMsg = stringResource(R.string.meals_metabolic_calc_error)
    val invalidTargetsMsg = stringResource(R.string.meals_targets_invalid_values)

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.meals_targets_dialog_title, plan.name),
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                Text(
                    stringResource(R.string.meals_targets_dialog_hint),
                    style = MaterialTheme.typography.bodySmall
                )
                listOf(
                    Triple(stringResource(R.string.meals_targets_field_energy), kcalText) { value: String -> kcalText = value },
                    Triple(stringResource(R.string.meals_targets_field_protein), proteinText) { value: String -> proteinText = value },
                    Triple(stringResource(R.string.meals_targets_field_carbs), carbsText) { value: String -> carbsText = value },
                    Triple(stringResource(R.string.meals_targets_field_fat), fatText) { value: String -> fatText = value }
                ).forEach { (label, value, onChange) ->
                    GymSlutTextField(
                        value = value,
                        onValueChange = onChange,
                        label = { Text(label) },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }

                Text(stringResource(R.string.meals_metabolic_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.meals_metabolic_sex_label), style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    BiologicalSex.entries.forEach { option ->
                        GymSlutFilterChip(
                            selected = sex == option,
                            onClick = { sex = option },
                            label = stringResource(
                                if (option == BiologicalSex.MALE) R.string.meals_sex_male else R.string.meals_sex_female
                            )
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    GymSlutTextField(
                        value = ageText,
                        onValueChange = { ageText = it },
                        label = { Text(stringResource(R.string.meals_metabolic_age)) },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    GymSlutTextField(
                        value = heightText,
                        onValueChange = { heightText = it },
                        label = { Text(stringResource(R.string.meals_metabolic_height)) },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Text(stringResource(R.string.meals_metabolic_activity), style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    ActivityLevel.entries.forEach { option ->
                        GymSlutFilterChip(
                            selected = activity == option,
                            onClick = { activity = option },
                            label = option.localizedLabel()
                        )
                    }
                }
                Text(stringResource(R.string.meals_metabolic_goal), style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    NutritionGoal.entries.forEach { option ->
                        GymSlutFilterChip(
                            selected = goal == option,
                            onClick = { goal = option },
                            label = option.localizedLabel()
                        )
                    }
                }
                GymSlutTextField(
                    value = weightText,
                    onValueChange = { weightText = it },
                    label = { Text(stringResource(R.string.meals_metabolic_weight)) },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                Text(
                    stringResource(
                        if (latestWeightKg != null) R.string.meals_metabolic_weight_prefilled
                        else R.string.meals_metabolic_weight_empty
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
                GymSlutSecondaryButton(
                    onClick = {
                        if (!profileIsValid) {
                            formError = invalidProfileMsg
                        } else {
                            onSaveProfile(
                                MetabolicProfileEntity(
                                    biologicalSex = sex,
                                    ageYears = checkNotNull(profileAge),
                                    heightCm = checkNotNull(profileHeight),
                                    activityLevel = activity,
                                    goal = goal,
                                    updatedAtEpochMs = 0L
                                )
                            )
                            formError = null
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.meals_metabolic_save_profile))
                }
                val previewTemplate = stringResource(R.string.meals_metabolic_preview, "__BMR__", "__TDEE__")
                GymSlutSecondaryButton(
                    onClick = {
                        val age = profileAge
                        val height = profileHeight
                        val weight = parsedWeight
                        if (age == null || height == null || weight == null) {
                            formError = missingFieldsMsg
                        } else {
                            runCatching {
                                NutritionTargetCalculator.calculate(
                                    weight,
                                    MetabolicProfileEntity(
                                        biologicalSex = sex,
                                        ageYears = age,
                                        heightCm = height,
                                        activityLevel = activity,
                                        goal = goal,
                                        updatedAtEpochMs = 0L
                                    )
                                )
                            }.onSuccess { result ->
                                kcalText = formatMealNum(result.targetKcal)
                                proteinText = formatMealNum(result.proteinGrams)
                                carbsText = formatMealNum(result.carbsGrams)
                                fatText = formatMealNum(result.fatGrams)
                                calculatorWarnings = result.warnings
                                calculationPreview = previewTemplate
                                    .replace("__BMR__", formatMealDisplayNum(result.basalMetabolicRateKcal, locale))
                                    .replace("__TDEE__", formatMealDisplayNum(result.maintenanceKcal, locale))
                                formError = null
                            }.onFailure { error ->
                                formError = error.message ?: calcErrorMsg
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.meals_metabolic_calculate))
                }
                calculationPreview?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall)
                }
                calculatorWarnings.forEach {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = GymSlutTheme.colors.error)
                }
                formError?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = GymSlutTheme.colors.error)
                }
            }
        },
        confirmButton = {
            GymSlutTextButton(
                onClick = {
                    if (targetsAreValid) {
                        onSaveTargets(
                            parseOptional(kcalText),
                            parseOptional(proteinText),
                            parseOptional(carbsText),
                            parseOptional(fatText)
                        )
                    } else {
                        formError = invalidTargetsMsg
                    }
                }
            ) {
                Text(stringResource(R.string.meals_targets_save))
            }
        },
        dismissButton = {
            Row {
                if (plan.targetKcal != null || plan.targetProteinGrams != null ||
                    plan.targetCarbsGrams != null || plan.targetFatGrams != null
                ) {
                    GymSlutTextButton(onClick = { onSaveTargets(null, null, null, null) }) {
                        Text(stringResource(R.string.meals_targets_remove))
                    }
                }
                GymSlutTextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel), color = GymSlutTheme.colors.onSurfaceVariant)
                }
            }
        }
    )
}

internal fun formatMealNum(value: Double): String =
    MealDisplayFormatters.formatOneDecimalOrInt(value, Locale.forLanguageTag("pt-BR"))

internal fun formatMealDisplayNum(value: Double, locale: Locale): String =
    MealDisplayFormatters.formatOneDecimalOrInt(value, locale)
