package com.gymslut.app.feature.academy

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.R
import com.gymslut.app.core.academy.AcademyCategoryProgress
import com.gymslut.app.core.academy.AcademyIntervalFormatter
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutAccentCard
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSecondaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSectionHeader
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.locale.rememberAppLocale
import com.gymslut.app.data.local.localization.localizedLabel

@Composable
fun AcademyDashboardScreen(
    onStartStudy: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: AcademyDashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose {}
    }

    AcademyDashboardScreenContent(
        state = state,
        onStartStudy = onStartStudy,
        onOpenSettings = onOpenSettings,
        onRetrySync = viewModel::retrySync
    )
}

@Composable
internal fun AcademyDashboardScreenContent(
    state: AcademyDashboardUiState,
    onStartStudy: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetrySync: () -> Unit = {}
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val locale = rememberAppLocale()
    val stats = state.stats
    val resolvedError = state.errorMessageRes?.let { stringResource(it) } ?: state.errorMessage

    if (state.isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(GymSlutTheme.colors.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    if (resolvedError != null && stats.totalActiveCards == 0) {
        GymSlutEmptyState(
            title = stringResource(R.string.academy_dashboard_error_title),
            description = resolvedError,
            modifier = Modifier.background(GymSlutTheme.colors.background),
            action = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    GymSlutPrimaryButton(onClick = onRetrySync) {
                        Text(stringResource(R.string.action_retry))
                    }
                    GymSlutTextButton(onClick = onOpenSettings) {
                        Text(stringResource(R.string.academy_dashboard_open_settings))
                    }
                }
            }
        )
        return
    }

    if (stats.totalActiveCards == 0) {
        GymSlutEmptyState(
            title = stringResource(R.string.academy_dashboard_empty_title),
            description = stringResource(R.string.academy_dashboard_empty_description),
            modifier = Modifier.background(GymSlutTheme.colors.background),
            action = {
                GymSlutSecondaryButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(spacing.sm))
                    Text(stringResource(R.string.nav_academy_settings))
                }
            }
        )
        return
    }

    Scaffold(
        containerColor = GymSlutTheme.colors.background,
        contentWindowInsets = WindowInsets(0)
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(GymSlutTheme.colors.background),
            contentPadding = PaddingValues(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            if (resolvedError != null) {
                item {
                    GymSlutCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = GymSlutTheme.colors.error
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(spacing.md),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs)
                        ) {
                            Text(
                                text = resolvedError,
                                style = MaterialTheme.typography.bodySmall,
                                color = GymSlutTheme.colors.error
                            )
                            GymSlutTextButton(onClick = onRetrySync) {
                                Text(stringResource(R.string.academy_dashboard_retry_sync))
                            }
                        }
                    }
                }
            }

            item {
                val hasStudyWork = stats.totalStudyTodayCount > 0
                val badgeText = when {
                    stats.dueCount > 0 -> stringResource(R.string.academy_dashboard_badge_due)
                    stats.newAvailableToday > 0 -> stringResource(R.string.academy_dashboard_badge_new)
                    else -> stringResource(R.string.academy_dashboard_badge_up_to_date)
                }

                val cardContent: @Composable () -> Unit = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.md)
                    ) {
                        GymSlutStatusBadge(text = badgeText)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm)
                        ) {
                            DashboardMetricCell(
                                label = stringResource(R.string.academy_dashboard_metric_due),
                                value = stats.dueCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            DashboardMetricCell(
                                label = stringResource(R.string.academy_dashboard_metric_new_today),
                                value = stats.newAvailableToday.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            DashboardMetricCell(
                                label = stringResource(R.string.academy_dashboard_metric_learned),
                                value = stats.learnedCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (!state.nextWorkoutHint.isNullOrBlank()) {
                            Text(
                                text = stringResource(
                                    R.string.academy_dashboard_next_workout_hint,
                                    state.nextWorkoutHint
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = GymSlutTheme.colors.onSurfaceVariant
                            )
                        }

                        if (hasStudyWork) {
                            GymSlutPrimaryButton(
                                onClick = onStartStudy,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(spacing.xs))
                                Text(
                                    stringResource(
                                        R.string.academy_dashboard_study_now,
                                        stats.totalStudyTodayCount
                                    )
                                )
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.academy_dashboard_all_done_today),
                                style = MaterialTheme.typography.bodyMedium,
                                color = GymSlutTheme.colors.onSurfaceVariant
                            )
                        }

                        GymSlutSecondaryButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(spacing.sm))
                            Text(stringResource(R.string.nav_settings))
                        }
                    }
                }

                if (hasStudyWork) {
                    GymSlutAccentCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = GymSlutTheme.colors.surface,
                        contentColor = GymSlutTheme.colors.onSurface,
                        borderColor = GymSlutTheme.colors.primary
                    ) {
                        cardContent()
                    }
                } else {
                    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                        cardContent()
                    }
                }
            }

            item {
                GymSlutSectionHeader(
                    title = stringResource(R.string.academy_dashboard_retention_section_title),
                    subtitle = stringResource(R.string.academy_dashboard_retention_section_subtitle)
                )
            }

            item {
                GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.md)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics(mergeDescendants = true) {},
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = spacing.sm),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.academy_dashboard_desired_retention_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = GymSlutTheme.colors.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.academy_dashboard_desired_retention_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GymSlutTheme.colors.onSurfaceVariant
                                )
                            }
                            Text(
                                text = AcademyIntervalFormatter.formatPercentage(stats.desiredRetention),
                                style = numeric.metricMedium,
                                color = GymSlutTheme.colors.primary
                            )
                        }

                        HorizontalDivider(
                            thickness = spacing.hairline,
                            color = GymSlutTheme.colors.outlineVariant
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics(mergeDescendants = true) {},
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = spacing.sm),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.academy_dashboard_accuracy_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = GymSlutTheme.colors.onSurface
                                )
                                Text(
                                    text = if (stats.totalReviewCount == 0) {
                                        stringResource(R.string.academy_dashboard_accuracy_empty)
                                    } else {
                                        pluralStringResource(
                                            R.plurals.academy_dashboard_accuracy_summary,
                                            stats.totalReviewCount,
                                            stats.passedReviewCount,
                                            stats.totalReviewCount
                                        )
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GymSlutTheme.colors.onSurfaceVariant
                                )
                            }
                            Text(
                                text = stats.observedAccuracy?.let {
                                    AcademyIntervalFormatter.formatPercentage(it)
                                } ?: "—",
                                style = numeric.metricMedium,
                                color = GymSlutTheme.colors.onSurface
                            )
                        }
                    }
                }
            }

            if (stats.categoryProgress.isNotEmpty()) {
                item {
                    GymSlutSectionHeader(
                        title = stringResource(R.string.academy_dashboard_category_section_title),
                        subtitle = stringResource(R.string.academy_dashboard_category_section_subtitle)
                    )
                }

                items(stats.categoryProgress, key = { it.category.name }) { categoryItem ->
                    CategoryProgressCard(item = categoryItem, locale = locale)
                }
            }

            item {
                GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        Text(
                            text = stringResource(R.string.academy_dashboard_library_summary_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = GymSlutTheme.colors.onSurface
                        )
                        Text(
                            text = stringResource(
                                R.string.academy_dashboard_library_summary_body,
                                stats.totalActiveCards,
                                stats.learnedCount,
                                stats.learningCount,
                                stats.newTotalCount
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = GymSlutTheme.colors.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(
                                R.string.academy_dashboard_new_studied_today,
                                stats.newReviewedToday,
                                stats.dailyNewLimit
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = GymSlutTheme.colors.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardMetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val numeric = GymSlutTheme.numericTypography
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = numeric.metricLarge,
            color = GymSlutTheme.colors.onSurface,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = GymSlutTheme.colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CategoryProgressCard(
    item: AcademyCategoryProgress,
    locale: java.util.Locale
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val categoryLabel = item.category.localizedLabel(locale)
    val progressDesc = stringResource(
        R.string.academy_dashboard_category_cd,
        categoryLabel,
        item.learnedCount,
        item.totalCount,
        item.dueCount
    )
    GymSlutCard(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = progressDesc
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = categoryLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = GymSlutTheme.colors.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${item.learnedCount}/${item.totalCount}",
                    style = numeric.metricSmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
            }
            LinearProgressIndicator(
                progress = { item.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = GymSlutTheme.colors.primary,
                trackColor = GymSlutTheme.colors.surfaceContainerHighest,
                gapSize = 0.dp,
                drawStopIndicator = {}
            )
            Text(
                text = stringResource(
                    R.string.academy_dashboard_category_breakdown,
                    item.dueCount,
                    item.learningCount,
                    item.newCount
                ),
                style = MaterialTheme.typography.labelSmall,
                color = GymSlutTheme.colors.onSurfaceVariant
            )
        }
    }
}
