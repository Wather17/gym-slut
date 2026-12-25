package com.gymslut.app.feature.gamification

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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
import com.gymslut.app.core.designsystem.components.GymSlutLoadingState
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSectionHeader
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.gamification.DomainXpSummary
import com.gymslut.app.core.gamification.GamificationAchievement
import com.gymslut.app.core.gamification.GamificationAchievementCategory
import com.gymslut.app.core.gamification.GamificationConsistencyStats
import com.gymslut.app.core.gamification.GamificationSnapshot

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
    onOpenSettings: () -> Unit = {}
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
        modifier = Modifier
            .fillMaxSize()
            .background(GymSlutTheme.colors.background),
        contentPadding = PaddingValues(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.lg)
    ) {
        item(key = "level_hero") {
            LevelHeroCard(snapshot = snapshot)
        }

        item(key = "streak_consistency") {
            StreakSummaryCard(
                currentDays = snapshot.streak.currentDays,
                bestDays = snapshot.streak.bestDays,
                activeDaysCount = snapshot.streak.activeDaysCount,
                consistency = snapshot.consistency
            )
        }

        item(key = "domain_xp") {
            DomainXpBreakdownCard(domains = snapshot.domainSummaries)
        }

        if (snapshot.nextMilestones.isNotEmpty()) {
            item(key = "next_milestones_header") {
                GymSlutSectionHeader(
                    title = stringResource(R.string.gamification_next_milestones_title),
                    subtitle = stringResource(R.string.gamification_next_milestones_subtitle)
                )
            }
            items(
                items = snapshot.nextMilestones,
                key = { "next_${it.id.name}" }
            ) { achievement ->
                AchievementRowCard(achievement = achievement)
            }
        }

        item(key = "achievements_header") {
            GymSlutSectionHeader(
                title = stringResource(R.string.gamification_achievements_title),
                subtitle = pluralStringResource(
                    R.plurals.gamification_achievements_unlocked_subtitle,
                    snapshot.achievements.size,
                    unlockedCount,
                    snapshot.achievements.size
                )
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
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.gamification_xp_total, snapshot.totalXp),
                    style = numeric.metricMedium,
                    color = GymSlutTheme.colors.onSurface
                )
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
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StreakSummaryCard(
    currentDays: Int,
    bestDays: Int,
    activeDaysCount: Int,
    consistency: GamificationConsistencyStats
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
                    text = stringResource(R.string.gamification_streak_section_title),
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

            HorizontalDivider(
                thickness = spacing.hairline,
                color = GymSlutTheme.colors.outlineVariant
            )

            Text(
                text = stringResource(R.string.gamification_consistent_weeks_title),
                style = MaterialTheme.typography.labelLarge,
                color = GymSlutTheme.colors.onSurface
            )
            ConsistencySummaryRow(
                label = stringResource(R.string.gamification_firm_weeks_label),
                value = stringResource(
                    R.string.gamification_week_streak_summary,
                    consistency.currentFirmWorkoutWeeks,
                    consistency.bestFirmWorkoutWeeks,
                    consistency.totalFirmWorkoutWeeks
                )
            )
            ConsistencySummaryRow(
                label = stringResource(R.string.gamification_active_weeks_label),
                value = stringResource(
                    R.string.gamification_week_streak_summary,
                    consistency.currentActiveWeeks,
                    consistency.bestActiveWeeks,
                    consistency.totalActiveWeeks
                )
            )

            HorizontalDivider(
                thickness = spacing.hairline,
                color = GymSlutTheme.colors.outlineVariant
            )

            Text(
                text = stringResource(R.string.gamification_days_by_domain_title),
                style = MaterialTheme.typography.labelLarge,
                color = GymSlutTheme.colors.onSurface
            )
            ConsistencySummaryRow(
                label = stringResource(R.string.gamification_domain_workout),
                value = "${consistency.workoutDaysCount}"
            )
            ConsistencySummaryRow(
                label = stringResource(R.string.gamification_domain_diet),
                value = stringResource(
                    R.string.gamification_diet_days_summary,
                    consistency.dietRegisteredDaysCount,
                    consistency.dietAdherentDaysCount
                )
            )
            ConsistencySummaryRow(
                label = stringResource(R.string.gamification_domain_body_measurement),
                value = "${consistency.bodyMeasurementDaysCount}"
            )
            ConsistencySummaryRow(
                label = stringResource(R.string.gamification_domain_academy),
                value = "${consistency.academyStudyDaysCount}"
            )
            ConsistencySummaryRow(
                label = stringResource(R.string.gamification_complete_days_label),
                value = "${consistency.completeDaysCount}"
            )
        }
    }
}

@Composable
private fun ConsistencySummaryRow(
    label: String,
    value: String
) {
    val numeric = GymSlutTheme.numericTypography
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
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
            text = "$unlockedCount/$totalCount",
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
                        color = GymSlutTheme.colors.primary,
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
                    text = "${achievement.currentValue}/${achievement.targetValue}",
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
