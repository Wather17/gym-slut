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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutLoadingState
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.health.HealthConnectAvailability
import com.gymslut.app.core.health.HydrationFreshness
import com.gymslut.app.core.health.HydrationReference
import com.gymslut.app.data.repository.SamsungHealthDomainSelection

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
    val locale = rememberAppLocale()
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
                .background(GymSlutTheme.colors.background)
                .padding(spacing.lg),
            contentAlignment = Alignment.TopCenter
        ) {
            GymSlutLoadingState(rows = 3)
        }
        return
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = GymSlutTheme.colors.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        val insights = state.insights
        val windowSummary = state.activeWindowSummary

        if (!state.hasAnyMetrics || insights == null || windowSummary == null) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(GymSlutTheme.colors.background),
                contentPadding = PaddingValues(spacing.lg),
                verticalArrangement = Arrangement.spacedBy(spacing.md)
            ) {
                item {
                    GymSlutEmptyState(
                        title = stringResource(R.string.health_empty_title),
                        description = stringResource(R.string.health_empty_description),
                        action = {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(spacing.sm),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (state.permissions.hasAnyDataPermission &&
                                    state.availability == HealthConnectAvailability.AVAILABLE
                                ) {
                                    GymSlutPrimaryButton(onClick = onSyncNow, enabled = !state.isSyncing) {
                                        Text(
                                            stringResource(
                                                if (state.isSyncing) R.string.health_syncing_ellipsis
                                                else R.string.health_sync_now
                                            )
                                        )
                                    }
                                } else {
                                    GymSlutPrimaryButton(onClick = onOpenSettings) {
                                        Text(stringResource(R.string.health_connect_in_settings))
                                    }
                                }
                                if (state.availability == HealthConnectAvailability.NOT_INSTALLED) {
                                    GymSlutSecondaryButton(onClick = onOpenHealthConnect) {
                                        Text(stringResource(R.string.health_install_hc))
                                    }
                                }
                                GymSlutTextButton(
                                    onClick = onImportSamsungHealth,
                                    enabled = !state.isImportingSamsungHealth
                                ) {
                                    Text(stringResource(R.string.health_import_samsung_button))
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
                .background(GymSlutTheme.colors.background),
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
                                text = stringResource(R.string.health_last_sync_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = GymSlutTheme.colors.onSurfaceVariant
                            )
                            Text(
                                text = HealthFormatters.formatLastSync(state.lastSyncEpochMs, state.zoneId, locale),
                                style = numeric.metricSmall,
                                color = GymSlutTheme.colors.onSurface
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
                                text = " " + stringResource(
                                    if (state.isSyncing) R.string.health_syncing
                                    else R.string.health_sync_short
                                ),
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
                    referenceToday = insights.today,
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
                    text = stringResource(R.string.health_correlations_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = GymSlutTheme.colors.onBackground,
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
internal fun MiniMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val numeric = GymSlutTheme.numericTypography
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = GymSlutTheme.colors.onSurfaceVariant
        )
        Text(
            text = value,
            style = numeric.metricSmall,
            color = GymSlutTheme.colors.onSurface
        )
    }
}
