package com.gymslut.app.feature.academy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.designsystem.components.GymSlutCard
import com.gymslut.app.core.designsystem.components.GymSlutStatusBadge

/**
 * Formata a contagem de revisões pendentes da Gym Academy (compatível com chamadas sem Context).
 */
internal fun formatAcademyDueSubtitle(dueCount: Int): String = when {
    dueCount <= 0 -> "Revise aparelhos, exercícios e músculos" // i18n-ignore: legacy non-Context helper
    dueCount == 1 -> "1 cartão pendente para revisão" // i18n-ignore: legacy non-Context helper
    else -> "$dueCount cartões pendentes para revisão" // i18n-ignore: legacy non-Context helper
}

/**
 * Atalho compacto exibido no topo da aba Catálogo para acessar a Gym Academy.
 */
@Composable
internal fun AcademyCatalogShortcutCard(
    dueCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = GymSlutTheme.spacing
    GymSlutCard(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.md, vertical = spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.School,
                contentDescription = null,
                tint = GymSlutTheme.colors.primary
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = "Gym Academy",
                    style = MaterialTheme.typography.titleSmall,
                    color = GymSlutTheme.colors.onSurface
                )
                Text(
                    text = if (dueCount <= 0) {
                        stringResource(R.string.academy_shortcut_subtitle_none)
                    } else {
                        pluralStringResource(R.plurals.academy_shortcut_subtitle_due, dueCount, dueCount)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
            }
            if (dueCount > 0) {
                GymSlutStatusBadge(text = "$dueCount")
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = GymSlutTheme.colors.onSurfaceVariant
            )
        }
    }
}

/**
 * Card compacto exibido na aba Hoje exclusivamente quando houver cartões devidos > 0.
 */
@Composable
internal fun AcademyTodayDueCard(
    dueCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (dueCount <= 0) return
    val spacing = GymSlutTheme.spacing
    GymSlutCard(
        onClick = onClick,
        borderColor = GymSlutTheme.colors.primary,
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.lg, vertical = spacing.md),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.School,
                contentDescription = null,
                tint = GymSlutTheme.colors.primary
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Gym Academy",
                    style = MaterialTheme.typography.titleSmall,
                    color = GymSlutTheme.colors.onSurface
                )
                Text(
                    text = pluralStringResource(R.plurals.academy_today_due_subtitle, dueCount, dueCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = GymSlutTheme.colors.onSurfaceVariant
                )
            }
            GymSlutStatusBadge(text = stringResource(R.string.academy_today_due_badge))
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = GymSlutTheme.colors.onSurfaceVariant
            )
        }
    }
}
