package com.gymslut.app.feature.health

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme

data class HealthBarPoint(
    val epochDay: Long,
    val label: String,
    val value: Double
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SleepStagesBar(
    deepMinutes: Int,
    remMinutes: Int,
    lightMinutes: Int,
    awakeMinutes: Int,
    modifier: Modifier = Modifier
) {
    val total = (deepMinutes + remMinutes + lightMinutes + awakeMinutes).coerceAtLeast(1)
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography

    val deepColor = GymSlutTheme.colors.secondary
    val remColor = GymSlutTheme.colors.primary
    val lightColor = GymSlutTheme.colors.primary.copy(alpha = 0.45f) // ds-ignore: chart secondary series tint
    val awakeColor = GymSlutTheme.colors.outline

    val segments = listOf(
        Triple(stringResource(R.string.health_sleep_stage_deep), deepMinutes, deepColor),
        Triple(stringResource(R.string.health_sleep_stage_rem), remMinutes, remColor),
        Triple(stringResource(R.string.health_sleep_stage_light), lightMinutes, lightColor),
        Triple(stringResource(R.string.health_sleep_stage_awake), awakeMinutes, awakeColor)
    )
    val stagesA11y = stringResource(
        R.string.health_sleep_stages_a11y,
        deepMinutes,
        remMinutes,
        lightMinutes,
        awakeMinutes
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.sm)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(MaterialTheme.shapes.small)
                .semantics {
                    contentDescription = stagesA11y
                }
        ) {
            var x = 0f
            segments.forEach { (_, mins, color) ->
                if (mins > 0) {
                    val w = size.width * (mins.toFloat() / total.toFloat())
                    drawRect(color = color, topLeft = Offset(x, 0f), size = Size(w, size.height))
                    x += w
                }
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            segments.forEach { (label, mins, color) ->
                val pct = (mins * 100f / total.toFloat()).toInt()
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(color)
                    )
                    Text(
                        text = "$label ${HealthFormatters.formatDurationMinutes(mins)} ($pct%)",
                        style = numeric.metricSmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
internal fun HealthBarTrendChart(
    points: List<HealthBarPoint>,
    referenceValue: Double? = null,
    referenceLabel: String? = null,
    barColor: Color = GymSlutTheme.colors.primary,
    emptyStateText: String,
    a11ySummary: String,
    modifier: Modifier = Modifier
) {
    val spacing = GymSlutTheme.spacing
    val gridColor = GymSlutTheme.colors.outlineVariant
    val refColor = GymSlutTheme.colors.secondary

    if (points.isEmpty()) {
        Text(
            text = emptyStateText,
            style = MaterialTheme.typography.bodySmall,
            color = GymSlutTheme.colors.onSurfaceVariant,
            modifier = modifier
        )
        return
    }

    val maxVal = maxOf(
        points.maxOf { it.value },
        referenceValue ?: 0.0,
        1.0
    ) * 1.12

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.xs)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(128.dp)
                .semantics { contentDescription = a11ySummary }
        ) {
            val h = size.height
            val w = size.width

            // Linhas guia sutis
            listOf(0.5f, 1f).forEach { frac ->
                val y = h * frac
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = spacing.hairline.toPx()
                )
            }

            val count = points.size
            val slotW = w / count.coerceAtLeast(1)
            val barW = (slotW * 0.64f).coerceIn(4.dp.toPx(), 24.dp.toPx())
            points.forEachIndexed { index, point ->
                val ratio = (point.value / maxVal).toFloat().coerceIn(0f, 1f)
                val barH = h * ratio
                val left = index * slotW + (slotW - barW) / 2f
                val color = if (referenceValue != null && point.value >= referenceValue) {
                    barColor
                } else if (referenceValue != null) {
                    barColor.copy(alpha = 0.45f) // ds-ignore: chart secondary series tint
                } else {
                    barColor
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(left, h - barH),
                    size = Size(barW, barH.coerceAtLeast(2.dp.toPx())),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()) // ds-ignore: chart bar corner radius
                )
            }

            if (referenceValue != null && referenceValue > 0.0) {
                val refY = h - (h * (referenceValue / maxVal).toFloat().coerceIn(0f, 1f))
                drawLine(
                    color = refColor,
                    start = Offset(0f, refY),
                    end = Offset(w, refY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = points.first().label,
                style = MaterialTheme.typography.labelSmall,
                color = GymSlutTheme.colors.onSurfaceVariant
            )
            if (referenceLabel != null) {
                Text(
                    text = referenceLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = GymSlutTheme.colors.secondary
                )
            }
            Text(
                text = points.last().label,
                style = MaterialTheme.typography.labelSmall,
                color = GymSlutTheme.colors.onSurfaceVariant
            )
        }
    }
}
