package com.gymslut.app.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.gymslut.app.core.designsystem.GymSlutTheme

@Composable
fun GymSlutCard(
    modifier: Modifier = Modifier,
    containerColor: Color = GymSlutTheme.colors.surface,
    borderColor: Color = GymSlutTheme.colors.outlineVariant,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = GymSlutTheme.colors
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = colors.onSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(GymSlutTheme.spacing.hairline, borderColor),
        content = content
    )
}

@Composable
fun GymSlutCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = GymSlutTheme.colors.surface,
    borderColor: Color = GymSlutTheme.colors.outlineVariant,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = GymSlutTheme.colors
    Card(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = colors.onSurface,
            disabledContainerColor = colors.surfaceContainerLow,
            disabledContentColor = colors.onSurfaceVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(GymSlutTheme.spacing.hairline, borderColor),
        content = content
    )
}

@Composable
fun GymSlutAccentCard(
    modifier: Modifier = Modifier,
    containerColor: Color = GymSlutTheme.colors.secondaryContainer,
    contentColor: Color = GymSlutTheme.colors.onSecondaryContainer,
    borderColor: Color = GymSlutTheme.colors.secondary,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(GymSlutTheme.spacing.hairline, borderColor),
        content = content
    )
}

/**
 * Rótulo compacto de status não interativo (substitui chips clicáveis vazios sem gerar ruído no TalkBack).
 */
@Composable
fun GymSlutStatusBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = GymSlutTheme.colors.primaryContainer,
    contentColor: Color = GymSlutTheme.colors.onPrimaryContainer,
    borderColor: Color = GymSlutTheme.colors.primary
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraSmall,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(GymSlutTheme.spacing.hairline, borderColor)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            softWrap = false,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

/**
 * Superfície plana de baixo destaque (nested/inset) para sub-seções, molduras de mídia e células.
 */
@Composable
fun GymSlutInsetSurface(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = GymSlutTheme.shapes.small,
    containerColor: Color = GymSlutTheme.colors.surfaceContainerLow,
    borderColor: Color = GymSlutTheme.colors.outlineVariant,
    borderWidth: androidx.compose.ui.unit.Dp = GymSlutTheme.spacing.hairline,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor,
        contentColor = GymSlutTheme.colors.onSurface,
        border = BorderStroke(borderWidth, borderColor),
        content = content
    )
}
