package com.gymslut.app.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme

/**
 * Estado vazio padronizado do Gym Slut (Compose Foundation + tokens próprios).
 */
@Composable
fun GymSlutEmptyState(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    action: @Composable (() -> Unit)? = null
) {
    val colors = GymSlutTheme.colors
    val spacing = GymSlutTheme.spacing
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(spacing.xl),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.md)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = colors.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() }
            )
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            if (action != null) {
                action()
            }
        }
    }
}

/**
 * Estado de erro padronizado do Gym Slut com superfície hairline semântica e ação opcional.
 */
@Composable
fun GymSlutErrorState(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    retryLabel: String? = null,
    onRetry: (() -> Unit)? = null
) {
    val colors = GymSlutTheme.colors
    val spacing = GymSlutTheme.spacing
    val shape = MaterialTheme.shapes.medium
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(spacing.lg),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.errorContainer)
                .border(spacing.hairline, colors.error, shape)
                .padding(spacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.sm)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onErrorContainer,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() }
            )
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onErrorContainer,
                    textAlign = TextAlign.Center
                )
            }
            if (retryLabel != null && onRetry != null) {
                GymSlutSecondaryButton(
                    onClick = onRetry,
                    modifier = Modifier.padding(top = spacing.xs)
                ) {
                    Text(text = retryLabel)
                }
            }
        }
    }
}

/**
 * Skeleton flat de carregamento (sem shimmer neon decorativo), em Compose Foundation.
 */
@Composable
fun GymSlutLoadingState(
    modifier: Modifier = Modifier,
    rows: Int = 3,
    contentDescription: String = stringResource(R.string.loading_content_cd)
) {
    val colors = GymSlutTheme.colors
    val spacing = GymSlutTheme.spacing
    val cardShape = MaterialTheme.shapes.medium
    val barShape = RoundedCornerShape(spacing.xs)
    val rowCount = rows.coerceAtLeast(1)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                this.contentDescription = contentDescription
            }
            .padding(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.md)
    ) {
        repeat(rowCount) { index ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(colors.surface)
                    .border(spacing.hairline, colors.outlineVariant, cardShape)
                    .padding(spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.sm)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(if (index % 2 == 0) 0.55f else 0.7f)
                        .height(16.dp)
                        .clip(barShape)
                        .background(colors.skeleton)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(if (index % 2 == 0) 0.9f else 0.65f)
                        .height(12.dp)
                        .clip(barShape)
                        .background(colors.skeleton)
                )
            }
        }
    }
}
