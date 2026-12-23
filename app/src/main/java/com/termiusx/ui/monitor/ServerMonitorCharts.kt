package com.termiusx.ui.monitor

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termiusx.monitor.ServerConnStatus
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TermiVaultThemeExtras
import kotlin.math.max

@Composable
fun metricSeverityColor(percent: Float, healthyColor: Color = MaterialTheme.colorScheme.primary): Color {
    val extras = TermiVaultThemeExtras
    return when {
        percent >= 90f -> MaterialTheme.colorScheme.error
        percent >= 75f -> extras.statusConnecting
        else -> healthyColor
    }
}

@Composable
fun ServerStatusDot(
    status: ServerConnStatus,
    size: Dp = 9.dp
) {
    val extras = TermiVaultThemeExtras
    val color = when (status) {
        ServerConnStatus.ONLINE -> extras.statusConnected
        ServerConnStatus.CONNECTING -> extras.statusConnecting
        ServerConnStatus.ERROR -> MaterialTheme.colorScheme.error
        ServerConnStatus.IDLE -> MaterialTheme.colorScheme.outline
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun CircularMetricGauge(
    label: String,
    percent: Float,
    accentColor: Color,
    subtitle: String? = null,
    diameter: Dp = 68.dp,
    strokeWidth: Dp = 6.5.dp,
    modifier: Modifier = Modifier
) {
    val clamped = percent.coerceIn(0f, 100f)
    val animatedPercent by animateFloatAsState(
        targetValue = clamped,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "gauge_$label"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val activeColor = metricSeverityColor(clamped, accentColor)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier.size(diameter),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(diameter)) {
                val strokePx = strokeWidth.toPx()
                val pad = strokePx / 2f
                val arcSize = Size(size.width - strokePx, size.height - strokePx)
                val topLeft = Offset(pad, pad)

                // Track arc (270° open bottom sweep like a cockpit gauge)
                drawArc(
                    color = trackColor,
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )

                // Active value arc
                val sweep = (animatedPercent / 100f) * 270f
                if (sweep > 0.5f) {
                    drawArc(
                        color = activeColor,
                        startAngle = 135f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
            }
            Text(
                text = "${animatedPercent.toInt()}%",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (diameter < 62.dp) 12.sp else 14.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                maxLines = 1
            )
        }
    }
}

@Composable
fun SparklineAreaChart(
    samples: List<Float>,
    lineColor: Color,
    maxValueOverride: Float? = null,
    height: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val w = size.width
        val h = size.height
        val padTop = 4.dp.toPx()
        val padBottom = 3.dp.toPx()
        val usableH = (h - padTop - padBottom).coerceAtLeast(1f)

        // Subtle horizontal reference grid lines
        drawLine(gridColor, Offset(0f, padTop), Offset(w, padTop), strokeWidth = 1f)
        drawLine(gridColor, Offset(0f, padTop + usableH / 2f), Offset(w, padTop + usableH / 2f), strokeWidth = 1f)
        drawLine(gridColor, Offset(0f, padTop + usableH), Offset(w, padTop + usableH), strokeWidth = 1f)

        if (samples.isEmpty()) return@Canvas
        val effectiveSamples = if (samples.size == 1) listOf(samples[0], samples[0]) else samples
        val maxVal = max(maxValueOverride ?: (effectiveSamples.maxOrNull() ?: 1f), 1f)
        val stepX = w / (effectiveSamples.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()
        effectiveSamples.forEachIndexed { idx, raw ->
            val x = idx * stepX
            val ratio = (raw / maxVal).coerceIn(0f, 1f)
            val y = padTop + usableH * (1f - ratio)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, padTop + usableH)
                fillPath.lineTo(x, y)
            } else {
                val prevX = (idx - 1) * stepX
                val prevRatio = (effectiveSamples[idx - 1] / maxVal).coerceIn(0f, 1f)
                val prevY = padTop + usableH * (1f - prevRatio)
                val midX = (prevX + x) / 2f
                linePath.cubicTo(midX, prevY, midX, y, x, y)
                fillPath.cubicTo(midX, prevY, midX, y, x, y)
            }
        }
        fillPath.lineTo(w, padTop + usableH)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    lineColor.copy(alpha = 0.28f),
                    lineColor.copy(alpha = 0.02f)
                ),
                startY = padTop,
                endY = padTop + usableH
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )

        // End live dot indicator
        val lastRatio = (effectiveSamples.last() / maxVal).coerceIn(0f, 1f)
        val lastY = padTop + usableH * (1f - lastRatio)
        drawCircle(
            color = lineColor,
            radius = 3.2.dp.toPx(),
            center = Offset(w, lastY)
        )
    }
}

/**
 * Clean ServerBox-style CPU history line chart with explicit 0%-100 Y-axis labels
 * and crisp horizontal gridlines.
 */
@Composable
fun LabeledCpuLineChart(
    samples: List<Float>,
    lineColor: Color,
    height: Dp = 128.dp,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
    val ticks = listOf("100", "80", "60", "40", "20", "0 %")

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .height(height)
                .padding(end = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End
        ) {
            ticks.forEach { tick ->
                Text(
                    text = tick,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = labelColor,
                    maxLines = 1
                )
            }
        }
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(height)
        ) {
            val w = size.width
            val h = size.height
            val padTop = 6.dp.toPx()
            val padBottom = 6.dp.toPx()
            val usableH = (h - padTop - padBottom).coerceAtLeast(1f)

            for (step in 0..5) {
                val y = padTop + usableH * (step / 5f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1f
                )
            }

            if (samples.isEmpty()) return@Canvas
            val pts = if (samples.size == 1) listOf(samples[0], samples[0]) else samples
            val stepX = w / (pts.size - 1).coerceAtLeast(1)

            val linePath = Path()
            val fillPath = Path()
            pts.forEachIndexed { idx, raw ->
                val x = idx * stepX
                val ratio = (raw / 100f).coerceIn(0f, 1f)
                val y = padTop + usableH * (1f - ratio)
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, padTop + usableH)
                    fillPath.lineTo(x, y)
                } else {
                    val prevX = (idx - 1) * stepX
                    val prevY = padTop + usableH * (1f - (pts[idx - 1] / 100f).coerceIn(0f, 1f))
                    val midX = (prevX + x) / 2f
                    linePath.cubicTo(midX, prevY, midX, y, x, y)
                    fillPath.cubicTo(midX, prevY, midX, y, x, y)
                }
            }
            fillPath.lineTo(w, padTop + usableH)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        lineColor.copy(alpha = 0.20f),
                        lineColor.copy(alpha = 0.0f)
                    ),
                    startY = padTop,
                    endY = padTop + usableH
                )
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )

            val lastY = padTop + usableH * (1f - (pts.last() / 100f).coerceIn(0f, 1f))
            drawCircle(
                color = lineColor,
                radius = 3.dp.toPx(),
                center = Offset(w, lastY)
            )
        }
    }
}

@Composable
fun DualSparklineChart(
    rxSamples: List<Float>,
    txSamples: List<Float>,
    rxColor: Color,
    txColor: Color,
    height: Dp = 68.dp,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val w = size.width
        val h = size.height
        val padTop = 4.dp.toPx()
        val padBottom = 3.dp.toPx()
        val usableH = (h - padTop - padBottom).coerceAtLeast(1f)

        drawLine(gridColor, Offset(0f, padTop + usableH / 2f), Offset(w, padTop + usableH / 2f), strokeWidth = 1f)
        drawLine(gridColor, Offset(0f, padTop + usableH), Offset(w, padTop + usableH), strokeWidth = 1f)

        val sharedMax = max(
            max(rxSamples.maxOrNull() ?: 0f, txSamples.maxOrNull() ?: 0f),
            1024f
        )

        fun drawSeries(series: List<Float>, color: Color, fillAlpha: Float) {
            if (series.isEmpty()) return
            val pts = if (series.size == 1) listOf(series[0], series[0]) else series
            val stepX = w / (pts.size - 1).coerceAtLeast(1)
            val line = Path()
            val fill = Path()
            pts.forEachIndexed { idx, v ->
                val x = idx * stepX
                val y = padTop + usableH * (1f - (v / sharedMax).coerceIn(0f, 1f))
                if (idx == 0) {
                    line.moveTo(x, y)
                    fill.moveTo(x, padTop + usableH)
                    fill.lineTo(x, y)
                } else {
                    val prevX = (idx - 1) * stepX
                    val prevY = padTop + usableH * (1f - (pts[idx - 1] / sharedMax).coerceIn(0f, 1f))
                    val midX = (prevX + x) / 2f
                    line.cubicTo(midX, prevY, midX, y, x, y)
                    fill.cubicTo(midX, prevY, midX, y, x, y)
                }
            }
            fill.lineTo(w, padTop + usableH)
            fill.close()
            drawPath(
                path = fill,
                brush = Brush.verticalGradient(
                    listOf(color.copy(alpha = fillAlpha), color.copy(alpha = 0.01f)),
                    startY = padTop,
                    endY = padTop + usableH
                )
            )
            drawPath(
                path = line,
                color = color,
                style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        drawSeries(rxSamples, rxColor, 0.22f)
        drawSeries(txSamples, txColor, 0.14f)
    }
}

@Composable
fun AnimatedMetricBar(
    percent: Float,
    color: Color,
    height: Dp = 7.dp,
    modifier: Modifier = Modifier
) {
    val clamped = percent.coerceIn(0f, 100f)
    val animated by animateFloatAsState(
        targetValue = clamped / 100f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "metric_bar"
    )
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val activeColor = metricSeverityColor(clamped, color)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(track)
    ) {
        val fillW = (size.width * animated).coerceIn(0f, size.width)
        if (fillW > 0f) {
            drawRoundRect(
                color = activeColor,
                size = Size(fillW, size.height),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2f, size.height / 2f)
            )
        }
    }
}
