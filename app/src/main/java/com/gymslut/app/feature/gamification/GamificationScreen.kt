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
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutFilterChip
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
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    val snapshot = state.snapshot
    if (!state.isEnabled || snapshot == null) {
        GymSlutEmptyState(
            title = "Gamificação desativada",
            description = "Você pode reativar XP, níveis e streaks a qualquer momento nas Configurações.",
            modifier = Modifier.background(MaterialTheme.colorScheme.background),
            action = {
                GymSlutPrimaryButton(onClick = onOpenSettings) {
                    Text("Abrir Configurações")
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
            .background(MaterialTheme.colorScheme.background),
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
                    title = "Próximos marcos",
                    subtitle = "Mais perto de desbloquear"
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
                title = "Conquistas",
                subtitle = "$unlockedCount de ${snapshot.achievements.size} desbloqueadas"
            )
        }

        item(key = "achievements_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    items(AchievementStatusFilter.entries, key = { it.name }) { filter ->
                        GymSlutFilterChip(
                            selected = selectedStatus == filter,
                            onClick = { selectedStatusName = filter.name },
                            label = filter.labelPtBr
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    item(key = "cat_all") {
                        GymSlutFilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategoryName = null },
                            label = "Todas"
                        )
                    }
                    items(GamificationAchievementCategory.entries, key = { it.name }) { category ->
                        GymSlutFilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategoryName = category.name },
                            label = category.labelPtBr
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
                            text = "Nenhuma conquista neste filtro",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Ajuste o status ou a categoria para ver outras conquistas.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (selectedCategory == null) {
            groupedAchievements.forEach { group ->
                item(key = "group_${group.category.name}") {
                    AchievementCategoryHeader(
                        categoryLabel = group.category.labelPtBr,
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
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "Nível ${progress.level}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = progress.rankTier.labelPtBr,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                GymSlutStatusBadge(text = "${snapshot.todayXp}/${snapshot.todayCapXp} XP hoje")
            }

            LinearProgressIndicator(
                progress = { progress.progressFraction.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(MaterialTheme.shapes.small),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${snapshot.totalXp} XP total",
                    style = numeric.metricMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (progress.xpRequiredForNextLevel <= 0L) {
                        "Nível máximo"
                    } else {
                        "${progress.xpIntoLevel}/${progress.xpRequiredForNextLevel} XP para o nível ${progress.level + 1}"
                    },
                    style = numeric.metricSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Sequência & Constância",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StreakMetric(label = "Atual", value = "$currentDays d", numericStyle = numeric.metricLarge)
                StreakMetric(label = "Recorde", value = "$bestDays d", numericStyle = numeric.metricLarge)
                StreakMetric(label = "Dias ativos", value = "$activeDaysCount", numericStyle = numeric.metricLarge)
            }
            Text(
                text = "Dias de descanso do plano ativo preservam a sequência. A constância considera Treinos, Dieta e Gym Academy; medidas somam XP sem exigir pesagem diária.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(
                thickness = spacing.hairline,
                color = MaterialTheme.colorScheme.outlineVariant
            )

            Text(
                text = "Semanas consistentes (Seg–Dom)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            ConsistencySummaryRow(
                label = "Semanas firmes (≥ 3 treinos)",
                value = GamificationSummaryFormatter.formatWeekStreakSummary(
                    current = consistency.currentFirmWorkoutWeeks,
                    best = consistency.bestFirmWorkoutWeeks,
                    total = consistency.totalFirmWorkoutWeeks
                )
            )
            ConsistencySummaryRow(
                label = "Semanas ativas (≥ 5 dias)",
                value = GamificationSummaryFormatter.formatWeekStreakSummary(
                    current = consistency.currentActiveWeeks,
                    best = consistency.bestActiveWeeks,
                    total = consistency.totalActiveWeeks
                )
            )

            HorizontalDivider(
                thickness = spacing.hairline,
                color = MaterialTheme.colorScheme.outlineVariant
            )

            Text(
                text = "Dias por domínio",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            ConsistencySummaryRow(
                label = "Treinos",
                value = "${consistency.workoutDaysCount}"
            )
            ConsistencySummaryRow(
                label = "Dieta",
                value = GamificationSummaryFormatter.formatDietDaysSummary(
                    registeredDays = consistency.dietRegisteredDaysCount,
                    adherentDays = consistency.dietAdherentDaysCount
                )
            )
            ConsistencySummaryRow(
                label = "Medidas",
                value = "${consistency.bodyMeasurementDaysCount}"
            )
            ConsistencySummaryRow(
                label = "Gym Academy",
                value = "${consistency.academyStudyDaysCount}"
            )
            ConsistencySummaryRow(
                label = "Dias completos",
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
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = numeric.metricSmall,
            color = MaterialTheme.colorScheme.onSurface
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
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = numericStyle,
            color = MaterialTheme.colorScheme.onSurface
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
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "$unlockedCount/$totalCount",
            style = numeric.metricSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                text = "XP por domínio (hoje vs teto diário)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            domains.forEachIndexed { index, summary ->
                if (index > 0) {
                    HorizontalDivider(
                        thickness = spacing.hairline,
                        color = MaterialTheme.colorScheme.outlineVariant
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
                            text = summary.domain.labelPtBr,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${summary.todayXp}/${summary.dailyCapXp} XP hoje • ${summary.totalXp} XP total",
                            style = numeric.metricSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(MaterialTheme.shapes.extraSmall),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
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
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = achievement.titlePtBr,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (achievement.unlocked) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Text(
                        text = achievement.descriptionPtBr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${achievement.currentValue}/${achievement.targetValue}",
                    style = numeric.metricSmall,
                    color = if (achievement.unlocked) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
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
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )
        }
    }
}
