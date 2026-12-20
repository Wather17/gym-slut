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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutEmptyState
import com.gymslut.app.core.designsystem.components.GymSlutPrimaryButton
import com.gymslut.app.core.designsystem.components.GymSlutSectionHeader
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge
import com.gymslut.app.core.gamification.DomainXpSummary
import com.gymslut.app.core.gamification.GamificationAchievement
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

    val unlockedCount = snapshot.achievements.count { it.unlocked }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.lg)
    ) {
        item {
            LevelHeroCard(snapshot = snapshot)
        }

        item {
            StreakSummaryCard(
                currentDays = snapshot.streak.currentDays,
                bestDays = snapshot.streak.bestDays,
                activeDaysCount = snapshot.streak.activeDaysCount
            )
        }

        item {
            DomainXpBreakdownCard(domains = snapshot.domainSummaries)
        }

        item {
            GymSlutSectionHeader(
                title = "Conquistas",
                subtitle = "$unlockedCount de ${snapshot.achievements.size} desbloqueadas"
            )
        }

        items(snapshot.achievements, key = { it.id.name }) { achievement ->
            AchievementRowCard(achievement = achievement)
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
                    Text(
                        text = "Nível ${progress.level}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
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
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Sequência de consistência",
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
                text = "Dias de descanso do plano semanal ativo preservam a sequência sem contar como falta.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StreakMetric(
    label: String,
    value: String,
    numericStyle: androidx.compose.ui.text.TextStyle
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

    GymSlutCard(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md),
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
    }
}
