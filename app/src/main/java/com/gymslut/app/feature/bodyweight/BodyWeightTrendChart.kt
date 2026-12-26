package com.gymslut.app.feature.bodyweight

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gymslut.app.R
import com.gymslut.app.core.designsystem.GymSlutTheme
import com.gymslut.app.core.locale.rememberAppLocale

data class TrendChartPoint(
    val label: String,
    val dailyValue: Double,
    val movingAverage: Double?
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MeasurementTrendChart(
    title: String,
    points: List<TrendChartPoint>,
    dailyLegendLabel: String,
    trendLegendLabel: String,
    emptyStateText: String,
    unitSuffix: String,
    modifier: Modifier = Modifier
) {
    val spacing = GymSlutTheme.spacing
    val numeric = GymSlutTheme.numericTypography
    val dailyColor = GymSlutTheme.colors.primary
    val trendColor = GymSlutTheme.colors.secondary
    val gridColor = GymSlutTheme.colors.outlineVariant
    val surfaceColor = GymSlutTheme.colors.surface
    val locale = rememberAppLocale()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.sm)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = GymSlutTheme.colors.onSurface
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.xs)
        ) {
            ChartLegendItem(
                label = dailyLegendLabel,
                color = dailyColor,
                isLine = false
            )
            ChartLegendItem(
                label = trendLegendLabel,
                color = trendColor,
                isLine = true
            )
        }

        if (points.isEmpty()) {
            Text(
                text = emptyStateText,
                style = MaterialTheme.typography.bodyMedium,
                color = GymSlutTheme.colors.onSurfaceVariant,
                modifier = Modifier.padding(vertical = spacing.md)
            )
            return
        }

        val allValues = buildList {
            points.forEach { point ->
                add(point.dailyValue)
                point.movingAverage?.let { add(it) }
            }
        }
        val rawMin = allValues.min()
        val rawMax = allValues.max()
        val (yMin, yMax) = if (rawMax - rawMin < 0.05) {
            (rawMin - 1.0) to (rawMax + 1.0)
        } else {
            val pad = (rawMax - rawMin) * 0.12
            (rawMin - pad) to (rawMax + pad)
        }
        val yMid = (yMin + yMax) / 2.0
        val axisSpan = yMax - yMin

        val chartHeight = 168.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier
                    .height(chartHeight)
                    .padding(end = spacing.sm),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                listOf(yMax, yMid, yMin).forEach { tick ->
                    Text(
                        text = "${BodyWeightFormatters.formatAxisValue(tick, axisSpan, locale)} $unitSuffix",
                        style = numeric.metricSmall,
                        color = GymSlutTheme.colors.onSurfaceVariant
                    )
                }
            }

            val latestTrend = points.lastOrNull()?.movingAverage?.let {
                stringResource(
                    R.string.bodyweight_chart_a11y_trend_suffix,
                    BodyWeightFormatters.formatAxisValue(it, locale = locale),
                    unitSuffix
                )
            }.orEmpty()
            val chartDescription = pluralStringResource(
                R.plurals.bodyweight_chart_a11y_summary,
                points.size,
                title,
                points.size,
                BodyWeightFormatters.formatAxisValue(rawMin, locale = locale),
                BodyWeightFormatters.formatAxisValue(rawMax, locale = locale),
                unitSuffix,
                latestTrend
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xs)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeight)
                        .semantics { contentDescription = chartDescription }
                ) {
                val verticalPad = 8.dp.toPx()
                val horizontalPad = 8.dp.toPx()
                val plotTop = verticalPad
                val plotBottom = (size.height - verticalPad).coerceAtLeast(plotTop + 1f)
                val plotLeft = horizontalPad
                val plotRight = (size.width - horizontalPad).coerceAtLeast(plotLeft + 1f)
                val plotWidth = plotRight - plotLeft
                val plotHeight = plotBottom - plotTop
                val ySpan = (yMax - yMin).coerceAtLeast(0.01)

                fun xForIndex(index: Int): Float {
                    return if (points.size == 1) {
                        plotLeft + plotWidth / 2f
                    } else {
                        plotLeft + (index.toFloat() / (points.size - 1)) * plotWidth
                    }
                }

                fun yForValue(value: Double): Float {
                    val fraction = ((value - yMin) / ySpan).toFloat().coerceIn(0f, 1f)
                    return plotBottom - fraction * plotHeight
                }

                val hairlineWidth = spacing.hairline.toPx()
                val yMidPx = (plotTop + plotBottom) / 2f
                listOf(plotTop, yMidPx, plotBottom).forEach { y ->
                    drawLine(
                        color = gridColor,
                        start = Offset(plotLeft, y),
                        end = Offset(plotRight, y),
                        strokeWidth = hairlineWidth
                    )
                }

                if (points.size >= 2) {
                    val dailyPath = Path().apply {
                        points.forEachIndexed { index, point ->
                            val x = xForIndex(index)
                            val y = yForValue(point.dailyValue)
                            if (index == 0) moveTo(x, y) else lineTo(x, y)
                        }
                    }
                    drawPath(
                        path = dailyPath,
                        color = dailyColor.copy(alpha = 0.45f), // ds-ignore: chart secondary series tint
                        style = Stroke(
                            width = 1.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                val trendPath = Path()
                var inTrendSegment = false
                var trendPointsCount = 0
                points.forEachIndexed { index, point ->
                    val avg = point.movingAverage
                    if (avg == null) {
                        inTrendSegment = false
                    } else {
                        val x = xForIndex(index)
                        val y = yForValue(avg)
                        if (!inTrendSegment) {
                            trendPath.moveTo(x, y)
                            inTrendSegment = true
                        } else {
                            trendPath.lineTo(x, y)
                        }
                        trendPointsCount++
                    }
                }
                if (trendPointsCount >= 2) {
                    drawPath(
                        path = trendPath,
                        color = trendColor,
                        style = Stroke(
                            width = 2.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                points.forEachIndexed { index, point ->
                    val x = xForIndex(index)
                    val y = yForValue(point.dailyValue)
                    drawCircle(
                        color = dailyColor,
                        radius = 4.dp.toPx(),
                        center = Offset(x, y)
                    )
                    drawCircle(
                        color = surfaceColor,
                        radius = 1.5.dp.toPx(),
                        center = Offset(x, y)
                    )
                }

                points.forEachIndexed { index, point ->
                    val avg = point.movingAverage ?: return@forEachIndexed
                    val x = xForIndex(index)
                    val y = yForValue(avg)
                    drawCircle(
                        color = trendColor,
                        radius = 3.5.dp.toPx(),
                        center = Offset(x, y)
                    )
                }
                }

                val xLabels = when (points.size) {
                    1 -> listOf(points.first().label)
                    2 -> listOf(points.first().label, points.last().label)
                    else -> listOf(
                        points.first().label,
                        points[points.size / 2].label,
                        points.last().label
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (xLabels.size == 1) {
                        Arrangement.Center
                    } else {
                        Arrangement.SpaceBetween
                    }
                ) {
                    xLabels.forEach { label ->
                        Text(
                            text = label,
                            style = numeric.metricSmall,
                            color = GymSlutTheme.colors.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartLegendItem(
    label: String,
    color: Color,
    isLine: Boolean
) {
    val spacing = GymSlutTheme.spacing
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs)
    ) {
        if (isLine) {
            Box(
                modifier = Modifier
                    .width(14.dp) // ds-ignore: chart legend swatch width
                    .height(3.dp) // ds-ignore: chart legend stroke height
                    .background(color, shape = MaterialTheme.shapes.extraSmall)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(color, shape = CircleShape)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = GymSlutTheme.colors.onSurfaceVariant
        )
    }
}
