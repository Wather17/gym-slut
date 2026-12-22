package com.gymslut.app.feature.health

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.GymSlutTextField
import com.gymslut.app.core.health.CorrelationResult
import com.gymslut.app.core.health.HealthConnectAvailability
import com.gymslut.app.core.health.HealthPermissionsState
import com.gymslut.app.core.health.HealthRoutineCorrelations
import com.gymslut.app.core.health.HealthWindowSummary
import com.gymslut.app.core.health.HydrationFreshness
import com.gymslut.app.core.health.HydrationReference
import com.gymslut.app.data.local.entity.DailyHealthMetricEntity
import com.gymslut.app.data.local.entity.HydrationEntryEntity
import com.gymslut.app.data.local.entity.HydrationEntrySource
import com.gymslut.app.data.repository.SamsungHealthDomainSelection
import java.time.ZoneId
import kotlin.math.roundToInt

@Composable
fun HealthScreen(
    onOpenSettings: () -> Unit = {},
    viewModel: HealthViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val samsungFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.prepareSamsungHealthDocument(context, uri)
        }
    }

    LifecycleResumeEffect(Unit) {
        viewModel.refreshDate()
        viewModel.refreshStatus()
        viewModel.syncIfConnectedOnResume()
        onPauseOrDispose {}
    }

    HealthScreenContent(
        state = state,
        onSelectWindow = viewModel::selectWindow,
        onSyncNow = viewModel::syncNow,
        onOpenSettings = onOpenSettings,
        onOpenHealthConnect = viewModel::openHealthConnect,
        onAddQuickHydration = viewModel::addQuickHydration,
        onAddCustomHydration = viewModel::addCustomHydration,
        onSetDailyTotalHydration = viewModel::setDailyTotalHydration,
        onDeleteHydrationEntry = viewModel::deleteHydrationEntry,
        onImportSamsungHealth = {
            samsungFileLauncher.launch(arrayOf("application/zip", "text/csv", "text/comma-separated-values", "*/*"))
        },
        onConfirmSamsungHealthImport = viewModel::confirmSamsungHealthImport,
        onDismissSamsungHealthImport = viewModel::dismissSamsungHealthImport,
        onClearFeedback = viewModel::clearFeedback
    )
}

@Composable
internal fun HealthScreenContent(
    state: HealthUiState,
    onSelectWindow: (HealthWindowOption) -> Unit = {},
    onSyncNow: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenHealthConnect: () -> Unit = {},
    onAddQuickHydration: (Int) -> Unit = {},
    onAddCustomHydration: (Int, String?) -> Unit = { _, _ -> },
    onSetDailyTotalHydration: (Int) -> Unit = {},
    onDeleteHydrationEntry: (Long) -> Unit = {},
    onImportSamsungHealth: () -> Unit = {},
    onConfirmSamsungHealthImport: (SamsungHealthDomainSelection) -> Unit = {},
    onDismissSamsungHealthImport: () -> Unit = {},
    onClearFeedback: () -> Unit = {}
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val snackbarHostState = remember { SnackbarHostState() }
    var showCustomHydrationDialog by remember { mutableStateOf(false) }
    var showDailyTotalDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.feedbackMessage) {
        val message = state.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onClearFeedback()
    }

    if (state.isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        val insights = state.insights
        val windowSummary = state.activeWindowSummary

        if (!state.hasAnyMetrics || insights == null || windowSummary == null) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(spacing.lg),
                verticalArrangement = Arrangement.spacedBy(spacing.md)
            ) {
                item {
                    GymSlutEmptyState(
                        title = "Nenhum dado de saúde ainda",
                        description = "Conecte o Android Health Connect para acompanhar Sono, Passos (NEAT) e Hidratação junto com sua dieta, treinos e peso — ou registre sua hidratação manualmente abaixo.",
                        action = {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(spacing.sm),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (state.permissions.hasAnyDataPermission &&
                                    state.availability == HealthConnectAvailability.AVAILABLE
                                ) {
                                    GymSlutPrimaryButton(onClick = onSyncNow, enabled = !state.isSyncing) {
                                        Text(if (state.isSyncing) "Sincronizando..." else "Sincronizar agora")
                                    }
                                } else {
                                    GymSlutPrimaryButton(onClick = onOpenSettings) {
                                        Text("Conectar em Configurações")
                                    }
                                }
                                if (state.availability == HealthConnectAvailability.NOT_INSTALLED) {
                                    GymSlutSecondaryButton(onClick = onOpenHealthConnect) {
                                        Text("Instalar Health Connect")
                                    }
                                }
                                GymSlutTextButton(
                                    onClick = onImportSamsungHealth,
                                    enabled = !state.isImportingSamsungHealth
                                ) {
                                    Text("Importar do Samsung Health (.zip / CSV)")
                                }
                            }
                        }
                    )
                }
                item {
                    HydrationSectionCard(
                        summary = null,
                        reference = HydrationReference(
                            targetMl = HydrationReference.DEFAULT_TARGET_ML,
                            isWeightBased = false,
                            referenceWeightKg = null
                        ),
                        freshness = HydrationFreshness(null, null, false),
                        windowDays = state.selectedWindow.days,
                        todayTotalMl = state.todayHydrationTotalMl,
                        todaySource = state.todayHydrationSource,
                        todayEntries = state.todayHydrationEntries,
                        zoneId = state.zoneId,
                        permissions = state.permissions,
                        onQuickAdd = onAddQuickHydration,
                        onOpenCustomDialog = { showCustomHydrationDialog = true },
                        onOpenDailyTotalDialog = { showDailyTotalDialog = true },
                        onDeleteEntry = onDeleteHydrationEntry
                    )
                }
            }
        } else {

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            // Cabeçalho / Barra de sincronização
            item {
                GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.md),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ÚLTIMA SINCRONIZAÇÃO",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = HealthFormatters.formatLastSync(state.lastSyncEpochMs, state.zoneId),
                                style = numeric.metricSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        GymSlutSecondaryButton(
                            onClick = onSyncNow,
                            enabled = !state.isSyncing && state.availability == HealthConnectAvailability.AVAILABLE
                        ) {
                            if (state.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Sync,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = if (state.isSyncing) " Sincronizando" else " Sincronizar",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            // Seletor global de janela (7d / 14d / 28d)
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    HealthWindowOption.entries.forEach { option ->
                        GymSlutFilterChip(
                            selected = state.selectedWindow == option,
                            onClick = { onSelectWindow(option) },
                            label = option.label
                        )
                    }
                }
            }

            // Card Principal — Sono (destaque)
            item {
                SleepSectionCard(
                    latest = insights.latestMetric,
                    summary = windowSummary,
                    windowDays = state.selectedWindow.days,
                    zoneId = state.zoneId,
                    permissions = state.permissions
                )
            }

            // Card — Passos (NEAT)
            item {
                StepsSectionCard(
                    summary = windowSummary,
                    windowDays = state.selectedWindow.days,
                    permissions = state.permissions
                )
            }

            // Card — Hidratação
            item {
                HydrationSectionCard(
                    summary = windowSummary,
                    reference = insights.hydrationReference,
                    freshness = insights.hydrationFreshness,
                    windowDays = state.selectedWindow.days,
                    todayTotalMl = state.todayHydrationTotalMl ?: windowSummary.todayHydrationMl,
                    todaySource = state.todayHydrationSource,
                    todayEntries = state.todayHydrationEntries,
                    zoneId = state.zoneId,
                    permissions = state.permissions,
                    onQuickAdd = onAddQuickHydration,
                    onOpenCustomDialog = { showCustomHydrationDialog = true },
                    onOpenDailyTotalDialog = { showDailyTotalDialog = true },
                    onDeleteEntry = onDeleteHydrationEntry
                )
            }

            // Card — Gasto e Atividade (visível quando houver registros)
            if (windowSummary.activityDaysCount > 0) {
                item {
                    ActivityEnergySectionCard(
                        summary = windowSummary,
                        windowDays = state.selectedWindow.days
                    )
                }
            }

            // Card — Frequência Cardíaca (visível quando houver registros)
            if (windowSummary.heartRateDaysCount > 0) {
                item {
                    HeartRateSectionCard(
                        summary = windowSummary,
                        windowDays = state.selectedWindow.days
                    )
                }
            }

            // Seção — Cruzamentos com sua Rotina
            item {
                Text(
                    text = "Cruzamentos com sua Rotina",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = spacing.xs)
                )
            }

            item {
                CorrelationsSection(
                    correlations = insights.correlations,
                    hydrationFreshness = insights.hydrationFreshness
                )
            }
        }
        }
    }

    if (showCustomHydrationDialog) {
        CustomHydrationDialog(
            defaultTimeText = state.defaultTimeText,
            onDismiss = { showCustomHydrationDialog = false },
            onConfirm = { volumeMl, timeText ->
                showCustomHydrationDialog = false
                onAddCustomHydration(volumeMl, timeText)
            }
        )
    }

    if (showDailyTotalDialog) {
        DailyTotalHydrationDialog(
            initialMl = state.todayHydrationTotalMl,
            onDismiss = { showDailyTotalDialog = false },
            onConfirm = { volumeMl ->
                showDailyTotalDialog = false
                onSetDailyTotalHydration(volumeMl)
            }
        )
    }

    if (state.pendingSamsungImport != null) {
        SamsungHealthImportSheet(
            preview = state.pendingSamsungImport,
            isImporting = state.isImportingSamsungHealth,
            onDismiss = onDismissSamsungHealthImport,
            onConfirm = onConfirmSamsungHealthImport
        )
    }
}

@Composable
private fun SleepSectionCard(
    latest: DailyHealthMetricEntity?,
    summary: HealthWindowSummary,
    windowDays: Int,
    zoneId: ZoneId,
    permissions: HealthPermissionsState
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography

    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Text(
                text = "SONO",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = HealthFormatters.formatDurationMinutes(latest?.sleepDurationMinutes),
                        style = numeric.metricLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val windowLabel = if (latest?.sleepStartEpochMs != null && latest.sleepEndEpochMs != null) {
                        "${HealthFormatters.formatTime(latest.sleepStartEpochMs, zoneId)} → ${
                            HealthFormatters.formatTime(latest.sleepEndEpochMs, zoneId)
                        }"
                    } else {
                        "Última noite registrada"
                    }
                    Text(
                        text = windowLabel,
                        style = numeric.metricSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "MÉDIA ${windowDays}D",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = HealthFormatters.formatDurationMinutes(summary.averageSleepMinutes?.roundToInt()),
                        style = numeric.metricMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            val hasStages = latest != null && (
                latest.sleepDeepMinutes != null ||
                    latest.sleepRemMinutes != null ||
                    latest.sleepLightMinutes != null ||
                    latest.sleepAwakeMinutes != null
                )
            if (hasStages) {
                SleepStagesBar(
                    deepMinutes = latest.sleepDeepMinutes ?: 0,
                    remMinutes = latest.sleepRemMinutes ?: 0,
                    lightMinutes = latest.sleepLightMinutes ?: 0,
                    awakeMinutes = latest.sleepAwakeMinutes ?: 0
                )
            } else {
                Text(
                    text = "Sem estágios detalhados para a última noite.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(
                thickness = spacing.hairline,
                color = MaterialTheme.colorScheme.outlineVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniMetric("≥ 7H", "${summary.adequateNightsCount} noites")
                MiniMetric("< 6H", "${summary.shortNightsCount} noites")
                MiniMetric(
                    "HORÁRIO MÉDIO",
                    "${HealthFormatters.formatMinuteOfDay(summary.averageBedtimeMinuteOfDay)} → ${
                        HealthFormatters.formatMinuteOfDay(summary.averageWakeTimeMinuteOfDay)
                    }"
                )
            }

            if (latest?.sleepScore != null || latest?.sleepEfficiencyPercent != null || summary.sleepScoreDaysCount > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MiniMetric("SCORE (NOITE)", latest?.sleepScore?.toString() ?: "—")
                    MiniMetric(
                        "SCORE (MÉDIA ${windowDays}D)",
                        summary.averageSleepScore?.roundToInt()?.toString() ?: "—"
                    )
                    MiniMetric(
                        "EFICIÊNCIA",
                        HealthFormatters.formatPercent(latest?.sleepEfficiencyPercent ?: summary.averageSleepEfficiencyPercent)
                    )
                }
            }

            val sleepPoints = summary.metrics.mapNotNull { entry ->
                entry.sleepDurationMinutes?.let {
                    HealthBarPoint(
                        epochDay = entry.dateEpochDay,
                        label = HealthFormatters.formatShortDate(entry.dateEpochDay),
                        value = it.toDouble()
                    )
                }
            }
            val sleepEmptyText = if (permissions.sleepGranted) {
                "Sem registros de sono no Health Connect nesta janela."
            } else {
                "Permissão de Sono não concedida no Health Connect."
            }
            HealthBarTrendChart(
                points = sleepPoints,
                referenceValue = 420.0,
                referenceLabel = "Ref. 7h",
                barColor = MaterialTheme.colorScheme.primary,
                emptyStateText = sleepEmptyText,
                a11ySummary = "Gráfico de sono dos últimos $windowDays dias com referência de 7 horas."
            )
        }
    }
}

@Composable
private fun StepsSectionCard(
    summary: HealthWindowSummary,
    windowDays: Int,
    permissions: HealthPermissionsState
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography

    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Text(
                text = "PASSOS (NEAT)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                MiniMetric("HOJE", HealthFormatters.formatSteps(summary.todaySteps))
                MiniMetric("MÉDIA ${windowDays}D", HealthFormatters.formatSteps(summary.averageSteps?.roundToInt()))
                MiniMetric("7D VS ANT.", HealthFormatters.formatSignedPercent(summary.stepsWeeklyDeltaPercent))
            }

            val points = summary.metrics.mapNotNull { entry ->
                entry.stepsCount?.let {
                    HealthBarPoint(
                        epochDay = entry.dateEpochDay,
                        label = HealthFormatters.formatShortDate(entry.dateEpochDay),
                        value = it.toDouble()
                    )
                }
            }
            val stepsEmptyText = if (permissions.stepsGranted) {
                "Sem registros de passos no Health Connect nesta janela."
            } else {
                "Permissão de Passos não concedida no Health Connect."
            }
            HealthBarTrendChart(
                points = points,
                barColor = MaterialTheme.colorScheme.secondary,
                emptyStateText = stepsEmptyText,
                a11ySummary = "Gráfico de passos diários dos últimos $windowDays dias."
            )
        }
    }
}

@Composable
private fun HydrationSectionCard(
    summary: HealthWindowSummary?,
    reference: HydrationReference,
    freshness: HydrationFreshness,
    windowDays: Int,
    todayTotalMl: Int?,
    todaySource: HydrationEntrySource?,
    todayEntries: List<HydrationEntryEntity>,
    zoneId: ZoneId,
    permissions: HealthPermissionsState,
    onQuickAdd: (Int) -> Unit,
    onOpenCustomDialog: () -> Unit,
    onOpenDailyTotalDialog: () -> Unit,
    onDeleteEntry: (Long) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val refLabel = if (reference.isWeightBased) {
        "Ref. ${HealthFormatters.formatHydrationLiters(reference.targetMl)} • 35 mL/kg"
    } else {
        "Ref. ${HealthFormatters.formatHydrationLiters(reference.targetMl)}"
    }

    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "HIDRATAÇÃO",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                todaySource?.let { source ->
                    Text(
                        text = "Fonte: ${source.labelPtBr}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (todaySource == HydrationEntrySource.IMPORTED_SAMSUNG_HEALTH) {
                Text(
                    text = "Registros importados têm prioridade sobre lançamentos manuais.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (freshness.isStale && freshness.daysSinceLastRecord != null) {
                Text(
                    text = "Dados de hidratação defasados (último registro há ${freshness.daysSinceLastRecord} dias).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                MiniMetric("HOJE", HealthFormatters.formatHydrationLiters(todayTotalMl))
                MiniMetric("MÉDIA ${windowDays}D", HealthFormatters.formatHydrationLiters(summary?.averageHydrationMl))
                MiniMetric("META ATINGIDA", "${summary?.hydrationTargetMetDaysCount ?: 0} dias")
            }
            Text(
                text = refLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                GymSlutSecondaryButton(
                    onClick = { onQuickAdd(250) },
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = "Registrar mais 250 mililitros de água" }
                ) {
                    Text("+250 mL")
                }
                GymSlutSecondaryButton(
                    onClick = { onQuickAdd(500) },
                    modifier = Modifier
                        .weight(1f)
                        .semantics { contentDescription = "Registrar mais 500 mililitros de água" }
                ) {
                    Text("+500 mL")
                }
                GymSlutSecondaryButton(
                    onClick = onOpenCustomDialog,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("+ Outro")
                }
            }
            GymSlutSecondaryButton(
                onClick = onOpenDailyTotalDialog,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Fechar total do dia")
            }

            if (todayEntries.isNotEmpty()) {
                HorizontalDivider(
                    thickness = spacing.hairline,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    todayEntries.forEach { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = HealthFormatters.formatHydrationMl(entry.volumeMl),
                                    style = numeric.metricSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val timeSuffix = entry.recordedAtEpochMs?.let {
                                    " • ${HealthFormatters.formatTime(it, zoneId)}"
                                }.orEmpty()
                                Text(
                                    text = "${entry.source.labelPtBr}$timeSuffix",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (entry.source.isManual) {
                                IconButton(
                                    onClick = { onDeleteEntry(entry.id) },
                                    modifier = Modifier.semantics {
                                        contentDescription = "Remover registro de ${HealthFormatters.formatHydrationMl(entry.volumeMl)}"
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (summary != null) {
                val points = summary.metrics.mapNotNull { entry ->
                    entry.hydrationMl?.let {
                        HealthBarPoint(
                            epochDay = entry.dateEpochDay,
                            label = HealthFormatters.formatShortDate(entry.dateEpochDay),
                            value = it.toDouble()
                        )
                    }
                }
                val hydrationEmptyText = if (permissions.hydrationGranted) {
                    "Sem registros de hidratação no Health Connect nesta janela (depende de um app que grave água no HC)."
                } else {
                    "Permissão de Hidratação não concedida no Health Connect."
                }
                HealthBarTrendChart(
                    points = points,
                    referenceValue = reference.targetMl.toDouble(),
                    referenceLabel = refLabel,
                    barColor = MaterialTheme.colorScheme.primary,
                    emptyStateText = hydrationEmptyText,
                    a11ySummary = "Gráfico de hidratação dos últimos $windowDays dias com referência de ${
                        HealthFormatters.formatHydrationLiters(reference.targetMl)
                    }."
                )
            }
        }
    }
}

@Composable
private fun CustomHydrationDialog(
    defaultTimeText: String,
    onDismiss: () -> Unit,
    onConfirm: (Int, String?) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    var volumeInput by remember { mutableStateOf("350") }
    var timeInput by remember { mutableStateOf(defaultTimeText) }
    val parsedVolume = volumeInput.trim().toIntOrNull()
    val isValidVolume = parsedVolume != null &&
        parsedVolume in HydrationEntrySource.MIN_VOLUME_ML..HydrationEntrySource.MAX_VOLUME_ML

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = "Registrar água",
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                GymSlutTextField(
                    value = volumeInput,
                    onValueChange = { volumeInput = it.filter(Char::isDigit) },
                    label = { Text("Volume (mL)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    errorText = if (volumeInput.isNotEmpty() && !isValidVolume) "Use entre 1 e 30.000 mL" else null
                )
                GymSlutTextField(
                    value = timeInput,
                    onValueChange = { timeInput = it },
                    label = { Text("Horário opcional (HH:mm)") },
                    placeholder = { Text("Ex.: 14:30") }
                )
            }
        },
        confirmButton = {
            GymSlutPrimaryButton(
                onClick = { parsedVolume?.let { onConfirm(it, timeInput.ifBlank { null }) } },
                enabled = isValidVolume
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            GymSlutTextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun DailyTotalHydrationDialog(
    initialMl: Int?,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    var volumeInput by remember { mutableStateOf(initialMl?.toString().orEmpty()) }
    val parsedVolume = volumeInput.trim().toIntOrNull()
    val isValidVolume = parsedVolume != null &&
        parsedVolume in HydrationEntrySource.MIN_VOLUME_ML..HydrationEntrySource.MAX_VOLUME_ML

    GymSlutDialog(
        onDismissRequest = onDismiss,
        title = "Fechar total do dia",
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(
                    text = "Salva o total completo do dia sem horários individuais. Uma importação futura do Samsung Health poderá sobrescrever este fechamento automaticamente.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                GymSlutTextField(
                    value = volumeInput,
                    onValueChange = { volumeInput = it.filter(Char::isDigit) },
                    label = { Text("Total do dia (mL)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    errorText = if (volumeInput.isNotEmpty() && !isValidVolume) "Use entre 1 e 30.000 mL" else null
                )
            }
        },
        confirmButton = {
            GymSlutPrimaryButton(
                onClick = { parsedVolume?.let(onConfirm) },
                enabled = isValidVolume
            ) {
                Text("Salvar total")
            }
        },
        dismissButton = {
            GymSlutTextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun ActivityEnergySectionCard(
    summary: HealthWindowSummary,
    windowDays: Int
) {
    val spacing = GymSlutTheme.spacing
    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Text(
                text = "GASTO E ATIVIDADE (ESTIMADO)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniMetric("ATIVO", HealthFormatters.formatKcal(summary.averageActiveCaloriesKcal))
                MiniMetric("BASAL", HealthFormatters.formatKcal(summary.averageRestCaloriesKcal))
                MiniMetric("TOTAL EST.", HealthFormatters.formatKcal(summary.averageTotalCaloriesKcal))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniMetric(
                    "TEMPO ATIVO",
                    HealthFormatters.formatDurationMinutes(summary.averageActiveTimeMinutes?.roundToInt())
                )
                MiniMetric(
                    "EXERCÍCIO",
                    HealthFormatters.formatDurationMinutes(summary.averageExerciseTimeMinutes?.roundToInt())
                )
                MiniMetric("7D VS ANT.", HealthFormatters.formatSignedPercent(summary.energyWeeklyDeltaPercent))
            }
            val points = summary.metrics.mapNotNull { entry ->
                entry.activeCaloriesKcal?.let {
                    HealthBarPoint(
                        epochDay = entry.dateEpochDay,
                        label = HealthFormatters.formatShortDate(entry.dateEpochDay),
                        value = it
                    )
                }
            }
            HealthBarTrendChart(
                points = points,
                barColor = MaterialTheme.colorScheme.secondary,
                emptyStateText = "Sem registros de gasto ativo nesta janela.",
                a11ySummary = "Gráfico de gasto calórico ativo estimado dos últimos $windowDays dias."
            )
            Text(
                text = "Valores estimados pelo wearable — use como tendência educativa, não como prescrição calórica.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HeartRateSectionCard(
    summary: HealthWindowSummary,
    windowDays: Int
) {
    val spacing = GymSlutTheme.spacing
    val latestMinHr = summary.metrics.lastOrNull { it.minHeartRateBpm != null }?.minHeartRateBpm
    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Text(
                text = "FREQUÊNCIA CARDÍACA",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniMetric("FC MÍN. (ÚLT.)", HealthFormatters.formatBpm(latestMinHr))
                MiniMetric("MÉDIA FC MÍN.", HealthFormatters.formatBpm(summary.averageMinHeartRateBpm?.roundToInt()))
                MiniMetric("FC MÉDIA", HealthFormatters.formatBpm(summary.averageMeanHeartRateBpm?.roundToInt()))
            }
            val points = summary.metrics.mapNotNull { entry ->
                entry.minHeartRateBpm?.let {
                    HealthBarPoint(
                        epochDay = entry.dateEpochDay,
                        label = HealthFormatters.formatShortDate(entry.dateEpochDay),
                        value = it.toDouble()
                    )
                }
            }
            HealthBarTrendChart(
                points = points,
                barColor = MaterialTheme.colorScheme.primary,
                emptyStateText = "Sem registros de frequência cardíaca nesta janela.",
                a11ySummary = "Gráfico de frequência cardíaca mínima diária dos últimos $windowDays dias."
            )
        }
    }
}

@Composable
private fun CorrelationsSection(
    correlations: HealthRoutineCorrelations,
    hydrationFreshness: HydrationFreshness
) {
    val spacing = GymSlutTheme.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        CorrelationCard(
            title = "Sono × Dieta",
            result = correlations.sleepVsDiet
        ) { data ->
            "Aderência ≥ 7h: ${HealthFormatters.formatPercent(data.adequateSleepAdherencePercent)} (${data.adequateSleepDays}d) • " +
                "< 6h: ${HealthFormatters.formatPercent(data.shortSleepAdherencePercent)} (${data.shortSleepDays}d)."
        }

        CorrelationCard(
            title = "Sono × Treinos",
            result = correlations.sleepVsWorkouts
        ) { data ->
            "Treinos após ≥ 7h: ${HealthFormatters.formatPercent(data.adequateSleepWorkoutRatePercent)} " +
                "(${data.adequateSleepWorkoutDays}/${data.adequateSleepDays}) • " +
                "< 6h: ${HealthFormatters.formatPercent(data.shortSleepWorkoutRatePercent)} " +
                "(${data.shortSleepWorkoutDays}/${data.shortSleepDays})."
        }

        CorrelationCard(
            title = "Sono × Oscilação de Peso",
            result = correlations.sleepVsWeightFluctuation
        ) { data ->
            "Variação média ≥ 7h: ${HealthFormatters.formatSignedKg(data.adequateSleepAverageDeltaKg)} (${data.adequateSleepPairs} pares) • " +
                "< 6h: ${HealthFormatters.formatSignedKg(data.shortSleepAverageDeltaKg)} (${data.shortSleepPairs} pares)."
        }

        CorrelationCard(
            title = "Passos (NEAT) × Peso",
            result = correlations.stepsVsWeight
        ) { data ->
            val weightText = data.weightWeeklyDeltaKg?.let {
                " • peso ${HealthFormatters.formatSignedKg(it)}/sem"
            }.orEmpty()
            "Últimos 7d: ${HealthFormatters.formatSteps(data.recentWeekAverageSteps.roundToInt())}/dia vs " +
                "${HealthFormatters.formatSteps(data.previousWeekAverageSteps.roundToInt())}/dia " +
                "(${HealthFormatters.formatSignedPercent(data.stepsDeltaPercent)})$weightText."
        }

        val staleSuffix = if (hydrationFreshness.isStale && hydrationFreshness.daysSinceLastRecord != null) {
            " • Atenção: dados de hidratação defasados (último registro há ${hydrationFreshness.daysSinceLastRecord} dias)."
        } else {
            ""
        }
        CorrelationCard(
            title = "Hidratação × Rotina",
            result = correlations.hydrationVsRoutine
        ) { data ->
            val dietPart = if (
                data.wellHydratedDietAdherencePercent != null &&
                data.lowHydrationDietAdherencePercent != null
            ) {
                " Dieta: ${HealthFormatters.formatPercent(data.wellHydratedDietAdherencePercent)} vs " +
                    "${HealthFormatters.formatPercent(data.lowHydrationDietAdherencePercent)}."
            } else {
                ""
            }
            "Treinos (≥ ${HealthFormatters.formatHydrationLiters(data.referenceMl)}): " +
                "${HealthFormatters.formatPercent(data.wellHydratedWorkoutRatePercent)} vs baixa: " +
                "${HealthFormatters.formatPercent(data.lowHydrationWorkoutRatePercent)}.$dietPart$staleSuffix"
        }
        CorrelationCard(
            title = "Gasto estimado × Tendência de peso",
            result = correlations.energyVsWeight
        ) { data ->
            val weightText = data.weightWeeklyDeltaKg?.let {
                " • peso ${HealthFormatters.formatSignedKg(it)}/sem"
            }.orEmpty()
            "Últimos 7d: ${HealthFormatters.formatKcal(data.recentWeekAverageTotalKcal)}/dia vs " +
                "${HealthFormatters.formatKcal(data.previousWeekAverageTotalKcal)}/dia " +
                "(${HealthFormatters.formatSignedPercent(data.energyDeltaPercent)})$weightText. " +
                "Contexto educativo (gasto estimado)."
        }
    }
}

@Composable
private fun <T> CorrelationCard(
    title: String,
    result: CorrelationResult<T>,
    formatAvailable: (T) -> String
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            when (result) {
                is CorrelationResult.Available -> Text(
                    text = formatAvailable(result.data),
                    style = numeric.metricSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                is CorrelationResult.InsufficientData -> Text(
                    text = result.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MiniMetric(label: String, value: String) {
    val numeric = GymSlutTheme.numericTypography
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = numeric.metricSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
