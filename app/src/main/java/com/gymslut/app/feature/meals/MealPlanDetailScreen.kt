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
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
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
                    val output = context.contentResolver.openOutputStream(uri)
                        ?: throw IOException("Não foi possível abrir o arquivo de destino.")
                    output.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }
                onNotifyJsonSaved()
            } catch (error: Exception) {
                onNotifyJsonSaveFailed(error.message)
            }
        }
    }

    LaunchedEffect(state.bannerMessage) {
        state.bannerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onConsumeBanner()
        }
    }

    val plan = state.plan
    if (plan == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Carregando plano alimentar...", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                Icon(Icons.Outlined.FileDownload, contentDescription = "Exportar JSON")
                            }
                            if (plan.isActive) {
                                GymSlutStatusBadge(text = "Ativo")
                            }
                        }
                        state.planWeeklyAverage?.let { avg ->
                            val suffix = if (avg.isComplete) "" else " (parcial)"
                            Text(
                                text = "Média diária planejada$suffix: ${formatMealNum(avg.dailyAverageSummary.kcal)} kcal • P ${formatMealNum(avg.dailyAverageSummary.proteinGrams)}g • C ${formatMealNum(avg.dailyAverageSummary.carbsGrams)}g • G ${formatMealNum(avg.dailyAverageSummary.fatGrams)}g",
                                style = numeric.metricSmall,
                                color = if (avg.isComplete) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            GymSlutFilterChip(selected = showingMenu, onClick = { showingMenu = true }, label = "Cardápio")
                            GymSlutFilterChip(selected = !showingMenu, onClick = { showingMenu = false }, label = "Refeições")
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
                                    label = WeekdayLabels.shortName(day)
                                )
                            }
                        }
                        state.dailyMenu?.let { menu ->
                            Text(
                                text = "${WeekdayLabels.fullName(menu.dayOfWeek)} • ${formatMealNum(menu.total.kcal)} kcal • P ${formatMealNum(menu.total.proteinGrams)}g • C ${formatMealNum(menu.total.carbsGrams)}g • G ${formatMealNum(menu.total.fatGrams)}g${if (menu.isComplete) "" else " (parcial)"}",
                                style = numeric.metricSmall
                            )
                            menu.entries.forEach { entry ->
                                GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(spacing.md), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                                        Text(entry.slot.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(entry.option?.name ?: "Livre / Não definido", style = MaterialTheme.typography.bodyMedium)
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                                            GymSlutFilterChip(
                                                selected = entry.option == null,
                                                onClick = { onAssignOptionToDay(entry.slot.id, null) },
                                                label = "Livre"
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
                                                Text("Distribuir na semana")
                                            }
                                        }
                                        entry.nutrition?.let { nutrition ->
                                            Text(
                                                text = "${formatMealNum(nutrition.totalSummary.kcal)} kcal • P ${formatMealNum(nutrition.totalSummary.proteinGrams)}g • C ${formatMealNum(nutrition.totalSummary.carbsGrams)}g • G ${formatMealNum(nutrition.totalSummary.fatGrams)}g",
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
                                    text = "${slotUi.slot.mealType.labelPtBr} • ${slotUi.weeklyAverage.totalWeeklyOccurrences}×/sem",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onEditOption(slotUi.slot.id, null) }) {
                                Icon(Icons.Outlined.Add, contentDescription = "Adicionar combinação")
                            }
                            if (state.slots.size > 1) {
                                IconButton(onClick = { pendingDeleteSlot = slotUi.slot }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Remover refeição")
                                }
                            }
                        }

                        if (slotUi.options.isEmpty()) {
                            Text(
                                text = "Nenhuma combinação cadastrada.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                        GymSlutStatusBadge(text = "${opt.occurrencesPerWeek}×/sem")
                                    }

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                                    ) {
                                        opt.prepTimeMinutes?.let { mins ->
                                            GymSlutStatusBadge(text = "${mins} min")
                                        }
                                        opt.practicalityLevel?.let { level ->
                                            GymSlutStatusBadge(text = level.labelPtBr)
                                        }
                                        opt.yieldServings?.let { yield ->
                                            GymSlutStatusBadge(text = "Rende ${formatMealNum(yield)} porções")
                                        }
                                        if (!nut.isComplete) {
                                            GymSlutStatusBadge(text = "Parcial / Indisponível")
                                        }
                                    }

                                    Text(
                                        text = if (nut.isComplete) {
                                            "${formatMealNum(nut.totalSummary.kcal)} kcal • P ${formatMealNum(nut.totalSummary.proteinGrams)}g • C ${formatMealNum(nut.totalSummary.carbsGrams)}g • G ${formatMealNum(nut.totalSummary.fatGrams)}g"
                                        } else {
                                            "Totais parciais (${formatMealNum(nut.totalSummary.kcal)} kcal) — sem conversão para: ${nut.unavailableItems.joinToString { it.food.name }}"
                                        },
                                        style = numeric.metricSmall,
                                        color = if (nut.isComplete) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
                                    )

                                    optionUi.budget?.let { budget ->
                                        val costLabel = if (budget.isPartial) {
                                            "Custo parcial: ${BrlCurrencyFormatter.formatBrl(budget.totalCostBrl)}"
                                        } else {
                                            "Custo estimado: ${BrlCurrencyFormatter.formatBrl(budget.totalCostBrl)}"
                                        }
                                        Text(
                                            text = costLabel,
                                            style = numeric.metricSmall,
                                            color = if (budget.isPartial) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    nut.itemBreakdowns.forEach { entry ->
                                        val warn = if (entry.result is FoodNutritionResult.Unavailable) " (indisponível)" else ""
                                        Text(
                                            text = "• ${entry.food.name}: ${formatMealNum(entry.item.quantity)} ${entry.item.unit.symbolPtBr} (${entry.item.prepState.labelPtBr})$warn",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (warn.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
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
                                                    Icon(Icons.Outlined.SwapHoriz, contentDescription = "Trocar ocorrência")
                                                }
                                            }
                                            IconButton(onClick = { duplicateSource = opt }) {
                                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Duplicar combinação")
                                            }
                                            IconButton(onClick = { onEditOption(slotUi.slot.id, opt.id) }) {
                                                Icon(Icons.Outlined.Edit, contentDescription = "Editar combinação")
                                            }
                                            IconButton(onClick = { pendingDeleteOption = opt }) {
                                                Icon(Icons.Outlined.Delete, contentDescription = "Excluir combinação")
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
                    Text("+ Adicionar refeição / lanche")
                }
            }
        }
    }

    if (showAddSlotDialog) {
        var selectedType by remember { mutableStateOf(MealType.SNACK) }
        var label by remember { mutableStateOf("Lanche de plantão") }
        GymSlutDialog(
            onDismissRequest = { showAddSlotDialog = false },
            title = "Nova refeição",
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        MealType.entries.forEach { type ->
                            GymSlutFilterChip(
                                selected = selectedType == type,
                                onClick = {
                                    selectedType = type
                                    if (label.isBlank() || MealType.entries.any { it.labelPtBr == label }) {
                                        label = type.labelPtBr
                                    }
                                },
                                label = type.labelPtBr
                            )
                        }
                    }
                    GymSlutTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Nome da refeição") },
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
                    Text("Adicionar")
                }
            },
            dismissButton = {
                GymSlutTextButton(onClick = { showAddSlotDialog = false }) {
                    Text("Cancelar", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    swapSource?.let { (slotUi, sourceOpt) ->
        val targets = slotUi.options.map { it.option }.filter { it.id != sourceOpt.id }
        GymSlutDialog(
            onDismissRequest = { swapSource = null },
            title = "Trocar ocorrência",
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text(
                        text = "Transferir 1× de \"${sourceOpt.name}\" para:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    targets.forEach { target ->
                        GymSlutTextButton(
                            onClick = {
                                swapSource = null
                                onSwapOccurrence(sourceOpt.id, target.id)
                            }
                        ) {
                            Text("${target.name} (${target.occurrencesPerWeek}×/sem)")
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                GymSlutTextButton(onClick = { swapSource = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    duplicateSource?.let { sourceOpt ->
        GymSlutDialog(
            onDismissRequest = { duplicateSource = null },
            title = "Duplicar combinação",
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Text(
                        text = "Copiar \"${sourceOpt.name}\" (com 0×/sem) para:",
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
                    Text("Cancelar")
                }
            }
        )
    }

    pendingDeleteSlot?.let { slot ->
        GymSlutConfirmDialog(
            onDismissRequest = { pendingDeleteSlot = null },
            title = "Remover refeição",
            message = "Remover \"${slot.label}\" e suas combinações?",
            confirmLabel = "Remover",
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
            title = "Excluir combinação",
            message = "Remover \"${opt.name}\"?",
            confirmLabel = "Excluir",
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
            title = "Exportar plano alimentar em JSON",
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Text(
                        "Copie o JSON ou salve um arquivo portátil com refeições, cardápio, metas e alimentos usados.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    GymSlutSecondaryButton(
                        onClick = {
                            onRequestExportJson { json, _ ->
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(
                                    ClipData.newPlainText("Plano alimentar Gym Slut JSON", json)
                                )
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
                GymSlutTextButton(onClick = { showExportDialog = false }) {
                    Text("Fechar", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                Text("Metas diárias", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                GymSlutTextButton(onClick = onConfigure) {
                    Text(if (plan.targetKcal == null && plan.targetProteinGrams == null &&
                        plan.targetCarbsGrams == null && plan.targetFatGrams == null
                    ) "Configurar metas" else "Editar metas")
                }
            }

            val targets = listOf(
                Triple("Energia", plan.targetKcal, "kcal"),
                Triple("Proteína", plan.targetProteinGrams, "g"),
                Triple("Carboidratos", plan.targetCarbsGrams, "g"),
                Triple("Gordura", plan.targetFatGrams, "g")
            )
            val configuredTargets = targets.filter { it.second != null }
            if (configuredTargets.isEmpty()) {
                Text(
                    "Sem metas configuradas. Você pode preencher os valores manualmente ou estimá-los pelo perfil metabólico.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (summary == null) {
                Text(
                    "As metas estão salvas. Monte combinações para comparar o planejado.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = (if (isDailyMenu) "Cardápio de ${WeekdayLabels.fullName(selectedDay)}" else "Média diária semanal") +
                        if (isComplete) "" else " • parcial",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isComplete) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
                )
                configuredTargets.forEach { (label, target, unit) ->
                    val actual = when (label) {
                        "Energia" -> summary.kcal
                        "Proteína" -> summary.proteinGrams
                        "Carboidratos" -> summary.carbsGrams
                        else -> summary.fatGrams
                    }
                    val targetValue = checkNotNull(target)
                    val difference = actual - targetValue
                    val delta = (if (difference > 0.0) "+" else "") + formatMealNum(difference)
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        Text(
                            "$label: ${formatMealNum(actual)} / ${formatMealNum(targetValue)} $unit ($delta)",
                            style = numeric.metricSmall
                        )
                        LinearProgressIndicator(
                            progress = {
                                if (targetValue <= 0.0) {
                                    if (actual <= 0.0) 1f else 0f
                                } else {
                                    (actual / targetValue).toFloat().coerceIn(0f, 1f)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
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

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = "Metas nutricionais • ${plan.name}",
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                Text(
                    "Metas diárias do plano (deixe em branco para não comparar esse nutriente).",
                    style = MaterialTheme.typography.bodySmall
                )
                listOf(
                    Triple("Energia (kcal)", kcalText) { value: String -> kcalText = value },
                    Triple("Proteína (g)", proteinText) { value: String -> proteinText = value },
                    Triple("Carboidratos (g)", carbsText) { value: String -> carbsText = value },
                    Triple("Gordura (g)", fatText) { value: String -> fatText = value }
                ).forEach { (label, value, onChange) ->
                    GymSlutTextField(
                        value = value,
                        onValueChange = onChange,
                        label = { Text(label) },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }

                Text("Perfil metabólico", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("Sexo biológico usado na equação Mifflin-St Jeor", style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    BiologicalSex.entries.forEach { option ->
                        GymSlutFilterChip(
                            selected = sex == option,
                            onClick = { sex = option },
                            label = if (option == BiologicalSex.MALE) "Masculino" else "Feminino"
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    GymSlutTextField(
                        value = ageText,
                        onValueChange = { ageText = it },
                        label = { Text("Idade (14–100)") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    GymSlutTextField(
                        value = heightText,
                        onValueChange = { heightText = it },
                        label = { Text("Altura (cm)") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Text("Nível de atividade", style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    ActivityLevel.entries.forEach { option ->
                        GymSlutFilterChip(
                            selected = activity == option,
                            onClick = { activity = option },
                            label = option.labelPtBr
                        )
                    }
                }
                Text("Objetivo", style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    NutritionGoal.entries.forEach { option ->
                        GymSlutFilterChip(
                            selected = goal == option,
                            onClick = { goal = option },
                            label = option.labelPtBr
                        )
                    }
                }
                GymSlutTextField(
                    value = weightText,
                    onValueChange = { weightText = it },
                    label = { Text("Peso de referência (kg)") },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                Text(
                    latestWeightKg?.let {
                        "Pré-preenchido com sua pesagem mais recente. O cálculo não cria nem altera registros de peso."
                    } ?: "Informe um peso ou registre uma pesagem para usá-la como sugestão. O cálculo não grava pesagens.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                GymSlutSecondaryButton(
                    onClick = {
                        if (!profileIsValid) {
                            formError = "Informe idade entre 14 e 100 anos e altura entre 100 e 250 cm."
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
                    Text("Salvar perfil metabólico")
                }
                GymSlutSecondaryButton(
                    onClick = {
                        val age = profileAge
                        val height = profileHeight
                        val weight = parsedWeight
                        if (age == null || height == null || weight == null) {
                            formError = "Preencha idade, altura e peso para calcular."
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
                                calculationPreview =
                                    "TMB ${formatMealNum(result.basalMetabolicRateKcal)} kcal • GET ${formatMealNum(result.maintenanceKcal)} kcal"
                                formError = null
                            }.onFailure { error ->
                                formError = error.message ?: "Não foi possível calcular as metas."
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Calcular metas (Mifflin-St Jeor)")
                }
                calculationPreview?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall)
                }
                calculatorWarnings.forEach {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                formError?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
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
                        formError = "Use valores numéricos finitos e maiores ou iguais a zero."
                    }
                }
            ) {
                Text("Salvar metas")
            }
        },
        dismissButton = {
            Row {
                if (plan.targetKcal != null || plan.targetProteinGrams != null ||
                    plan.targetCarbsGrams != null || plan.targetFatGrams != null
                ) {
                    GymSlutTextButton(onClick = { onSaveTargets(null, null, null, null) }) {
                        Text("Remover metas")
                    }
                }
                GymSlutTextButton(onClick = onDismiss) {
                    Text("Cancelar", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    )
}

internal fun formatMealNum(value: Double): String {
    val rounded = kotlin.math.round(value * 10.0) / 10.0
    return if (rounded % 1.0 == 0.0) {
        rounded.toLong().toString()
    } else {
        String.format(Locale.forLanguageTag("pt-BR"), "%.1f", rounded)
    }
}
