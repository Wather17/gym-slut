package com.gymslut.app.feature.gamification

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutAccentCard
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutLoadingState
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSectionHeader
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.designsystem.components.GymSlutTextButton
import com.gymslut.app.core.designsystem.components.gymSlutSegmentedButtonColors
import com.gymslut.app.core.gamification.DomainXpSummary
import com.gymslut.app.core.gamification.GamificationAchievement
import com.gymslut.app.core.gamification.GamificationAchievementCategory
import com.gymslut.app.core.gamification.GamificationConsistencyStats
import com.gymslut.app.core.gamification.GamificationSnapshot

/**
 * Sub-abas internas da tela de XP & Gamificação.
 */
enum class GamificationTab(@StringRes val labelRes: Int) {
    OVERVIEW(R.string.gamification_tab_overview),
    CONSISTENCY(R.string.gamification_tab_consistency),
    ACHIEVEMENTS(R.string.gamification_tab_achievements)
}

@Composable
fun GamificationScreen(
    onOpenSettings: () -> Unit = {},
    viewModel: GamificationViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        viewModel.refreshDate()
        onPauseOrDispose {}
    }

    GamificationScreenContent(
        state = state,
        onOpenSettings = onOpenSettings
    )
}

@Composable
internal fun GamificationScreenContent(
    state: GamificationUiState,
    onOpenSettings: () -> Unit = {},
    initialTab: GamificationTab = GamificationTab.OVERVIEW
) {
    val spacing = GymSlutTheme.spacing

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

    val snapshot = state.snapshot
    if (!state.isEnabled || snapshot == null) {
        GymSlutEmptyState(
            title = stringResource(R.string.gamification_disabled_title),
            description = stringResource(R.string.gamification_disabled_description),
            modifier = Modifier.background(GymSlutTheme.colors.background),
            action = {
                GymSlutPrimaryButton(onClick = onOpenSettings) {
                    Text(stringResource(R.string.gamification_open_settings))
                }
            }
        )
        return
    }

    var selectedTab by rememberSaveable { mutableStateOf(initialTab) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GymSlutTheme.colors.background)
    ) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.sm)
        ) {
            GamificationTab.entries.forEachIndexed { index, tab ->
                SegmentedButton(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = GamificationTab.entries.size
                    ),
                    colors = gymSlutSegmentedButtonColors()
                ) {
                    Text(
                        text = stringResource(tab.labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        when (selectedTab) {
            GamificationTab.OVERVIEW -> GamificationOverviewTab(
                snapshot = snapshot,
                onOpenConsistency = { selectedTab = GamificationTab.CONSISTENCY },
                onOpenAchievements = { selectedTab = GamificationTab.ACHIEVEMENTS }
            )
            GamificationTab.CONSISTENCY -> GamificationConsistencyTab(snapshot = snapshot)
            GamificationTab.ACHIEVEMENTS -> GamificationAchievementsTab(snapshot = snapshot)
        }
    }
}

@Composable
private fun GamificationOverviewTab(
    snapshot: GamificationSnapshot,
    onOpenConsistency: () -> Unit,
    onOpenAchievements: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    val unlockedCount = snapshot.achievements.count { it.unlocked }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = spacing.lg, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.lg)
    ) {
        item(key = "level_hero") {
            LevelHeroCard(snapshot = snapshot)
        }

        item(key = "quick_metrics") {
            QuickMetricsStrip(
                currentStreakDays = snapshot.streak.currentDays,
                bestStreakDays = snapshot.streak.bestDays,
                unlockedCount = unlockedCount,
                totalAchievements = snapshot.achievements.size,
                onOpenConsistency = onOpenConsistency,
                onOpenAchievements = onOpenAchievements
            )
        }

        if (snapshot.nextMilestones.isNotEmpty()) {
            item(key = "next_milestones_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GymSlutSectionHeader(
                        title = stringResource(R.string.gamification_next_milestones_title),
                        subtitle = stringResource(R.string.gamification_next_milestones_subtitle),
                        modifier = Modifier.weight(1f)
                    )
                    GymSlutTextButton(onClick = onOpenAchievements) {
                        Text(stringResource(R.string.gamification_see_all_achievements))
                    }
                }
            }
            items(
                items = snapshot.nextMilestones,
                key = { "next_${it.id.name}" }
            ) { achievement ->
                AchievementRowCard(achievement = achievement)
            }
        }

        item(key = "link_consistency") {
            ConsistencyShortcutCard(onClick = onOpenConsistency)
        }
    }
}

@Composable
private fun GamificationConsistencyTab(snapshot: GamificationSnapshot) {
    val spacing = GymSlutTheme.spacing

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = spacing.lg, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.md)
    ) {
        item(key = "daily_streak") {
            DailyStreakCard(
                currentDays = snapshot.streak.currentDays,
                bestDays = snapshot.streak.bestDays,
                activeDaysCount = snapshot.streak.activeDaysCount
            )
        }
        item(key = "iso_weeks") {
            IsoWeeksCard(consistency = snapshot.consistency)
        }
        item(key = "domain_xp") {
            DomainXpBreakdownCard(domains = snapshot.domainSummaries)
        }
        item(key = "days_by_domain") {
            DaysByDomainCard(consistency = snapshot.consistency)
        }
    }
}

@Composable
private fun GamificationAchievementsTab(snapshot: GamificationSnapshot) {
    val spacing = GymSlutTheme.spacing
    var selectedStatusName by rememberSaveable { mutableStateOf(AchievementStatusFilter.ALL.name) }
    var selectedCategoryName by rememberSaveable { mutableStateOf<String?>(null) }

    val selectedStatus = AchievementStatusFilter.entries.find { it.name == selectedStatusName }
        ?: AchievementStatusFilter.ALL
    val selectedCategory = selectedCategoryName?.let { name ->
        GamificationAchievementCategory.entries.find { it.name == name }
    }

    val unlockedCount = snapshot.achievements.count { it.unlocked }
    val filteredAchievements = GamificationAchievementFilter.filter(
        achievements = snapshot.achievements,
        statusFilter = selectedStatus,
        categoryFilter = selectedCategory
    )
    val groupedAchievements = if (selectedCategory == null) {
        GamificationAchievementFilter.groupByCategory(filteredAchievements)
    } else {
        emptyList()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = spacing.lg, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.md)
    ) {
        item(key = "achievements_summary") {
            AchievementsSummaryCard(
                unlockedCount = unlockedCount,
                totalCount = snapshot.achievements.size
            )
        }

        item(key = "achievements_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    items(AchievementStatusFilter.entries, key = { it.name }) { filter ->
                        GymSlutFilterChip(
                            selected = selectedStatus == filter,
                            onClick = { selectedStatusName = filter.name },
                            label = stringResource(filter.labelRes)
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    item(key = "cat_all") {
                        GymSlutFilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategoryName = null },
                            label = stringResource(R.string.gamification_filter_category_all)
                        )
                    }
                    items(GamificationAchievementCategory.entries, key = { it.name }) { category ->
                        GymSlutFilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategoryName = category.name },
                            label = stringResource(category.labelRes())
                        )
                    }
                }
            }
        }

        if (filteredAchievements.isEmpty()) {
            item(key = "achievements_empty") {
                GymSlutCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.gamification_filter_empty_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = GymSlutTheme.colors.onSurface
                        )
                        Text(
                            text = stringResource(R.string.gamification_filter_empty_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = GymSlutTheme.colors.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (selectedCategory == null) {
            groupedAchievements.forEach { group ->
                item(key = "group_${group.category.name}") {
                    AchievementCategoryHeader(
                        categoryLabel = stringResource(group.category.labelRes()),
                        unlockedCount = group.unlockedCount,
                        totalCount = group.totalCount
                    )
                }
                items(
                    items = group.achievements,
                    key = { it.id.name }
                ) { achievement ->
                    AchievementRowCard(achievement = achievement)
                }
            }
        } else {
            items(
                items = filteredAchievements,
                key = { it.id.name }
            ) { achievement ->
                AchievementRowCard(achievement = achievement)
            }
        }
    }
}

@Composable
private fun LevelHeroCard(snapshot: GamificationSnapshot) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val progress = snapshot.levelProgress
    val nextRank = GamificationSummaryFormatter.nextRankTier(progress.level)

    GymSlutAccentCard(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        borderColor = GymSlutTheme.colors.primary,
        containerColor = GymSlutTheme.colors.surface
    ) {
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EmojiEvents,
                        contentDescription = null,
                        tint = GymSlutTheme.colors.primary
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.gamification_level_label, progress.level),
                            style = MaterialTheme.typography.headlineSmall,
                            color = GymSlutTheme.colors.onSurface
                        )
                        Text(
                            text = stringResource(progress.rankTier.labelRes()),
                            style = MaterialTheme.typography.labelMedium,
                            color = GymSlutTheme.colors.onSurfaceVariant
                        )
                    }
                }
                GymSlutStatusBadge(
                    text = stringResource(
                        R.string.gamification_xp_today_badge,
                        snapshot.todayXp,
                        snapshot.todayCapXp
                    )
                )
            }

            Text(
                text = stringResource(R.string.gamification_xp_total, snapshot.totalXp),
                style = numeric.metricLarge,
                color = GymSlutTheme.colors.onSurface
            )

            LinearProgressIndicator(
                progress = { progress.progressFraction.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(MaterialTheme.shapes.small),
                color = GymSlutTheme.colors.primary,
                trackColor = GymSlutTheme.colors.surfaceContainerHighest
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (progress.xpRequiredForNextLevel <= 0L) {
                        stringResource(R.string.gamification_level_max)
                    } else {
                        stringResource(
                            R.string.gamification_xp_to_next_level,
                            progress.xpIntoLevel,
                            progress.xpRequiredForNextLevel,
                            progress.level + 1
                        )
                    },
                    style = numeric.metricSmall,
                    color = GymSlutTheme.colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (nextRank != null) {
                    Text(
                        text = stringResource(
                            R.string.gamification_next_rank,
                            stringResource(nextRank.labelRes()),
                            nextRank.minLevel
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickMetricsStrip(
    currentStreakDays: Int,
    bestStreakDays: Int,
    unlockedCount: Int,
    totalAchievements: Int,
    onOpenConsistency: () -> Unit,
    onOpenAchievements: () -> Unit
) {
    val spacing = GymSlutTheme.spacing
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.sm)
    ) {
        QuickMetricTile(
            label = stringResource(R.string.gamification_quick_streak),
            value = stringResource(R.string.gamification_streak_days_short, currentStreakDays),
            onClick = onOpenConsistency,
            modifier = Modifier.weight(1f)
        )
        QuickMetricTile(
            label = stringResource(R.string.gamification_quick_best),
            value = stringResource(R.string.gamification_streak_days_short, bestStreakDays),
            onClick = onOpenConsistency,
            modifier = Modifier.weight(1f)
        )
        QuickMetricTile(
            label = stringResource(R.string.gamification_quick_achievements),
            value = stringResource(
                R.string.gamification_achievements_ratio,
                unlockedCount,
                totalAchievements
            ),
            onClick = onOpenAchievements,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun QuickMetricTile(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val cd = stringResource(R.string.gamification_quick_metric_cd, label, value)
    GymSlutCard(
        onClick = onClick,
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = cd
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = GymSlutTheme.colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = numeric.metricMedium,
                color = GymSlutTheme.colors.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ConsistencyShortcutCard(onClick: () -> Unit) {
    val spacing = GymSlutTheme.spacing
    GymSlutCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.gamification_link_consistency_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = GymSlutTheme.colors.onSurface
                )
                Text(
                    text = stringResource(R.string.gamification_link_consistency_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = GymSlutTheme.colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DailyStreakCard(
    currentDays: Int,
    bestDays: Int,
    activeDaysCount: Int
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography

    GymSlutCard(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.LocalFireDepartment,
                    contentDescription = null,
                    tint = GymSlutTheme.colors.primary
                )
                Text(
                    text = stringResource(R.string.gamification_streak_card_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = GymSlutTheme.colors.onSurface
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StreakMetric(
                    label = stringResource(R.string.gamification_streak_current),
                    value = stringResource(R.string.gamification_streak_days_short, currentDays),
                    numericStyle = numeric.metricLarge
                )
                StreakMetric(
                    label = stringResource(R.string.gamification_streak_best),
                    value = stringResource(R.string.gamification_streak_days_short, bestDays),
                    numericStyle = numeric.metricLarge
                )
                StreakMetric(
                    label = stringResource(R.string.gamification_streak_active_days),
                    value = "$activeDaysCount",
                    numericStyle = numeric.metricLarge
                )
            }
            Text(
                text = stringResource(R.string.gamification_streak_explanation),
                style = MaterialTheme.typography.bodySmall,
                color = GymSlutTheme.colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun IsoWeeksCard(consistency: GamificationConsistencyStats) {
    val spacing = GymSlutTheme.spacing
    GymSlutCard(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Text(
                text = stringResource(R.string.gamification_consistent_weeks_title),
                style = MaterialTheme.typography.titleMedium,
                color = GymSlutTheme.colors.onSurface
            )
            ConsistencyStackedMetricRow(
                label = stringResource(R.string.gamification_firm_weeks_label),
                value = stringResource(
                    R.string.gamification_week_streak_summary,
                    consistency.currentFirmWorkoutWeeks,
                    consistency.bestFirmWorkoutWeeks,
                    consistency.totalFirmWorkoutWeeks
                )
            )
            HorizontalDivider(
                thickness = spacing.hairline,
                color = GymSlutTheme.colors.outlineVariant
            )
            ConsistencyStackedMetricRow(
                label = stringResource(R.string.gamification_active_weeks_label),
                value = stringResource(
                    R.string.gamification_week_streak_summary,
                    consistency.currentActiveWeeks,
                    consistency.bestActiveWeeks,
                    consistency.totalActiveWeeks
                )
            )
        }
    }
}

@Composable
private fun DaysByDomainCard(consistency: GamificationConsistencyStats) {
    val spacing = GymSlutTheme.spacing
    GymSlutCard(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Text(
                text = stringResource(R.string.gamification_days_by_domain_title),
                style = MaterialTheme.typography.titleMedium,
                color = GymSlutTheme.colors.onSurface
            )
            ConsistencySummaryRow(
                label = stringResource(R.string.gamification_domain_workout),
                value = "${consistency.workoutDaysCount}"
            )
            HorizontalDivider(
                thickness = spacing.hairline,
                color = GymSlutTheme.colors.outlineVariant
            )
            ConsistencySummaryRow(
                label = stringResource(R.string.gamification_domain_diet),
                value = stringResource(
                    R.string.gamification_diet_days_summary,
                    consistency.dietRegisteredDaysCount,
                    consistency.dietAdherentDaysCount
                )
            )
            HorizontalDivider(
                thickness = spacing.hairline,
                color = GymSlutTheme.colors.outlineVariant
            )
            ConsistencySummaryRow(
                label = stringResource(R.string.gamification_domain_body_measurement),
                value = "${consistency.bodyMeasurementDaysCount}"
            )
            HorizontalDivider(
                thickness = spacing.hairline,
                color = GymSlutTheme.colors.outlineVariant
            )
            ConsistencySummaryRow(
                label = stringResource(R.string.gamification_domain_academy),
                value = "${consistency.academyStudyDaysCount}"
            )
            HorizontalDivider(
                thickness = spacing.hairline,
                color = GymSlutTheme.colors.outlineVariant
            )
            ConsistencySummaryRow(
                label = stringResource(R.string.gamification_complete_days_label),
                value = "${consistency.completeDaysCount}",
                highlight = true
            )
        }
    }
}

@Composable
private fun AchievementsSummaryCard(
    unlockedCount: Int,
    totalCount: Int
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val fraction = if (totalCount > 0) (unlockedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f) else 0f
    val percentage = GamificationSummaryFormatter.unlockedPercentage(unlockedCount, totalCount)

    GymSlutCard(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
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
                Text(
                    text = pluralStringResource(
                        R.plurals.gamification_achievements_unlocked_subtitle,
                        totalCount,
                        unlockedCount,
                        totalCount
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = GymSlutTheme.colors.onSurface
                )
                Text(
                    text = stringResource(R.string.gamification_achievements_percentage, percentage),
                    style = numeric.metricSmall,
                    color = GymSlutTheme.colors.primary
                )
            }
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(MaterialTheme.shapes.extraSmall),
                color = GymSlutTheme.colors.primary,
                trackColor = GymSlutTheme.colors.surfaceContainerHighest
            )
        }
    }
}

@Composable
private fun ConsistencyStackedMetricRow(
    label: String,
    value: String
) {
    val numeric = GymSlutTheme.numericTypography
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = GymSlutTheme.colors.onSurfaceVariant
        )
        Text(
            text = value,
            style = numeric.metricSmall,
            color = GymSlutTheme.colors.onSurface
        )
    }
}

@Composable
private fun ConsistencySummaryRow(
    label: String,
    value: String,
    highlight: Boolean = false
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (highlight) GymSlutTheme.colors.onSurface else GymSlutTheme.colors.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = numeric.metricSmall,
            color = if (highlight) GymSlutTheme.colors.primary else GymSlutTheme.colors.onSurface
        )
    }
}

@Composable
private fun StreakMetric(
    label: String,
    value: String,
    numericStyle: TextStyle
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = GymSlutTheme.colors.onSurfaceVariant
        )
        Text(
            text = value,
            style = numericStyle,
            color = GymSlutTheme.colors.onSurface
        )
    }
}

@Composable
private fun AchievementCategoryHeader(
    categoryLabel: String,
    unlockedCount: Int,
    totalCount: Int
) {
    val numeric = GymSlutTheme.numericTypography
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = GymSlutTheme.spacing.xs)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = categoryLabel,
            style = MaterialTheme.typography.titleSmall,
            color = GymSlutTheme.colors.onSurface
        )
        Text(
            text = stringResource(R.string.gamification_achievements_ratio, unlockedCount, totalCount),
            style = numeric.metricSmall,
            color = GymSlutTheme.colors.onSurfaceVariant
        )
    }
}

@Composable
private fun DomainXpBreakdownCard(domains: List<DomainXpSummary>) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography

    GymSlutCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            Text(
                text = stringResource(R.string.gamification_xp_by_domain_title),
                style = MaterialTheme.typography.titleMedium,
                color = GymSlutTheme.colors.onSurface
            )
            domains.forEachIndexed { index, summary ->
                if (index > 0) {
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = GymSlutTheme.colors.outlineVariant
                    )
                }
                val fraction = if (summary.dailyCapXp > 0) {
                    (summary.todayXp.toFloat() / summary.dailyCapXp.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val capReached = summary.dailyCapXp > 0 && summary.todayXp >= summary.dailyCapXp
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {},
                    verticalArrangement = Arrangement.spacedBy(spacing.xs)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(summary.domain.labelRes()),
                            style = MaterialTheme.typography.titleSmall,
                            color = GymSlutTheme.colors.onSurface
                        )
                        Text(
                            text = stringResource(
                                R.string.gamification_domain_xp_summary,
                                summary.todayXp,
                                summary.dailyCapXp,
                                summary.totalXp
                            ),
                            style = numeric.metricSmall,
                            color = GymSlutTheme.colors.onSurfaceVariant
                        )
                    }
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(MaterialTheme.shapes.extraSmall),
                        color = if (capReached) GymSlutTheme.colors.primary else GymSlutTheme.colors.onSurface,
                        trackColor = GymSlutTheme.colors.surfaceContainerHighest
                    )
                }
            }
        }
    }
}

@Composable
private fun AchievementRowCard(achievement: GamificationAchievement) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val progressFraction = if (achievement.targetValue > 0) {
        (achievement.currentValue.toFloat() / achievement.targetValue.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    GymSlutCard(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (achievement.unlocked) {
                        Icons.Outlined.CheckCircle
                    } else {
                        Icons.Outlined.Lock
                    },
                    contentDescription = null,
                    tint = if (achievement.unlocked) {
                        GymSlutTheme.colors.primary
                    } else {
                        GymSlutTheme.colors.onSurfaceVariant
                    }
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(achievement.id.titleRes()),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (achievement.unlocked) {
                            GymSlutTheme.colors.onSurface
                        } else {
                            GymSlutTheme.colors.onSurfaceVariant
                        }
                    )
                    Text(
                        text = stringResource(achievement.id.descriptionRes()),
                        style = MaterialTheme.typography.bodySmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                }
                Text(
                    text = stringResource(
                        R.string.gamification_achievements_ratio,
                        achievement.currentValue,
                        achievement.targetValue
                    ),
                    style = numeric.metricSmall,
                    color = if (achievement.unlocked) {
                        GymSlutTheme.colors.primary
                    } else {
                        GymSlutTheme.colors.onSurfaceVariant
                    }
                )
            }
            LinearProgressIndicator(
                progress = { progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(MaterialTheme.shapes.extraSmall),
                color = if (achievement.unlocked) {
                    GymSlutTheme.colors.primary
                } else {
                    GymSlutTheme.colors.onSurfaceVariant
                },
                trackColor = GymSlutTheme.colors.surfaceContainerHighest
            )
        }
    }
}
