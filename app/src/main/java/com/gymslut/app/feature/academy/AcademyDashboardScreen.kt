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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
    val stats = state.stats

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

    if (state.errorMessage != null && stats.totalActiveCards == 0) {
        GymSlutEmptyState(
            title = "Não foi possível carregar a Gym Academy",
            description = state.errorMessage,
            modifier = Modifier.background(MaterialTheme.colorScheme.background),
            action = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    GymSlutPrimaryButton(onClick = onRetrySync) {
                        Text("Tentar novamente")
                    }
                    GymSlutTextButton(onClick = onOpenSettings) {
                        Text("Abrir configurações")
                    }
                }
            }
        )
        return
    }

    if (stats.totalActiveCards == 0) {
        GymSlutEmptyState(
            title = "Nenhum cartão disponível",
            description = "Adicione aparelhos ou exercícios no Catálogo para gerar cartões de estudo automaticamente.",
            modifier = Modifier.background(MaterialTheme.colorScheme.background),
            action = {
                GymSlutSecondaryButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(spacing.sm))
                    Text("Configurações da Academy")
                }
            }
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0)
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            if (state.errorMessage != null) {
                item {
                    GymSlutCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = MaterialTheme.colorScheme.error
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(spacing.md),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs)
                        ) {
                            Text(
                                text = state.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            GymSlutTextButton(onClick = onRetrySync) {
                                Text("Tentar sincronizar novamente")
                            }
                        }
                    }
                }
            }

            item {
                val hasStudyWork = stats.totalStudyTodayCount > 0
                val badgeText = when {
                    stats.dueCount > 0 -> "REVISÕES PENDENTES"
                    stats.newAvailableToday > 0 -> "NOVOS DISPONÍVEIS"
                    else -> "FILA EM DIA"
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
                                label = "Devidos",
                                value = stats.dueCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            DashboardMetricCell(
                                label = "Novos hoje",
                                value = stats.newAvailableToday.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            DashboardMetricCell(
                                label = "Aprendidos",
                                value = stats.learnedCount.toString(),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (!state.nextWorkoutHint.isNullOrBlank()) {
                            Text(
                                text = "Priorizando próximos itens de: ${state.nextWorkoutHint}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                Text("Estudar agora (${stats.totalStudyTodayCount})")
                            }
                        } else {
                            Text(
                                text = "Nenhuma revisão vencida ou cartão novo restante para hoje.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                            Text("Configurações")
                        }
                    }
                }

                if (hasStudyWork) {
                    GymSlutAccentCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        borderColor = MaterialTheme.colorScheme.primary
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
                    title = "Retenção e desempenho",
                    subtitle = "A meta FSRS controla o espaçamento; a taxa observada reflete suas respostas reais."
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
                                    text = "Retenção desejada (meta FSRS)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Parâmetro configurado do agendador",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = AcademyIntervalFormatter.formatPercentage(stats.desiredRetention),
                                style = numeric.metricMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        HorizontalDivider(
                            thickness = spacing.hairline,
                            color = MaterialTheme.colorScheme.outlineVariant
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
                                    text = "Taxa de acerto observada",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (stats.totalReviewCount == 0) {
                                        "Nenhuma revisão registrada ainda"
                                    } else {
                                        "${stats.passedReviewCount} de ${stats.totalReviewCount} revisões com acerto"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = stats.observedAccuracy?.let {
                                    AcademyIntervalFormatter.formatPercentage(it)
                                } ?: "—",
                                style = numeric.metricMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (stats.categoryProgress.isNotEmpty()) {
                item {
                    GymSlutSectionHeader(
                        title = "Progresso por categoria",
                        subtitle = "Cartões consolidados em revisão sobre o total ativo."
                    )
                }

                items(stats.categoryProgress, key = { it.category.name }) { categoryItem ->
                    CategoryProgressCard(item = categoryItem)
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
                            text = "Resumo do acervo",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${stats.totalActiveCards} cartões ativos • ${stats.learnedCount} em revisão • ${stats.learningCount} em aprendizado • ${stats.newTotalCount} novos",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Novos estudados hoje: ${stats.newReviewedToday} de ${stats.dailyNewLimit}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CategoryProgressCard(
    item: AcademyCategoryProgress
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val progressDesc = "${item.labelPtBr}: ${item.learnedCount} de ${item.totalCount} aprendidos, ${item.dueCount} devidos"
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
                    text = item.labelPtBr,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${item.learnedCount}/${item.totalCount}",
                    style = numeric.metricSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            LinearProgressIndicator(
                progress = { item.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )
            Text(
                text = "${item.dueCount} devidos • ${item.learningCount} em aprendizado • ${item.newCount} novos",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
