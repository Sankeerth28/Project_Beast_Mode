package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.BeastCalculations
import com.example.ui.BeastRoute
import com.example.ui.theme.AscensionGradients
import com.example.ui.theme.AscensionTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalBeastColors
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun BeastCard(
    modifier: Modifier = Modifier,
    accentBorder: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val beast = LocalBeastColors.current
    val shape = MaterialTheme.shapes.large
    val border = if (accentBorder != null) {
        BorderStroke(1.dp, AscensionGradients.metallicCardBorder(beast, accentBorder))
    } else {
        BorderStroke(1.dp, beast.border)
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = beast.cardBg,
        contentColor = beast.textPrimary,
        border = border,
        tonalElevation = AscensionTheme.elevation.surface
    ) {
        Column(
            modifier = Modifier.padding(AscensionTheme.spacing.cardPadding),
            content = content
        )
    }
}

@Composable
fun BeastSectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val beast = LocalBeastColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() }
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = beast.textMuted
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel, color = beast.lime, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun BeastBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun BeastMetricRing(
    progress: Float,
    centerValue: String,
    centerSubtitle: String,
    ringColor: Color,
    size: Dp = 88.dp,
    strokeWidth: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    val beast = LocalBeastColors.current
    val motion = AscensionTheme.motion
    val trackColor = beast.border
    val clamped by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = motion.progressTween(),
        label = "beast_metric_ring_sweep"
    )
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * clamped,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerValue,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1
            )
            Text(
                text = centerSubtitle,
                style = MaterialTheme.typography.labelSmall,
                color = beast.textMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
fun BeastEmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val beast = LocalBeastColors.current
    BeastCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = beast.lime,
                modifier = Modifier.size(36.dp)
            )
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = beast.textMuted
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                Button(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

/**
 * Honest Canvas line chart: plots ONLY real recorded points (never fabricates or interpolates missing days).
 */
@Composable
fun BeastLineChart(
    points: List<Pair<String, Double>>,
    lineColor: Color,
    unitLabel: String,
    emptyMessage: String = "Log at least 2 real entries to reveal your trend.",
    modifier: Modifier = Modifier
) {
    val beast = LocalBeastColors.current
    if (points.size < 2) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(beast.cardElevated.copy(alpha = 0.6f))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.AutoMirrored.Filled.ShowChart, contentDescription = null, tint = beast.textMuted)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (points.size == 1) "1 entry recorded (${points.first().second} $unitLabel). $emptyMessage" else emptyMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = beast.textMuted
                )
            }
        }
        return
    }

    val values = points.map { it.second }
    val rawMin = values.min()
    val rawMax = values.max()
    val pad = max(0.5, (rawMax - rawMin) * 0.15)
    val minY = rawMin - pad
    val maxY = rawMax + pad
    val spanY = max(0.1, maxY - minY)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "High: ${BeastCalculations.round1(rawMax)} $unitLabel",
                style = MaterialTheme.typography.labelSmall,
                color = beast.textMuted
            )
            Text(
                "Low: ${BeastCalculations.round1(rawMin)} $unitLabel",
                style = MaterialTheme.typography.labelSmall,
                color = beast.textMuted
            )
        }
        Spacer(Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(beast.cardElevated.copy(alpha = 0.5f))
                .padding(horizontal = 12.dp, vertical = 16.dp)
        ) {
            val w = size.width
            val h = size.height
            val stepX = w / (points.size - 1).coerceAtLeast(1)

            // Subtle horizontal guide lines
            for (g in 0..2) {
                val gy = h * (g / 2f)
                drawLine(
                    color = beast.border,
                    start = Offset(0f, gy),
                    end = Offset(w, gy),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val path = Path()
            val fillPath = Path()
            val coords = points.mapIndexed { idx, (_, v) ->
                val x = idx * stepX
                val normY = ((v - minY) / spanY).toFloat().coerceIn(0f, 1f)
                val y = h - (normY * h)
                Offset(x, y)
            }

            coords.forEachIndexed { idx, pt ->
                if (idx == 0) {
                    path.moveTo(pt.x, pt.y)
                    fillPath.moveTo(pt.x, h)
                    fillPath.lineTo(pt.x, pt.y)
                } else {
                    path.lineTo(pt.x, pt.y)
                    fillPath.lineTo(pt.x, pt.y)
                }
            }
            fillPath.lineTo(coords.last().x, h)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.25f), Color.Transparent)
                )
            )
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            coords.forEach { pt ->
                drawCircle(color = lineColor, radius = 4.dp.toPx(), center = pt)
                drawCircle(color = beast.cardBg, radius = 1.8.dp.toPx(), center = pt)
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(points.first().first, style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
            Text("${points.size} real logs", style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
            Text(points.last().first, style = MaterialTheme.typography.labelSmall, color = beast.textMuted)
        }
    }
}

/** Honest bar chart for daily calories, protein, volume, or spending categories. */
@Composable
fun BeastBarChart(
    bars: List<Pair<String, Double>>,
    barColor: Color,
    targetLine: Double? = null,
    unitLabel: String = "",
    modifier: Modifier = Modifier
) {
    val beast = LocalBeastColors.current
    if (bars.isEmpty()) {
        Text("No logged data in this range yet.", style = MaterialTheme.typography.bodySmall, color = beast.textMuted)
        return
    }
    val maxVal = max(bars.maxOf { it.second }, targetLine ?: 0.0).coerceAtLeast(1.0)
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(beast.cardElevated.copy(alpha = 0.45f))
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            bars.forEach { (label, value) ->
                val frac = (value / maxVal).toFloat().coerceIn(0f, 1f)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    if (value > 0) {
                        Text(
                            "${value.roundToInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = beast.textMuted,
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .fillMaxHeight(frac.coerceAtLeast(if (value > 0) 0.08f else 0.02f))
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .background(if (value > 0) barColor else beast.border)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        color = beast.textMuted,
                        maxLines = 1
                    )
                }
            }
        }
        if (targetLine != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                "Target reference: ${targetLine.roundToInt()} $unitLabel",
                style = MaterialTheme.typography.labelSmall,
                color = beast.textMuted
            )
        }
    }
}

@Composable
fun BeastMoreMenuSheet(
    onDismiss: () -> Unit,
    onNavigate: (BeastRoute) -> Unit
) {
    AscensionAllModulesSheet(
        onDismiss = onDismiss,
        onNavigate = onNavigate
    )
}

@Composable
fun BeastQuickAddSheet(
    onDismiss: () -> Unit,
    onQuickWater: (Int) -> Unit,
    onQuickWeight: (Double, Double?) -> Unit,
    onQuickSteps: (Int) -> Unit,
    onQuickSleep: (Double, Int) -> Unit,
    onQuickExpense: (String, String, Double) -> Unit,
    onNavigate: (BeastRoute) -> Unit
) {
    AscensionQuickAddSheet(
        onDismiss = onDismiss,
        onQuickWater = onQuickWater,
        onQuickWeight = onQuickWeight,
        onQuickSteps = onQuickSteps,
        onQuickSleep = onQuickSleep,
        onQuickExpense = onQuickExpense,
        onNavigate = onNavigate
    )
}
