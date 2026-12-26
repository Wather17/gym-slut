package com.gymslut.app.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.gymslut.app.core.designsystem.GymSlutTheme

@Composable
fun GymSlutSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    val colors = GymSlutTheme.colors
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(GymSlutTheme.spacing.xs)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.onBackground,
            modifier = Modifier.semantics { heading() }
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}

/**
 * Barra de progresso linear flat do Gym Slut (sem gap nem stop-indicator decorativo do M3).
 */
@Composable
fun GymSlutProgressBar(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = GymSlutTheme.colors.primary,
    trackColor: Color = GymSlutTheme.colors.surfaceContainerHighest,
    height: Dp = GymSlutTheme.spacing.xs,
    shape: Shape = GymSlutTheme.shapes.extraSmall
) {
    LinearProgressIndicator(
        progress = { progress().coerceIn(0f, 1f) },
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape),
        color = color,
        trackColor = trackColor,
        gapSize = 0.dp,
        drawStopIndicator = {}
    )
}

/**
 * Indicador de carregamento compacto para ações inline (ex.: botões durante sincronização ou teste de conexão).
 */
@Composable
fun GymSlutInlineSpinner(
    modifier: Modifier = Modifier,
    size: Dp = GymSlutTheme.spacing.lg,
    strokeWidth: Dp = GymSlutTheme.spacing.xxs,
    color: Color = GymSlutTheme.colors.primary
) {
    CircularProgressIndicator(
        modifier = modifier.size(size),
        strokeWidth = strokeWidth,
        color = color
    )
}
