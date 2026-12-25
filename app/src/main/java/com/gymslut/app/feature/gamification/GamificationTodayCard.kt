package com.gymslut.app.feature.gamification

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard

/**
 * Card compacto e discreto exibido na aba Hoje somente quando a gamificação está habilitada.
 * Usa borda padrão (sem destaque neon) para não competir com a ação principal de iniciar treino.
 */
@Composable
internal fun GamificationTodayCard(
    state: GamificationTodayCardState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val rankLabel = state.rankTier?.let { stringResource(it.labelRes()) } ?: state.rankTierLabel
    val levelTitle = if (rankLabel.isBlank()) {
        stringResource(R.string.gamification_level_label, state.level)
    } else {
        stringResource(R.string.gamification_level_with_rank, state.level, rankLabel)
    }
    val streakLabel = if (state.currentStreakDays <= 0) {
        stringResource(R.string.gamification_today_card_no_streak)
    } else {
        pluralStringResource(
            R.plurals.gamification_today_card_streak_days,
            state.currentStreakDays,
            state.currentStreakDays
        )
    }
    val subtitle = if (state.xpRequiredForNextLevel <= 0L) {
        stringResource(R.string.gamification_today_card_subtitle_max, state.totalXp)
    } else {
        stringResource(
            R.string.gamification_today_card_subtitle,
            state.xpIntoLevel,
            state.xpRequiredForNextLevel,
            streakLabel
        )
    }
    val a11yDescription = stringResource(
        R.string.gamification_today_card_cd,
        levelTitle,
        subtitle
    )

    GymSlutCard(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = a11yDescription
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.EmojiEvents,
                contentDescription = null,
                tint = GymSlutTheme.colors.onSurfaceVariant
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = levelTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = GymSlutTheme.colors.onSurface
                    )
                    Text(
                        text = stringResource(R.string.gamification_today_card_xp, state.totalXp),
                        style = numeric.metricSmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                }
                LinearProgressIndicator(
                    progress = { state.progressFraction.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(MaterialTheme.shapes.extraSmall),
                    color = GymSlutTheme.colors.primary,
                    trackColor = GymSlutTheme.colors.surfaceContainerHighest
                )
                Text(
                    text = subtitle,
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
