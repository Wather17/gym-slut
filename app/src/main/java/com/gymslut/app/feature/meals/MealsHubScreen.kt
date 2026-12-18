package com.gymslut.app.feature.meals

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutConfirmDialog
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutFab
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.designsystem.components.gymSlutSegmentedButtonColors
import com.gymslut.app.data.local.entity.FoodItemEntity
import com.gymslut.app.data.local.entity.MealPlanEntity
import com.gymslut.app.data.model.MealPlanTransferFoodDto

enum class MealsHubTab(val labelPtBr: String) {
    PLANS("Planos"),
    SHOPPING("Compras"),
    BUDGET("Orçamento"),
    FOODS("Alimentos")
}

@Composable
fun MealsHubScreen(
    onOpenMealPlan: (Long) -> Unit,
    mealPlansViewModel: MealPlansViewModel = hiltViewModel(),
    shoppingListViewModel: ShoppingListViewModel = hiltViewModel(),
    mealBudgetViewModel: MealBudgetViewModel = hiltViewModel(),
    foodCatalogViewModel: FoodCatalogViewModel = hiltViewModel(),
    mealTodaySummaryViewModel: MealTodaySummaryViewModel = hiltViewModel()
) {
    val spacing = GymSlutTheme.spacing
    var selectedTab by rememberSaveable { mutableStateOf(MealsHubTab.PLANS) }
    var pendingFoodId by rememberSaveable { mutableStateOf<Long?>(null) }
    val plansState by mealPlansViewModel.uiState.collectAsStateWithLifecycle()
    val todayDietState by mealTodaySummaryViewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        mealTodaySummaryViewModel.refreshDate()
        onPauseOrDispose {}
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.sm)
        ) {
            MealsHubTab.entries.forEachIndexed { index, tab ->
                SegmentedButton(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = MealsHubTab.entries.size
                    ),
                    colors = gymSlutSegmentedButtonColors()
                ) {
                    Text(tab.labelPtBr)
                }
            }
        }

        when (selectedTab) {
            MealsHubTab.PLANS -> Column(Modifier.weight(1f)) {
                if (todayDietState.plan != null) {
                    MealTodaySummaryCard(
                        state = todayDietState,
                        onClick = { onOpenMealPlan(todayDietState.plan!!.id) },
                        modifier = Modifier.padding(horizontal = spacing.lg),
                        onCheckIn = mealTodaySummaryViewModel::selectStatus
                    )
                }
                MealPlansListContent(
                state = plansState,
                onOpenMealPlan = onOpenMealPlan,
                onClearEditorError = mealPlansViewModel::clearEditorError,
                onConsumeBanner = mealPlansViewModel::consumeBannerMessage,
                onSavePlan = mealPlansViewModel::savePlan,
                onActivatePlan = mealPlansViewModel::activatePlan,
                onDeletePlan = mealPlansViewModel::deletePlan,
                onAnalyzeImportJson = mealPlansViewModel::analyzeImportJson,
                onUpdateImportPlanName = mealPlansViewModel::updateImportPlanName,
                onLinkImportFood = mealPlansViewModel::linkImportItemToLocalFood,
                onCreateImportFood = mealPlansViewModel::createImportItemNewFood,
                onIgnoreImportItem = mealPlansViewModel::ignoreImportItem,
                onToggleActivateOnImport = mealPlansViewModel::toggleActivateOnImport,
                onBackToImportInput = mealPlansViewModel::clearImportPreview,
                onConfirmImport = { onSuccess ->
                    mealPlansViewModel.confirmImport { importedPlanId ->
                        onSuccess()
                        onOpenMealPlan(importedPlanId)
                    }
                },
                onClearImportState = mealPlansViewModel::clearImportState,
                onBuildAiPrompt = mealPlansViewModel::buildAiPrompt,
                onNotifyPromptCopied = mealPlansViewModel::notifyPromptCopied,
                modifier = Modifier.weight(1f)
                )
            }
            MealsHubTab.SHOPPING -> ShoppingListScreen(viewModel = shoppingListViewModel)
            MealsHubTab.BUDGET -> MealBudgetScreen(
                onOpenFood = { foodId ->
                    pendingFoodId = foodId
                    selectedTab = MealsHubTab.FOODS
                },
                viewModel = mealBudgetViewModel
            )
            MealsHubTab.FOODS -> FoodCatalogScreen(
                initialFoodId = pendingFoodId,
                onInitialFoodOpened = { pendingFoodId = null },
                viewModel = foodCatalogViewModel
            )
        }
    }
}

@Composable
internal fun MealPlansListContent(
    state: MealPlansUiState,
    onOpenMealPlan: (Long) -> Unit,
    onClearEditorError: () -> Unit,
    onConsumeBanner: () -> Unit,
    onSavePlan: (MealPlanEntity?, String, String, Boolean, (Long?) -> Unit) -> Unit,
    onActivatePlan: (Long) -> Unit,
    onDeletePlan: (MealPlanEntity) -> Unit,
    onAnalyzeImportJson: (String) -> Unit = {},
    onUpdateImportPlanName: (String) -> Unit = {},
    onLinkImportFood: (String, FoodItemEntity) -> Unit = { _, _ -> },
    onCreateImportFood: (String, MealPlanTransferFoodDto) -> Unit = { _, _ -> },
    onIgnoreImportItem: (String) -> Unit = {},
    onToggleActivateOnImport: (Boolean) -> Unit = {},
    onBackToImportInput: () -> Unit = {},
    onConfirmImport: (() -> Unit) -> Unit = {},
    onClearImportState: () -> Unit = {},
    onBuildAiPrompt: ((String) -> Unit) -> Unit = {},
    onNotifyPromptCopied: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val spacing = GymSlutTheme.spacing
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var editingPlan by remember { mutableStateOf<MealPlanEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var pendingDeletePlan by remember { mutableStateOf<MealPlanEntity?>(null) }

    fun copyAiPrompt() {
        onBuildAiPrompt { prompt ->
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Prompt alimentar Gym Slut", prompt))
            onNotifyPromptCopied()
        }
    }

    LaunchedEffect(state.bannerMessage) {
        state.bannerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onConsumeBanner()
        }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            GymSlutFab(
                onClick = {
                    onClearEditorError()
                    editingPlan = null
                    showEditor = true
                }
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Novo plano alimentar")
            }
        }
    ) { innerPadding ->
        if (state.plans.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = spacing.lg),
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
                        text = "Nenhum plano alimentar criado.",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Toque em + para montar seu plano com refeições e combinações.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(spacing.sm))
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        GymSlutSecondaryButton(
                            onClick = {
                                onClearImportState()
                                showImportDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.FileUpload, contentDescription = null)
                            Text(" Importar JSON")
                        }
                        GymSlutSecondaryButton(
                            onClick = ::copyAiPrompt,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = "Prompt para IA")
                            Spacer(modifier = Modifier.width(spacing.xs))
                            Text("Prompt para IA")
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = spacing.lg),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
                contentPadding = PaddingValues(bottom = spacing.xxl * 2)
            ) {
                item(key = "import_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        GymSlutSecondaryButton(
                            onClick = {
                                onClearImportState()
                                showImportDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.FileUpload, contentDescription = null)
                            Text(" Importar JSON")
                        }
                        GymSlutSecondaryButton(
                            onClick = ::copyAiPrompt,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = "Prompt para IA")
                            Spacer(modifier = Modifier.width(spacing.xs))
                            Text("Prompt para IA")
                        }
                    }
                }
                items(state.plans, key = { it.id }) { plan ->
                    GymSlutCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenMealPlan(plan.id) }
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
                                    text = plan.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                if (plan.isActive) {
                                    GymSlutStatusBadge(text = "Ativo")
                                }
                            }
                            if (plan.notes.isNotBlank()) {
                                Text(
                                    text = plan.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val targetSummary = buildList {
                                plan.targetKcal?.let { add("${formatMealNum(it)} kcal") }
                                plan.targetProteinGrams?.let { add("${formatMealNum(it)}g P") }
                            }
                            if (targetSummary.isNotEmpty()) {
                                Text(
                                    text = "Meta: ${targetSummary.joinToString(" • ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!plan.isActive) {
                                    GymSlutTextButton(onClick = { onActivatePlan(plan.id) }) {
                                        Icon(Icons.Outlined.CheckCircle, contentDescription = null)
                                        Text(" Ativar")
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        onClearEditorError()
                                        editingPlan = plan
                                        showEditor = true
                                    }
                                ) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Editar plano")
                                }
                                IconButton(onClick = { pendingDeletePlan = plan }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Excluir plano")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        MealPlanEditorDialog(
            initialPlan = editingPlan,
            errorMessage = state.editorError,
            onDismiss = {
                showEditor = false
                onClearEditorError()
            },
            onSave = { name, notes, activate ->
                onSavePlan(editingPlan, name, notes, activate) { savedId ->
                    showEditor = false
                    if (editingPlan == null && savedId != null) {
                        onOpenMealPlan(savedId)
                    }
                }
            }
        )
    }

    if (showImportDialog) {
        MealPlanImportDialog(
            importPreview = state.importPreview,
            activateOnImport = state.activateOnImport,
            importError = state.importError,
            isImporting = state.isImporting,
            localFoods = state.localFoods,
            onAnalyzeJson = onAnalyzeImportJson,
            onUpdatePlanName = onUpdateImportPlanName,
            onLinkLocalFood = onLinkImportFood,
            onCreateNewFood = onCreateImportFood,
            onIgnoreItem = onIgnoreImportItem,
            onToggleActivateOnImport = onToggleActivateOnImport,
            onBackToInput = onBackToImportInput,
            onConfirmImport = {
                onConfirmImport {
                    showImportDialog = false
                }
            },
            onDismiss = {
                showImportDialog = false
                onClearImportState()
            }
        )
    }

    pendingDeletePlan?.let { plan ->
        GymSlutConfirmDialog(
            onDismissRequest = { pendingDeletePlan = null },
            title = "Excluir plano alimentar",
            message = "Remover \"${plan.name}\" e todas as suas refeições e combinações?",
            confirmLabel = "Excluir",
            isDestructive = true,
            onConfirm = {
                pendingDeletePlan = null
                onDeletePlan(plan)
            }
        )
    }
}

@Composable
private fun MealPlanEditorDialog(
    initialPlan: MealPlanEntity?,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (name: String, notes: String, activate: Boolean) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    var name by remember(initialPlan) { mutableStateOf(initialPlan?.name ?: "") }
    var notes by remember(initialPlan) { mutableStateOf(initialPlan?.notes ?: "") }
    var activate by remember(initialPlan) { mutableStateOf(initialPlan == null) }

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = if (initialPlan == null) "Novo plano alimentar" else "Editar plano alimentar",
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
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
                    label = { Text("Nome do plano") },
                    modifier = Modifier.fillMaxWidth()
                )
                GymSlutTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observações (opcional)") },
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth()
                )
                if (initialPlan == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activate = !activate },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = activate, onCheckedChange = { activate = it })
                        Text("Definir como plano ativo")
                    }
                }
            }
        },
        confirmButton = {
            GymSlutTextButton(onClick = { onSave(name, notes, activate) }) {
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
