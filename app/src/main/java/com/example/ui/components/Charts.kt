package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.CategoryBreakdown
import com.example.ui.DailySpendPoint
import com.example.ui.MonthlyCashFlowPoint
import com.example.ui.MonthlySavingsPoint
import com.example.ui.MonthlyTrendPoint
import com.example.ui.theme.BudgetDanger
import com.example.ui.theme.BudgetSafe
import com.example.ui.theme.BudgetWarn
import com.example.ui.theme.LentGreen
import com.example.ui.util.FormatUtils
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun OverallBudgetGauge(
    spentCents: Long,
    budgetCents: Long,
    size: Dp = 88.dp,
    modifier: Modifier = Modifier
) {
    val rawRatio = if (budgetCents > 0L) (spentCents.toFloat() / budgetCents.toFloat()) else 0f
    val clampedSweep by animateFloatAsState(
        targetValue = rawRatio.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "budget_gauge_sweep"
    )
    val gaugeColor = when {
        budgetCents <= 0L -> MaterialTheme.colorScheme.outline
        rawRatio >= 1f -> BudgetDanger
        rawRatio >= 0.78f -> BudgetWarn
        else -> MaterialTheme.colorScheme.primary
    }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokeWidth = 10.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
            drawArc(
                color = trackColor,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            if (budgetCents > 0L && clampedSweep > 0f) {
                drawArc(
                    color = gaugeColor,
                    startAngle = 140f,
                    sweepAngle = 260f * clampedSweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (budgetCents > 0L) "${(rawRatio * 100).roundToInt()}%" else "—",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = gaugeColor
            )
            Text(
                text = "used",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun DonutCategoryChart(
    breakdowns: List<CategoryBreakdown>,
    totalSpentCents: Long,
    selectedCategoryKey: String?,
    onSelectCategoryKey: (String?) -> Unit,
    centerDefaultLabel: String = "Total Spent",
    modifier: Modifier = Modifier
) {
    val activeSlices = breakdowns.filter { it.spentCents > 0L }
    val selectedBreakdown = activeSlices.firstOrNull { it.key == selectedCategoryKey }

    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val animProgress by animateFloatAsState(
        targetValue = if (activeSlices.isNotEmpty()) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "donut_progress"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .size(204.dp)
                    .pointerInput(activeSlices, selectedCategoryKey) {
                        detectTapGestures { offset ->
                            if (activeSlices.isEmpty()) return@detectTapGestures
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val dx = offset.x - cx
                            val dy = offset.y - cy
                            val radius = hypot(dx, dy)
                            val outerR = size.width / 2f
                            val innerR = outerR * 0.48f
                            if (radius < innerR || radius > outerR) {
                                onSelectCategoryKey(null)
                                return@detectTapGestures
                            }
                            var angle = (atan2(dy, dx) * 180f / PI.toFloat()) + 90f
                            if (angle < 0f) angle += 360f
                            var start = 0f
                            for (slice in activeSlices) {
                                val sweep = slice.shareFraction * 360f
                                if (angle >= start && angle <= start + sweep) {
                                    onSelectCategoryKey(
                                        if (selectedCategoryKey == slice.key) null else slice.key
                                    )
                                    break
                                }
                                start += sweep
                            }
                        }
                    }
            ) {
                if (activeSlices.isEmpty()) {
                    val stroke = 26.dp.toPx()
                    val inset = stroke / 2f
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(width = stroke)
                    )
                } else {
                    var startAngle = -90f
                    val gapDegrees = if (activeSlices.size > 1) 2.5f else 0f
                    activeSlices.forEach { slice ->
                        val isSelected = slice.key == selectedCategoryKey
                        val strokeWidth = if (isSelected) 32.dp.toPx() else 24.dp.toPx()
                        val inset = 18.dp.toPx()
                        val fullSweep = slice.shareFraction * 360f * animProgress
                        val sweep = (fullSweep - gapDegrees).coerceAtLeast(1.5f)
                        val alpha = if (selectedCategoryKey == null || isSelected) 1f else 0.35f
                        drawArc(
                            color = slice.color.copy(alpha = alpha),
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2, size.height - inset * 2),
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )
                        startAngle += fullSweep
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 36.dp)
            ) {
                Text(
                    text = selectedBreakdown?.shortLabel ?: centerDefaultLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = FormatUtils.formatCents(
                        selectedBreakdown?.spentCents ?: totalSpentCents
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (selectedBreakdown != null) {
                    Text(
                        text = "${(selectedBreakdown.shareFraction * 100).roundToInt()}% of month",
                        style = MaterialTheme.typography.labelSmall,
                        color = selectedBreakdown.color,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (activeSlices.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                activeSlices.forEach { slice ->
                    val isSelected = slice.key == selectedCategoryKey
                    Surface(
                        color = if (isSelected) {
                            slice.color.copy(alpha = 0.12f)
                        } else {
                            Color.Transparent
                        },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable {
                                onSelectCategoryKey(if (isSelected) null else slice.key)
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(slice.color)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = slice.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${(slice.shareFraction * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                            Text(
                                text = FormatUtils.formatCents(slice.spentCents),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MonthlyVelocityChart(
    dailyPoints: List<DailySpendPoint>,
    sixMonthTrend: List<MonthlyTrendPoint>,
    showSixMonthView: Boolean,
    modifier: Modifier = Modifier
) {
    val barColor = MaterialTheme.colorScheme.primary
    val budgetLineColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val overBudgetColor = BudgetDanger

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showSixMonthView) {
            val maxVal = sixMonthTrend.maxOfOrNull { maxOf(it.spentCents, it.budgetCents) }
                ?.coerceAtLeast(100L) ?: 100L

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(156.dp)
            ) {
                val count = sixMonthTrend.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.42f).coerceAtMost(28.dp.toPx())
                val chartHeight = size.height - 12.dp.toPx()

                // Baseline
                drawLine(
                    color = trackColor,
                    start = Offset(0f, chartHeight),
                    end = Offset(size.width, chartHeight),
                    strokeWidth = 1.5.dp.toPx()
                )

                sixMonthTrend.forEachIndexed { idx, point ->
                    val centerX = slotWidth * idx + slotWidth / 2f
                    val budgetHeight = (point.budgetCents.toFloat() / maxVal.toFloat()) * chartHeight
                    val spentHeight = (point.spentCents.toFloat() / maxVal.toFloat()) * chartHeight

                    if (point.budgetCents > 0L) {
                        drawRoundRect(
                            color = budgetLineColor.copy(alpha = 0.28f),
                            topLeft = Offset(centerX - barWidth * 0.9f, chartHeight - budgetHeight),
                            size = Size(barWidth * 0.82f, budgetHeight),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                    val actualColor = if (point.budgetCents > 0L && point.spentCents > point.budgetCents) {
                        overBudgetColor
                    } else {
                        barColor
                    }
                    val spentX = if (point.budgetCents > 0L) centerX + barWidth * 0.08f else centerX - barWidth / 2f
                    if (point.spentCents > 0L) {
                        drawRoundRect(
                            color = actualColor,
                            topLeft = Offset(spentX, chartHeight - spentHeight),
                            size = Size(barWidth * 0.85f, spentHeight),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                sixMonthTrend.forEach { point ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = point.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (point.spentCents > 0L) {
                                FormatUtils.formatCentsCompact(point.spentCents)
                            } else {
                                FormatUtils.formatCentsCompact(0L)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        } else {
            val maxDaySpend = dailyPoints.maxOfOrNull { it.spentCents }?.coerceAtLeast(100L) ?: 100L
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            ) {
                val count = dailyPoints.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.62f).coerceAtLeast(3.dp.toPx())
                val chartHeight = size.height - 8.dp.toPx()

                // Mid reference dashed line
                drawLine(
                    color = trackColor,
                    start = Offset(0f, chartHeight * 0.5f),
                    end = Offset(size.width, chartHeight * 0.5f),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                )
                drawLine(
                    color = trackColor,
                    start = Offset(0f, chartHeight),
                    end = Offset(size.width, chartHeight),
                    strokeWidth = 1.5.dp.toPx()
                )

                dailyPoints.forEachIndexed { idx, point ->
                    val x = slotWidth * idx + (slotWidth - barWidth) / 2f
                    val barHeight = (point.spentCents.toFloat() / maxDaySpend.toFloat()) * chartHeight
                    if (point.spentCents > 0L) {
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(x, chartHeight - barHeight.coerceAtLeast(4.dp.toPx())),
                            size = Size(barWidth, barHeight.coerceAtLeast(4.dp.toPx())),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    } else {
                        drawRoundRect(
                            color = trackColor.copy(alpha = 0.5f),
                            topLeft = Offset(x, chartHeight - 2.dp.toPx()),
                            size = Size(barWidth, 2.dp.toPx()),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Day 1",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Peak: ${FormatUtils.formatCents(dailyPoints.maxOfOrNull { it.spentCents } ?: 0L)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Day ${dailyPoints.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun BudgetVsActualChart(
    breakdowns: List<CategoryBreakdown>,
    modifier: Modifier = Modifier
) {
    val budgeted = breakdowns.filter { (it.budgetLimitCents ?: 0L) > 0L }
    if (budgeted.isEmpty()) return

    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        budgeted.forEach { item ->
            val limit = item.budgetLimitCents ?: 1L
            val ratio = item.spentCents.toFloat() / limit.toFloat()
            val animRatio by animateFloatAsState(
                targetValue = ratio.coerceIn(0f, 1f),
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = "budget_bar_${item.key}"
            )
            val statusColor = when {
                ratio >= 1f -> BudgetDanger
                ratio >= 0.78f -> BudgetWarn
                else -> BudgetSafe
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(item.color)
                        )
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "${FormatUtils.formatCents(item.spentCents)} / ${FormatUtils.formatCents(limit)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor
                    )
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                ) {
                    drawRoundRect(
                        color = trackColor,
                        size = size,
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                    )
                    if (animRatio > 0f) {
                        drawRoundRect(
                            color = statusColor,
                            size = Size(size.width * animRatio, size.height),
                            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SavingsGoalProgressRing(
    savedCents: Long,
    targetCents: Long,
    size: Dp = 92.dp,
    modifier: Modifier = Modifier
) {
    val rawRatio = if (targetCents > 0L) (savedCents.toFloat() / targetCents.toFloat()) else 0f
    val clampedSweep by animateFloatAsState(
        targetValue = rawRatio.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "savings_ring_sweep"
    )
    val goalReached = targetCents > 0L && savedCents >= targetCents
    val ringColor = when {
        targetCents <= 0L -> MaterialTheme.colorScheme.outline
        goalReached -> LentGreen
        else -> MaterialTheme.colorScheme.primary
    }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokeWidth = 10.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            if (targetCents > 0L && clampedSweep > 0f) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * clampedSweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (targetCents > 0L) "${(rawRatio * 100).roundToInt()}%" else "—",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = ringColor
            )
            Text(
                text = if (goalReached) "reached" else "saved",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun MonthlySavingsTrendChart(
    points: List<MonthlySavingsPoint>,
    modifier: Modifier = Modifier
) {
    val maxVal = points.maxOfOrNull { maxOf(it.savedCents, it.targetCents) }
        ?.coerceAtLeast(100L) ?: 100L
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val targetBarColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f)
    val savedBarColor = MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
        ) {
            val count = points.size.coerceAtLeast(1)
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.36f).coerceAtMost(24.dp.toPx())
            val chartHeight = size.height - 10.dp.toPx()

            drawLine(
                color = trackColor,
                start = Offset(0f, chartHeight),
                end = Offset(size.width, chartHeight),
                strokeWidth = 1.5.dp.toPx()
            )

            points.forEachIndexed { idx, point ->
                val centerX = slotWidth * idx + slotWidth / 2f
                val targetHeight = (point.targetCents.toFloat() / maxVal.toFloat()) * chartHeight
                val savedHeight = (point.savedCents.toFloat() / maxVal.toFloat()) * chartHeight

                if (point.targetCents > 0L) {
                    drawRoundRect(
                        color = targetBarColor,
                        topLeft = Offset(centerX - barWidth * 0.95f, chartHeight - targetHeight),
                        size = Size(barWidth * 0.85f, targetHeight),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                    )
                }

                val barColor = if (point.targetCents > 0L && point.savedCents >= point.targetCents) {
                    LentGreen
                } else {
                    savedBarColor
                }
                val savedX = if (point.targetCents > 0L) centerX + barWidth * 0.08f else centerX - barWidth / 2f
                if (point.savedCents > 0L) {
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(savedX, chartHeight - savedHeight),
                        size = Size(barWidth * 0.85f, savedHeight),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            points.forEach { point ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = point.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (point.savedCents > 0L) {
                            FormatUtils.formatCentsCompact(point.savedCents)
                        } else {
                            FormatUtils.formatCentsCompact(0L)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (point.targetCents > 0L && point.savedCents >= point.targetCents) {
                            LentGreen
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun YearlyCashFlowChart(
    points: List<MonthlyCashFlowPoint>,
    modifier: Modifier = Modifier
) {
    val maxVal = points.maxOfOrNull { maxOf(it.incomeCents, it.spentCents) }
        ?.coerceAtLeast(100L) ?: 100L
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val expenseColor = MaterialTheme.colorScheme.primary
    val incomeColor = LentGreen
    val totalIncome = points.sumOf { it.incomeCents }
    val totalSpent = points.sumOf { it.spentCents }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
        ) {
            val count = points.size.coerceAtLeast(1)
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.34f).coerceAtMost(14.dp.toPx())
            val chartHeight = size.height - 10.dp.toPx()

            drawLine(
                color = trackColor,
                start = Offset(0f, chartHeight),
                end = Offset(size.width, chartHeight),
                strokeWidth = 1.5.dp.toPx()
            )

            points.forEachIndexed { idx, point ->
                val centerX = slotWidth * idx + slotWidth / 2f
                val incomeH = (point.incomeCents.toFloat() / maxVal.toFloat()) * chartHeight
                val spentH = (point.spentCents.toFloat() / maxVal.toFloat()) * chartHeight

                if (point.incomeCents > 0L) {
                    drawRoundRect(
                        color = incomeColor,
                        topLeft = Offset(centerX - barWidth - 1.dp.toPx(), chartHeight - incomeH.coerceAtLeast(3.dp.toPx())),
                        size = Size(barWidth, incomeH.coerceAtLeast(3.dp.toPx())),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                }
                if (point.spentCents > 0L) {
                    drawRoundRect(
                        color = expenseColor,
                        topLeft = Offset(centerX + 1.dp.toPx(), chartHeight - spentH.coerceAtLeast(3.dp.toPx())),
                        size = Size(barWidth, spentH.coerceAtLeast(3.dp.toPx())),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEachIndexed { idx, point ->
                val showLabel = idx % 2 == 0 || idx == points.lastIndex
                Text(
                    text = if (showLabel) point.shortLabel.take(1) else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(incomeColor)
                )
                Text(
                    text = "12M Income: ${FormatUtils.formatCentsCompact(totalIncome)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = incomeColor,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(expenseColor)
                )
                Text(
                    text = "12M Spent: ${FormatUtils.formatCentsCompact(totalSpent)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}


