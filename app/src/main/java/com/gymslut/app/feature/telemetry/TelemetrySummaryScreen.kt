package com.gymslut.app.feature.telemetry

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutLoadingState
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutSubTabBar
import com.gymslut.app.core.designsystem.components.GymSlutSubTabBarMode
import com.gymslut.app.core.designsystem.components.GymSlutSubTabItem
import com.gymslut.app.core.telemetry.TelemetryEventSummary
import com.gymslut.app.core.telemetry.TelemetryFeatureGroup
import com.gymslut.app.core.telemetry.TelemetryFeatureSummary
import com.gymslut.app.core.telemetry.TelemetryUsageStatus
import com.gymslut.app.core.telemetry.TelemetryWindow

private val DisplayWindows = listOf(
    TelemetryWindow.DAYS_30 to R.string.telemetry_window_30,
    TelemetryWindow.DAYS_90 to R.string.telemetry_window_90,
    TelemetryWindow.DAYS_180 to R.string.telemetry_window_180,
    TelemetryWindow.ALL_TIME to R.string.telemetry_window_all
)

@Composable
fun TelemetrySummaryScreen(
    viewModel: TelemetrySummaryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TelemetrySummaryScreenContent(
        state = state,
        onSelectWindow = viewModel::selectWindow,
        onToggleGroup = viewModel::toggleGroupExpanded
    )
}

@Composable
fun TelemetrySummaryScreenContent(
    state: TelemetrySummaryUiState,
    onSelectWindow: (TelemetryWindow) -> Unit,
    onToggleGroup: (TelemetryFeatureGroup) -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val colors = GymSlutTheme.colors

    if (state.isLoading) {
        GymSlutLoadingState(rows = 4)
        return
    }

    val report = state.report
    if (report == null || state.totalStoredEvents == 0) {
        GymSlutEmptyState(
            title = stringResource(R.string.telemetry_empty_title),
            description = stringResource(R.string.telemetry_empty_description)
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        GymSlutSubTabBar(
            items = DisplayWindows.map { (window, labelRes) ->
                GymSlutSubTabItem(id = window.name, label = stringResource(labelRes))
            },
            selectedId = state.selectedWindow.name,
            onSelect = { id ->
                DisplayWindows.firstOrNull { it.first.name == id }?.let { onSelectWindow(it.first) }
            },
            mode = GymSlutSubTabBarMode.SEGMENTED,
            modifier = Modifier.padding(horizontal = spacing.lg, vertical = spacing.sm)
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(
                start = spacing.lg,
                top = spacing.xs,
                end = spacing.lg,
                bottom = spacing.xl
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            if (!state.collectionEnabled) {
                item(key = "paused_notice") {
                    GymSlutCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = colors.secondaryContainer,
                        borderColor = colors.outline
                    ) {
                        Text(
                            text = stringResource(R.string.telemetry_collection_paused_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSecondaryContainer,
                            modifier = Modifier.padding(spacing.md)
                        )
                    }
                }
            }

            item(key = "kpi_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    TelemetryKpiCard(
                        label = stringResource(R.string.telemetry_kpi_events),
                        value = report.totalEvents.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryKpiCard(
                        label = stringResource(R.string.telemetry_kpi_active_days),
                        value = report.totalActiveDays.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryKpiCard(
                        label = stringResource(R.string.telemetry_kpi_unused),
                        value = report.unusedFeatureCount.toString(),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            val sortedGroups = report.featureSummaries.sortedWith(
                compareByDescending<TelemetryFeatureSummary> { it.distinctActiveDays }
                    .thenByDescending { it.count }
                    .thenBy { it.featureGroup.ordinal }
            )

            items(items = sortedGroups, key = { it.featureGroup.name }) { groupSummary ->
                val expanded = groupSummary.featureGroup in state.expandedGroups
                TelemetryGroupCard(
                    summary = groupSummary,
                    expanded = expanded,
                    onClick = { onToggleGroup(groupSummary.featureGroup) }
                )
            }
        }
    }
}

@Composable
private fun TelemetryKpiCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val spacing = GymSlutTheme.spacing
    val colors = GymSlutTheme.colors
    val numeric = GymSlutTheme.numericTypography
    GymSlutCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            Text(
                text = value,
                style = numeric.metricLarge,
                color = colors.onSurface,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TelemetryGroupCard(
    summary: TelemetryFeatureSummary,
    expanded: Boolean,
    onClick: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val colors = GymSlutTheme.colors
    val numeric = GymSlutTheme.numericTypography

    GymSlutCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xxs)
                ) {
                    Text(
                        text = stringResource(summary.featureGroup.labelRes()),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = stringResource(
                            R.string.telemetry_meta_days_count,
                            summary.count,
                            summary.distinctActiveDays
                        ),
                        style = numeric.metricSmall,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        text = formatLastUsed(summary.daysSinceLastUse),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
                TelemetryStatusBadge(status = summary.status)
            }

            if (expanded) {
                HorizontalDivider(color = colors.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    summary.events.forEach { eventSummary ->
                        TelemetryEventRow(summary = eventSummary)
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryEventRow(summary: TelemetryEventSummary) {
    val colors = GymSlutTheme.colors
    val numeric = GymSlutTheme.numericTypography
    val spacing = GymSlutTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = spacing.xxs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = spacing.sm)
        ) {
            Text(
                text = summary.eventType.storageKey,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = formatLastUsed(summary.daysSinceLastUse),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
        Text(
            text = summary.count.toString(),
            style = numeric.metricMedium,
            color = colors.onSurface
        )
    }
}

@Composable
private fun TelemetryStatusBadge(status: TelemetryUsageStatus) {
    val colors = GymSlutTheme.colors
    val isHighlighted = status == TelemetryUsageStatus.FREQUENT
    GymSlutStatusBadge(
        text = stringResource(status.labelRes()),
        containerColor = if (isHighlighted) colors.primaryContainer else colors.secondaryContainer,
        contentColor = if (isHighlighted) colors.onPrimaryContainer else colors.onSecondaryContainer,
        borderColor = if (isHighlighted) colors.primary else colors.outline
    )
}

@Composable
private fun formatLastUsed(daysSinceLastUse: Long?): String = when (daysSinceLastUse) {
    null -> stringResource(R.string.telemetry_meta_last_used_never)
    0L -> stringResource(R.string.telemetry_meta_last_used_today)
    else -> stringResource(R.string.telemetry_meta_last_used_days, daysSinceLastUse.toInt())
}

@StringRes
private fun TelemetryUsageStatus.labelRes(): Int = when (this) {
    TelemetryUsageStatus.FREQUENT -> R.string.telemetry_status_frequent
    TelemetryUsageStatus.OCCASIONAL -> R.string.telemetry_status_occasional
    TelemetryUsageStatus.RARE -> R.string.telemetry_status_rare
    TelemetryUsageStatus.UNUSED -> R.string.telemetry_status_unused
    TelemetryUsageStatus.TOO_EARLY -> R.string.telemetry_status_too_early
}

@StringRes
private fun TelemetryFeatureGroup.labelRes(): Int = when (this) {
    TelemetryFeatureGroup.CORE_APP -> R.string.telemetry_group_core_app
    TelemetryFeatureGroup.TODAY -> R.string.telemetry_group_today
    TelemetryFeatureGroup.ACTIVE_WORKOUT -> R.string.telemetry_group_active_workout
    TelemetryFeatureGroup.PLANS -> R.string.telemetry_group_plans
    TelemetryFeatureGroup.CATALOG -> R.string.telemetry_group_catalog
    TelemetryFeatureGroup.ACADEMY -> R.string.telemetry_group_academy
    TelemetryFeatureGroup.MEALS -> R.string.telemetry_group_meals
    TelemetryFeatureGroup.SHOPPING -> R.string.telemetry_group_shopping
    TelemetryFeatureGroup.BUDGET -> R.string.telemetry_group_budget
    TelemetryFeatureGroup.FOOD_CATALOG -> R.string.telemetry_group_food_catalog
    TelemetryFeatureGroup.HISTORY -> R.string.telemetry_group_history
    TelemetryFeatureGroup.BODY_MEASUREMENTS -> R.string.telemetry_group_body_measurements
    TelemetryFeatureGroup.HEALTH_HYDRATION -> R.string.telemetry_group_health_hydration
    TelemetryFeatureGroup.GAMIFICATION -> R.string.telemetry_group_gamification
    TelemetryFeatureGroup.REMINDERS -> R.string.telemetry_group_reminders
    TelemetryFeatureGroup.BACKUP_CLOUD -> R.string.telemetry_group_backup_cloud
    TelemetryFeatureGroup.SETTINGS -> R.string.telemetry_group_settings
}
