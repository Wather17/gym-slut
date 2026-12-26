package com.gymslut.app.feature.health

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutDialog
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutLoadingState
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
import java.time.LocalDate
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

internal fun resolveLastLoggedSleepEntry(
    latest: DailyHealthMetricEntity?,
    windowMetrics: List<DailyHealthMetricEntity>,
    referenceToday: LocalDate
): DailyHealthMetricEntity? {
    val todayEpochDay = referenceToday.toEpochDay()
    return latest?.takeIf { it.dateEpochDay == todayEpochDay && it.sleepDurationMinutes != null }
        ?: windowMetrics
            .filter { it.dateEpochDay <= todayEpochDay && it.sleepDurationMinutes != null }
            .maxByOrNull { it.dateEpochDay }
        ?: latest?.takeIf { it.dateEpochDay <= todayEpochDay && it.sleepDurationMinutes != null }
}

@Composable
private fun SleepSectionCard(
    latest: DailyHealthMetricEntity?,
    summary: HealthWindowSummary,
    referenceToday: LocalDate,
    windowDays: Int,
    zoneId: ZoneId,
    permissions: HealthPermissionsState
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val locale = rememberAppLocale()
    val lastLoggedSleep = resolveLastLoggedSleepEntry(
        latest = latest,
        windowMetrics = summary.metrics,
        referenceToday = referenceToday
    )
    val shortDateSuffix = lastLoggedSleep
        ?.takeIf { it.dateEpochDay != referenceToday.toEpochDay() }
        ?.let { HealthFormatters.formatShortDate(it.dateEpochDay, locale) }

    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Text(
                text = stringResource(R.string.health_sleep_title),
                style = MaterialTheme.typography.labelMedium,
                color = GymSlutTheme.colors.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = HealthFormatters.formatDurationMinutes(lastLoggedSleep?.sleepDurationMinutes),
                        style = numeric.metricLarge,
                        color = GymSlutTheme.colors.onSurface
                    )
                    val windowLabel = if (lastLoggedSleep?.sleepStartEpochMs != null && lastLoggedSleep.sleepEndEpochMs != null) {
                        val timeRange = "${HealthFormatters.formatTime(lastLoggedSleep.sleepStartEpochMs, zoneId)} → ${
                            HealthFormatters.formatTime(lastLoggedSleep.sleepEndEpochMs, zoneId)
                        }"
                        if (shortDateSuffix != null) "$timeRange · $shortDateSuffix" else timeRange
                    } else if (shortDateSuffix != null) {
                        stringResource(R.string.health_sleep_last_night_dated, shortDateSuffix)
                    } else {
                        stringResource(R.string.health_sleep_last_night)
                    }
                    Text(
                        text = windowLabel,
                        style = numeric.metricSmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = stringResource(R.string.health_average_window_label, windowDays),
                        style = MaterialTheme.typography.labelSmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                    Text(
                        text = HealthFormatters.formatDurationMinutes(summary.averageSleepMinutes?.roundToInt()),
                        style = numeric.metricMedium,
                        color = GymSlutTheme.colors.onSurface
                    )
                }
            }

            val hasStages = lastLoggedSleep != null && (
                lastLoggedSleep.sleepDeepMinutes != null ||
                    lastLoggedSleep.sleepRemMinutes != null ||
                    lastLoggedSleep.sleepLightMinutes != null ||
                    lastLoggedSleep.sleepAwakeMinutes != null
                )
            if (hasStages) {
                SleepStagesBar(
                    deepMinutes = lastLoggedSleep.sleepDeepMinutes ?: 0,
                    remMinutes = lastLoggedSleep.sleepRemMinutes ?: 0,
                    lightMinutes = lastLoggedSleep.sleepLightMinutes ?: 0,
                    awakeMinutes = lastLoggedSleep.sleepAwakeMinutes ?: 0
                )
            } else {
                Text(
                    text = stringResource(R.string.health_sleep_no_stages),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
            }

            HorizontalDivider(
                thickness = spacing.hairline,
                color = GymSlutTheme.colors.outlineVariant
            )

            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    MiniMetric(
                        label = stringResource(R.string.health_sleep_gte_7h),
                        value = pluralStringResource(
                            R.plurals.health_nights_count,
                            summary.adequateNightsCount,
                            summary.adequateNightsCount
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    MiniMetric(
                        label = stringResource(R.string.health_sleep_lt_6h),
                        value = pluralStringResource(
                            R.plurals.health_nights_count,
                            summary.shortNightsCount,
                            summary.shortNightsCount
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                val efficiencyPercent = lastLoggedSleep?.sleepEfficiencyPercent ?: summary.averageSleepEfficiencyPercent
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    MiniMetric(
                        label = stringResource(R.string.health_sleep_avg_schedule),
                        value = "${HealthFormatters.formatMinuteOfDay(summary.averageBedtimeMinuteOfDay)} → ${
                            HealthFormatters.formatMinuteOfDay(summary.averageWakeTimeMinuteOfDay)
                        }",
                        modifier = Modifier.weight(1f)
                    )
                    if (efficiencyPercent != null) {
                        MiniMetric(
                            label = stringResource(R.string.health_sleep_efficiency),
                            value = HealthFormatters.formatPercent(efficiencyPercent),
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                if (lastLoggedSleep?.sleepScore != null || summary.sleepScoreDaysCount > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                    ) {
                        MiniMetric(
                            label = stringResource(R.string.health_sleep_score_night),
                            value = lastLoggedSleep?.sleepScore?.toString() ?: "—",
                            modifier = Modifier.weight(1f)
                        )
                        MiniMetric(
                            label = stringResource(R.string.health_sleep_score_avg, windowDays),
                            value = summary.averageSleepScore?.roundToInt()?.toString() ?: "—",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            val sleepPoints = summary.metrics.mapNotNull { entry ->
                entry.sleepDurationMinutes?.let {
                    HealthBarPoint(
                        epochDay = entry.dateEpochDay,
                        label = HealthFormatters.formatShortDate(entry.dateEpochDay, locale),
                        value = it.toDouble()
                    )
                }
            }
            val sleepEmptyText = stringResource(
                if (permissions.sleepGranted) R.string.health_sleep_empty_hc
                else R.string.health_sleep_no_permission
            )
            HealthBarTrendChart(
                points = sleepPoints,
                referenceValue = 420.0,
                referenceLabel = stringResource(R.string.health_sleep_ref_7h),
                barColor = GymSlutTheme.colors.primary,
                emptyStateText = sleepEmptyText,
                a11ySummary = stringResource(R.string.health_sleep_chart_a11y, windowDays)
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
    val locale = rememberAppLocale()

    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Text(
                text = stringResource(R.string.health_steps_title),
                style = MaterialTheme.typography.labelMedium,
                color = GymSlutTheme.colors.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                MiniMetric(
                    stringResource(R.string.health_today_upper),
                    HealthFormatters.formatSteps(summary.todaySteps, locale)
                )
                MiniMetric(
                    stringResource(R.string.health_average_window_label, windowDays),
                    HealthFormatters.formatSteps(summary.averageSteps?.roundToInt(), locale)
                )
                MiniMetric(
                    stringResource(R.string.health_delta_7d_vs_prev),
                    HealthFormatters.formatSignedPercent(summary.stepsWeeklyDeltaPercent)
                )
            }

            val points = summary.metrics.mapNotNull { entry ->
                entry.stepsCount?.let {
                    HealthBarPoint(
                        epochDay = entry.dateEpochDay,
                        label = HealthFormatters.formatShortDate(entry.dateEpochDay, locale),
                        value = it.toDouble()
                    )
                }
            }
            val stepsEmptyText = stringResource(
                if (permissions.stepsGranted) R.string.health_steps_empty_hc
                else R.string.health_steps_no_permission
            )
            HealthBarTrendChart(
                points = points,
                barColor = GymSlutTheme.colors.secondary,
                emptyStateText = stepsEmptyText,
                a11ySummary = stringResource(R.string.health_steps_chart_a11y, windowDays)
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
    val locale = rememberAppLocale()
    val refLabel = if (reference.isWeightBased) {
        stringResource(
            R.string.health_hydration_ref_weight,
            HealthFormatters.formatHydrationLiters(reference.targetMl, locale)
        )
    } else {
        stringResource(
            R.string.health_hydration_ref,
            HealthFormatters.formatHydrationLiters(reference.targetMl, locale)
        )
    }
    val add250Cd = stringResource(R.string.health_hydration_add_250_cd)
    val add500Cd = stringResource(R.string.health_hydration_add_500_cd)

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
                    text = stringResource(R.string.health_hydration_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = GymSlutTheme.colors.primary
                )
                todaySource?.let { source ->
                    Text(
                        text = stringResource(
                            R.string.health_hydration_source_label,
                            stringResource(source.labelRes())
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                }
            }
            if (todaySource == HydrationEntrySource.IMPORTED_SAMSUNG_HEALTH) {
                Text(
                    text = stringResource(R.string.health_hydration_imported_priority_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
            }
            if (freshness.isStale && freshness.daysSinceLastRecord != null) {
                Text(
                    text = pluralStringResource(
                        R.plurals.health_hydration_stale_note,
                        freshness.daysSinceLastRecord.toInt(),
                        freshness.daysSinceLastRecord.toInt()
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                MiniMetric(
                    stringResource(R.string.health_today_upper),
                    HealthFormatters.formatHydrationLiters(todayTotalMl, locale)
                )
                MiniMetric(
                    stringResource(R.string.health_average_window_label, windowDays),
                    HealthFormatters.formatHydrationLiters(summary?.averageHydrationMl, locale)
                )
                val targetMetDays = summary?.hydrationTargetMetDaysCount ?: 0
                MiniMetric(
                    stringResource(R.string.health_hydration_target_met),
                    pluralStringResource(R.plurals.health_days_count, targetMetDays, targetMetDays)
                )
            }
            Text(
                text = refLabel,
                style = MaterialTheme.typography.bodySmall,
                color = GymSlutTheme.colors.onSurfaceVariant
            )

            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    GymSlutSecondaryButton(
                        onClick = { onQuickAdd(250) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("hydration_btn_250")
                            .semantics { contentDescription = add250Cd }
                    ) {
                        Text(
                            text = stringResource(R.string.health_hydration_add_250),
                            textAlign = TextAlign.Center
                        )
                    }
                    GymSlutSecondaryButton(
                        onClick = { onQuickAdd(500) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("hydration_btn_500")
                            .semantics { contentDescription = add500Cd }
                    ) {
                        Text(
                            text = stringResource(R.string.health_hydration_add_500),
                            textAlign = TextAlign.Center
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
                        onClick = onOpenCustomDialog,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("hydration_btn_other")
                    ) {
                        Text(
                            text = stringResource(R.string.health_hydration_add_other),
                            textAlign = TextAlign.Center
                        )
                    }
                    GymSlutSecondaryButton(
                        onClick = onOpenDailyTotalDialog,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("hydration_btn_total")
                    ) {
                        Text(
                            text = stringResource(R.string.health_hydration_close_daily_total),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            if (todayEntries.isNotEmpty()) {
                HorizontalDivider(
                    thickness = spacing.hairline,
                    color = GymSlutTheme.colors.outlineVariant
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
                                    text = HealthFormatters.formatHydrationMl(entry.volumeMl, locale),
                                    style = numeric.metricSmall,
                                    color = GymSlutTheme.colors.onSurface
                                )
                                val timeSuffix = entry.recordedAtEpochMs?.let {
                                    " • ${HealthFormatters.formatTime(it, zoneId)}"
                                }.orEmpty()
                                Text(
                                    text = "${stringResource(entry.source.labelRes())}$timeSuffix",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GymSlutTheme.colors.onSurfaceVariant
                                )
                            }
                            if (entry.source.isManual) {
                                val deleteCd = stringResource(
                                    R.string.health_hydration_delete_entry_cd,
                                    HealthFormatters.formatHydrationMl(entry.volumeMl, locale)
                                )
                                IconButton(
                                    onClick = { onDeleteEntry(entry.id) },
                                    modifier = Modifier.semantics {
                                        contentDescription = deleteCd
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = null,
                                        tint = GymSlutTheme.colors.onSurfaceVariant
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
                            label = HealthFormatters.formatShortDate(entry.dateEpochDay, locale),
                            value = it.toDouble()
                        )
                    }
                }
                val hydrationEmptyText = stringResource(
                    if (permissions.hydrationGranted) R.string.health_hydration_empty_hc
                    else R.string.health_hydration_no_permission
                )
                HealthBarTrendChart(
                    points = points,
                    referenceValue = reference.targetMl.toDouble(),
                    referenceLabel = refLabel,
                    barColor = GymSlutTheme.colors.primary,
                    emptyStateText = hydrationEmptyText,
                    a11ySummary = stringResource(
                        R.string.health_hydration_chart_a11y,
                        windowDays,
                        HealthFormatters.formatHydrationLiters(reference.targetMl, locale)
                    )
                )
            }
        }
    }
}

private fun HydrationEntrySource.labelRes(): Int = when (this) {
    HydrationEntrySource.IMPORTED_SAMSUNG_HEALTH -> R.string.health_hydration_source_imported
    HydrationEntrySource.MANUAL_DAILY_TOTAL -> R.string.health_hydration_source_daily_total
    HydrationEntrySource.MANUAL_LOG -> R.string.health_hydration_source_manual
    HydrationEntrySource.HEALTH_CONNECT -> R.string.health_hydration_source_hc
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
        title = stringResource(R.string.health_hydration_dialog_custom_title),
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                GymSlutTextField(
                    value = volumeInput,
                    onValueChange = { volumeInput = it.filter(Char::isDigit) },
                    label = { Text(stringResource(R.string.health_hydration_dialog_volume_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    errorText = if (volumeInput.isNotEmpty() && !isValidVolume) {
                        stringResource(R.string.health_hydration_dialog_volume_error)
                    } else null
                )
                GymSlutTextField(
                    value = timeInput,
                    onValueChange = { timeInput = it },
                    label = { Text(stringResource(R.string.health_hydration_dialog_time_label)) },
                    placeholder = { Text(stringResource(R.string.health_hydration_dialog_time_placeholder)) }
                )
            }
        },
        confirmButton = {
            GymSlutPrimaryButton(
                onClick = { parsedVolume?.let { onConfirm(it, timeInput.ifBlank { null }) } },
                enabled = isValidVolume
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            GymSlutTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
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
        title = stringResource(R.string.health_hydration_dialog_total_title),
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(
                    text = stringResource(R.string.health_hydration_dialog_total_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
                GymSlutTextField(
                    value = volumeInput,
                    onValueChange = { volumeInput = it.filter(Char::isDigit) },
                    label = { Text(stringResource(R.string.health_hydration_dialog_total_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    errorText = if (volumeInput.isNotEmpty() && !isValidVolume) {
                        stringResource(R.string.health_hydration_dialog_volume_error)
                    } else null
                )
            }
        },
        confirmButton = {
            GymSlutPrimaryButton(
                onClick = { parsedVolume?.let(onConfirm) },
                enabled = isValidVolume
            ) {
                Text(stringResource(R.string.health_hydration_dialog_total_save))
            }
        },
        dismissButton = {
            GymSlutTextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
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
    val locale = rememberAppLocale()
    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Text(
                text = stringResource(R.string.health_activity_title),
                style = MaterialTheme.typography.labelMedium,
                color = GymSlutTheme.colors.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniMetric(
                    stringResource(R.string.health_activity_active),
                    HealthFormatters.formatKcal(summary.averageActiveCaloriesKcal, locale)
                )
                MiniMetric(
                    stringResource(R.string.health_activity_basal),
                    HealthFormatters.formatKcal(summary.averageRestCaloriesKcal, locale)
                )
                MiniMetric(
                    stringResource(R.string.health_activity_total_est),
                    HealthFormatters.formatKcal(summary.averageTotalCaloriesKcal, locale)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniMetric(
                    stringResource(R.string.health_activity_active_time),
                    HealthFormatters.formatDurationMinutes(summary.averageActiveTimeMinutes?.roundToInt())
                )
                MiniMetric(
                    stringResource(R.string.health_activity_exercise),
                    HealthFormatters.formatDurationMinutes(summary.averageExerciseTimeMinutes?.roundToInt())
                )
                MiniMetric(
                    stringResource(R.string.health_delta_7d_vs_prev),
                    HealthFormatters.formatSignedPercent(summary.energyWeeklyDeltaPercent)
                )
            }
            val points = summary.metrics.mapNotNull { entry ->
                entry.activeCaloriesKcal?.let {
                    HealthBarPoint(
                        epochDay = entry.dateEpochDay,
                        label = HealthFormatters.formatShortDate(entry.dateEpochDay, locale),
                        value = it
                    )
                }
            }
            HealthBarTrendChart(
                points = points,
                barColor = GymSlutTheme.colors.secondary,
                emptyStateText = stringResource(R.string.health_activity_empty),
                a11ySummary = stringResource(R.string.health_activity_chart_a11y, windowDays)
            )
            Text(
                text = stringResource(R.string.health_activity_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = GymSlutTheme.colors.onSurfaceVariant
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
    val locale = rememberAppLocale()
    val latestMinHr = summary.metrics.lastOrNull { it.minHeartRateBpm != null }?.minHeartRateBpm
    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Text(
                text = stringResource(R.string.health_hr_title),
                style = MaterialTheme.typography.labelMedium,
                color = GymSlutTheme.colors.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniMetric(
                    stringResource(R.string.health_hr_min_latest),
                    HealthFormatters.formatBpm(latestMinHr)
                )
                MiniMetric(
                    stringResource(R.string.health_hr_min_avg),
                    HealthFormatters.formatBpm(summary.averageMinHeartRateBpm?.roundToInt())
                )
                MiniMetric(
                    stringResource(R.string.health_hr_mean),
                    HealthFormatters.formatBpm(summary.averageMeanHeartRateBpm?.roundToInt())
                )
            }
            val points = summary.metrics.mapNotNull { entry ->
                entry.minHeartRateBpm?.let {
                    HealthBarPoint(
                        epochDay = entry.dateEpochDay,
                        label = HealthFormatters.formatShortDate(entry.dateEpochDay, locale),
                        value = it.toDouble()
                    )
                }
            }
            HealthBarTrendChart(
                points = points,
                barColor = GymSlutTheme.colors.primary,
                emptyStateText = stringResource(R.string.health_hr_empty),
                a11ySummary = stringResource(R.string.health_hr_chart_a11y, windowDays)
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
    val locale = rememberAppLocale()
    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
        CorrelationCard(
            title = stringResource(R.string.health_corr_sleep_diet_title),
            result = correlations.sleepVsDiet
        ) { data ->
            stringResource(
                R.string.health_corr_sleep_diet_body,
                HealthFormatters.formatPercent(data.adequateSleepAdherencePercent),
                data.adequateSleepDays,
                HealthFormatters.formatPercent(data.shortSleepAdherencePercent),
                data.shortSleepDays
            )
        }

        CorrelationCard(
            title = stringResource(R.string.health_corr_sleep_workouts_title),
            result = correlations.sleepVsWorkouts
        ) { data ->
            stringResource(
                R.string.health_corr_sleep_workouts_body,
                HealthFormatters.formatPercent(data.adequateSleepWorkoutRatePercent),
                data.adequateSleepWorkoutDays,
                data.adequateSleepDays,
                HealthFormatters.formatPercent(data.shortSleepWorkoutRatePercent),
                data.shortSleepWorkoutDays,
                data.shortSleepDays
            )
        }

        CorrelationCard(
            title = stringResource(R.string.health_corr_sleep_weight_title),
            result = correlations.sleepVsWeightFluctuation
        ) { data ->
            stringResource(
                R.string.health_corr_sleep_weight_body,
                HealthFormatters.formatSignedKg(data.adequateSleepAverageDeltaKg, locale),
                data.adequateSleepPairs,
                HealthFormatters.formatSignedKg(data.shortSleepAverageDeltaKg, locale),
                data.shortSleepPairs
            )
        }

        CorrelationCard(
            title = stringResource(R.string.health_corr_steps_weight_title),
            result = correlations.stepsVsWeight
        ) { data ->
            val weightText = data.weightWeeklyDeltaKg?.let {
                stringResource(
                    R.string.health_corr_weight_weekly_suffix,
                    HealthFormatters.formatSignedKg(it, locale)
                )
            }.orEmpty()
            stringResource(
                R.string.health_corr_steps_weight_body,
                HealthFormatters.formatSteps(data.recentWeekAverageSteps.roundToInt(), locale),
                HealthFormatters.formatSteps(data.previousWeekAverageSteps.roundToInt(), locale),
                HealthFormatters.formatSignedPercent(data.stepsDeltaPercent),
                weightText
            )
        }

        val staleSuffix = if (hydrationFreshness.isStale && hydrationFreshness.daysSinceLastRecord != null) {
            pluralStringResource(
                R.plurals.health_corr_hydration_stale_suffix,
                hydrationFreshness.daysSinceLastRecord.toInt(),
                hydrationFreshness.daysSinceLastRecord.toInt()
            )
        } else {
            ""
        }
        CorrelationCard(
            title = stringResource(R.string.health_corr_hydration_title),
            result = correlations.hydrationVsRoutine
        ) { data ->
            val dietPart = if (
                data.wellHydratedDietAdherencePercent != null &&
                data.lowHydrationDietAdherencePercent != null
            ) {
                stringResource(
                    R.string.health_corr_hydration_diet_part,
                    HealthFormatters.formatPercent(data.wellHydratedDietAdherencePercent),
                    HealthFormatters.formatPercent(data.lowHydrationDietAdherencePercent)
                )
            } else {
                ""
            }
            stringResource(
                R.string.health_corr_hydration_body,
                HealthFormatters.formatHydrationLiters(data.referenceMl, locale),
                HealthFormatters.formatPercent(data.wellHydratedWorkoutRatePercent),
                HealthFormatters.formatPercent(data.lowHydrationWorkoutRatePercent),
                dietPart,
                staleSuffix
            )
        }
        CorrelationCard(
            title = stringResource(R.string.health_corr_energy_weight_title),
            result = correlations.energyVsWeight
        ) { data ->
            val weightText = data.weightWeeklyDeltaKg?.let {
                stringResource(
                    R.string.health_corr_weight_weekly_suffix,
                    HealthFormatters.formatSignedKg(it, locale)
                )
            }.orEmpty()
            stringResource(
                R.string.health_corr_energy_weight_body,
                HealthFormatters.formatKcal(data.recentWeekAverageTotalKcal, locale),
                HealthFormatters.formatKcal(data.previousWeekAverageTotalKcal, locale),
                HealthFormatters.formatSignedPercent(data.energyDeltaPercent),
                weightText
            )
        }
    }
}

@Composable
private fun <T> CorrelationCard(
    title: String,
    result: CorrelationResult<T>,
    formatAvailable: @Composable (T) -> String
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
                color = GymSlutTheme.colors.onSurface
            )
            when (result) {
                is CorrelationResult.Available -> Text(
                    text = formatAvailable(result.data),
                    style = numeric.metricSmall,
                    color = GymSlutTheme.colors.onSurface
                )
                is CorrelationResult.InsufficientData -> Text(
                    text = result.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MiniMetric(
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
