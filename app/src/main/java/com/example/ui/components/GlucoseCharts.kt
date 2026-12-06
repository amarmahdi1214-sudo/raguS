package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GlucoseConverter
import com.example.data.GlucoseReading
import com.example.data.GlucoseStatus
import com.example.data.UserGlucoseSettings
import com.example.ui.ContextAverageStat
import com.example.ui.DailySpreadPoint
import com.example.ui.TimeInRangeBreakdown
import com.example.ui.formatPercentage
import com.example.ui.theme.LocalGlucoseColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun GlucoseTrendChartCard(
    readingsAsc: List<GlucoseReading>,
    settings: UserGlucoseSettings,
    modifier: Modifier = Modifier
) {
    val glucoseColors = LocalGlucoseColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val surfaceColor = MaterialTheme.colorScheme.surface
    val unit = settings.unit

    var selectedIndex by remember(readingsAsc) {
        mutableStateOf(if (readingsAsc.isNotEmpty()) readingsAsc.lastIndex else null)
    }

    val minVal = remember(readingsAsc, settings) {
        val dataMin = readingsAsc.minOfOrNull { it.valueInt } ?: settings.lowInt
        (minOf(dataMin, settings.lowInt) - 20).coerceAtLeast(20).toFloat()
    }
    val maxVal = remember(readingsAsc, settings) {
        val dataMax = readingsAsc.maxOfOrNull { it.valueInt } ?: settings.highInt
        (maxOf(dataMax, settings.highInt) + 25).coerceAtMost(820).toFloat()
    }

    val dateTimeFmt = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }
    val axisDateFmt = remember { SimpleDateFormat("M/d", Locale.getDefault()) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("glucose_trend_chart_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.label_glucose_trend),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Target ${GlucoseConverter.formatValue(settings.lowInt, unit)}–${GlucoseConverter.formatValue(settings.highInt, unit)} ${unit.shortLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (readingsAsc.isNotEmpty()) {
                    Text(
                        text = "${readingsAsc.size} pts",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Selected point inspector pill
            val inspected = selectedIndex?.let { idx -> readingsAsc.getOrNull(idx) }
            AnimatedVisibility(visible = inspected != null) {
                inspected?.let { reading ->
                    val status = GlucoseConverter.classify(reading.valueInt, reading.mealContext, settings)
                    val statusColor = statusColorFor(status)
                    Surface(
                        color = statusColor.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(statusColor)
                                )
                                Text(
                                    text = "${GlucoseConverter.formatValue(reading.valueInt, unit)} ${unit.shortLabel}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = reading.mealContext.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = dateTimeFmt.format(Date(reading.effectiveTimeMillis)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (readingsAsc.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No readings in this window yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Y-Axis Labels
                    Column(
                        modifier = Modifier
                            .height(190.dp)
                            .padding(end = 8.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        val midVal = (minVal + maxVal) / 2f
                        Text(
                            text = GlucoseConverter.formatAxisValue(maxVal, unit),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = GlucoseConverter.formatAxisValue(midVal, unit),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = GlucoseConverter.formatAxisValue(minVal, unit),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Interactive Chart Canvas
                    val pointXPositions = remember { mutableListOf<Float>() }
                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .height(190.dp)
                            .pointerInput(readingsAsc) {
                                detectTapGestures { tapOffset ->
                                    if (pointXPositions.isNotEmpty()) {
                                        var nearestIdx = 0
                                        var minDistance = Float.MAX_VALUE
                                        pointXPositions.forEachIndexed { index, xPos ->
                                            val dist = abs(tapOffset.x - xPos)
                                            if (dist < minDistance) {
                                                minDistance = dist
                                                nearestIdx = index
                                            }
                                        }
                                        selectedIndex = nearestIdx
                                    }
                                }
                            }
                    ) {
                        val width = size.width
                        val height = size.height
                        val padV = 12.dp.toPx()
                        val padH = 10.dp.toPx()
                        val chartW = (width - padH * 2f).coerceAtLeast(1f)
                        val chartH = (height - padV * 2f).coerceAtLeast(1f)
                        val span = (maxVal - minVal).coerceAtLeast(10f)

                        fun yFor(value: Float): Float {
                            val norm = ((value - minVal) / span).coerceIn(0f, 1f)
                            return padV + chartH * (1f - norm)
                        }

                        // Target range shaded band
                        val targetHighY = yFor(settings.highInt.toFloat())
                        val targetLowY = yFor(settings.lowInt.toFloat())
                        drawRect(
                            color = glucoseColors.inRange.copy(alpha = 0.10f),
                            topLeft = Offset(0f, targetHighY),
                            size = Size(width, (targetLowY - targetHighY).coerceAtLeast(2f))
                        )

                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        drawLine(
                            color = glucoseColors.inRange.copy(alpha = 0.45f),
                            start = Offset(0f, targetHighY),
                            end = Offset(width, targetHighY),
                            strokeWidth = 1.2.dp.toPx(),
                            pathEffect = dashEffect
                        )
                        drawLine(
                            color = glucoseColors.low.copy(alpha = 0.45f),
                            start = Offset(0f, targetLowY),
                            end = Offset(width, targetLowY),
                            strokeWidth = 1.2.dp.toPx(),
                            pathEffect = dashEffect
                        )

                        // Compute node offsets
                        pointXPositions.clear()
                        val minTime = readingsAsc.first().effectiveTimeMillis
                        val maxTime = readingsAsc.last().effectiveTimeMillis
                        val timeSpan = (maxTime - minTime).coerceAtLeast(1L)

                        val offsets = readingsAsc.mapIndexed { index, reading ->
                            val x = if (readingsAsc.size == 1) {
                                padH + chartW / 2f
                            } else if (maxTime > minTime) {
                                val frac = (reading.effectiveTimeMillis - minTime).toFloat() / timeSpan.toFloat()
                                padH + chartW * frac
                            } else {
                                padH + chartW * (index.toFloat() / (readingsAsc.size - 1).toFloat())
                            }
                            pointXPositions.add(x)
                            Offset(x, yFor(reading.valueInt.toFloat()))
                        }

                        // Smooth curve path + area fill
                        if (offsets.size >= 2) {
                            val linePath = Path().apply {
                                moveTo(offsets.first().x, offsets.first().y)
                                for (i in 0 until offsets.lastIndex) {
                                    val p0 = offsets[i]
                                    val p1 = offsets[i + 1]
                                    val ctrlX = (p0.x + p1.x) / 2f
                                    cubicTo(ctrlX, p0.y, ctrlX, p1.y, p1.x, p1.y)
                                }
                            }
                            val fillPath = Path().apply {
                                addPath(linePath)
                                lineTo(offsets.last().x, height - padV)
                                lineTo(offsets.first().x, height - padV)
                                close()
                            }
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        primaryColor.copy(alpha = 0.24f),
                                        primaryColor.copy(alpha = 0.01f)
                                    ),
                                    startY = padV,
                                    endY = height - padV
                                )
                            )
                            drawPath(
                                path = linePath,
                                color = primaryColor,
                                style = Stroke(
                                    width = 2.6.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }

                        // Vertical cursor line on selected point
                        selectedIndex?.let { idx ->
                            offsets.getOrNull(idx)?.let { selOffset ->
                                drawLine(
                                    color = outlineColor,
                                    start = Offset(selOffset.x, padV),
                                    end = Offset(selOffset.x, height - padV),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = dashEffect
                                )
                            }
                        }

                        // Data point markers
                        offsets.forEachIndexed { index, pt ->
                            val reading = readingsAsc[index]
                            val dotColor = when (GlucoseConverter.classify(reading.valueInt, reading.mealContext, settings)) {
                                GlucoseStatus.LOW -> glucoseColors.low
                                GlucoseStatus.IN_RANGE -> glucoseColors.inRange
                                GlucoseStatus.ELEVATED -> glucoseColors.elevated
                                GlucoseStatus.HIGH -> glucoseColors.high
                            }
                            val isSelected = index == selectedIndex
                            val outerRadius = if (isSelected) 7.dp.toPx() else 4.2.dp.toPx()
                            if (isSelected) {
                                drawCircle(
                                    color = dotColor.copy(alpha = 0.25f),
                                    radius = 12.dp.toPx(),
                                    center = pt
                                )
                            }
                            drawCircle(
                                color = surfaceColor,
                                radius = outerRadius + 1.5.dp.toPx(),
                                center = pt
                            )
                            drawCircle(
                                color = dotColor,
                                radius = outerRadius,
                                center = pt
                            )
                        }
                    }
                }

                // X-Axis start/mid/end dates
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 34.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val startLabel = axisDateFmt.format(Date(readingsAsc.first().effectiveTimeMillis))
                    val endLabel = axisDateFmt.format(Date(readingsAsc.last().effectiveTimeMillis))
                    Text(
                        text = startLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (readingsAsc.size >= 3) {
                        val mid = readingsAsc[readingsAsc.size / 2]
                        Text(
                            text = axisDateFmt.format(Date(mid.effectiveTimeMillis)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = endLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun TimeInRangeCard(
    breakdown: TimeInRangeBreakdown,
    modifier: Modifier = Modifier
) {
    val glucoseColors = LocalGlucoseColors.current
    val inRangeAnim by animateFloatAsState(
        targetValue = breakdown.inRangePercent,
        animationSpec = tween(durationMillis = 500),
        label = "tir_in_range"
    )
    val lowAnim by animateFloatAsState(
        targetValue = breakdown.lowPercent,
        animationSpec = tween(durationMillis = 500),
        label = "tir_low"
    )
    val elevatedAnim by animateFloatAsState(
        targetValue = breakdown.elevatedPercent,
        animationSpec = tween(durationMillis = 500),
        label = "tir_elevated"
    )
    val highAnim by animateFloatAsState(
        targetValue = breakdown.highPercent,
        animationSpec = tween(durationMillis = 500),
        label = "tir_high"
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("time_in_range_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = stringResource(R.string.label_time_in_range),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${formatPercentage(breakdown.inRangePercent)} In Target",
                    style = MaterialTheme.typography.labelLarge,
                    color = glucoseColors.inRange
                )
            }

            // Segmented horizontal distribution bar
            if (breakdown.totalCount == 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(20.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                        .clip(RoundedCornerShape(11.dp)),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (lowAnim > 0.5f) {
                        Box(
                            modifier = Modifier
                                .weight(lowAnim.coerceAtLeast(1f))
                                .height(22.dp)
                                .background(glucoseColors.low)
                        )
                    }
                    if (inRangeAnim > 0.5f) {
                        Box(
                            modifier = Modifier
                                .weight(inRangeAnim.coerceAtLeast(1f))
                                .height(22.dp)
                                .background(glucoseColors.inRange)
                        )
                    }
                    if (elevatedAnim > 0.5f) {
                        Box(
                            modifier = Modifier
                                .weight(elevatedAnim.coerceAtLeast(1f))
                                .height(22.dp)
                                .background(glucoseColors.elevated)
                        )
                    }
                    if (highAnim > 0.5f) {
                        Box(
                            modifier = Modifier
                                .weight(highAnim.coerceAtLeast(1f))
                                .height(22.dp)
                                .background(glucoseColors.high)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                RangeLegendItem(
                    label = "Low",
                    percent = formatPercentage(breakdown.lowPercent),
                    count = breakdown.lowCount,
                    color = glucoseColors.low
                )
                RangeLegendItem(
                    label = "Target",
                    percent = formatPercentage(breakdown.inRangePercent),
                    count = breakdown.inRangeCount,
                    color = glucoseColors.inRange
                )
                RangeLegendItem(
                    label = "Elevated",
                    percent = formatPercentage(breakdown.elevatedPercent),
                    count = breakdown.elevatedCount,
                    color = glucoseColors.elevated
                )
                RangeLegendItem(
                    label = "High",
                    percent = formatPercentage(breakdown.highPercent),
                    count = breakdown.highCount,
                    color = glucoseColors.high
                )
            }
        }
    }
}

@Composable
private fun RangeLegendItem(
    label: String,
    percent: String,
    count: Int,
    color: Color
) {
    Column(horizontalAlignment = Alignment.Start) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = "$percent ($count)",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun MealContextChartCard(
    contextStats: List<ContextAverageStat>,
    settings: UserGlucoseSettings,
    modifier: Modifier = Modifier
) {
    val glucoseColors = LocalGlucoseColors.current
    val unit = settings.unit
    val maxScale = remember(contextStats, settings) {
        val highest = contextStats.maxOfOrNull { it.averageMgDl.toFloat() } ?: settings.highInt.toFloat()
        maxOf(highest + 20f, settings.highInt.toFloat() + 30f)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("meal_context_chart_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.label_meal_context_avg),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (contextStats.isEmpty()) {
                Text(
                    text = "Log readings across Fasting, Pre-Meal, or Post-Meal to compare context averages.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                contextStats.forEach { stat ->
                    val status = GlucoseConverter.classify(
                        valueMgDl = stat.averageMgDl.toInt(),
                        context = stat.context,
                        settings = settings
                    )
                    val barColor = statusColorFor(status)
                    val fraction = (stat.averageMgDl.toFloat() / maxScale).coerceIn(0.08f, 1f)
                    val animFraction by animateFloatAsState(
                        targetValue = fraction,
                        animationSpec = tween(450),
                        label = "ctx_${stat.context.name}"
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${stat.context.displayName} (${stat.count})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${GlucoseConverter.formatValue(stat.averageMgDl, unit)} ${unit.shortLabel}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = barColor
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animFraction)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(barColor)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DailySpreadChartCard(
    dailySpread: List<DailySpreadPoint>,
    settings: UserGlucoseSettings,
    modifier: Modifier = Modifier
) {
    val glucoseColors = LocalGlucoseColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val surfaceColor = MaterialTheme.colorScheme.surface
    val unit = settings.unit

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_spread_chart_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.label_daily_spread),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (dailySpread.isEmpty()) {
                Text(
                    text = "Daily high-low spread bars will appear once readings are logged.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val minVal = (minOf(
                    dailySpread.minOf { it.minMgDl },
                    settings.lowInt
                ) - 15).coerceAtLeast(20).toFloat()
                val maxVal = (maxOf(
                    dailySpread.maxOf { it.maxMgDl },
                    settings.highInt
                ) + 20).coerceAtMost(820).toFloat()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .height(150.dp)
                            .padding(end = 8.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = GlucoseConverter.formatAxisValue(maxVal, unit),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = GlucoseConverter.formatAxisValue((minVal + maxVal) / 2f, unit),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = GlucoseConverter.formatAxisValue(minVal, unit),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .height(150.dp)
                    ) {
                        val width = size.width
                        val height = size.height
                        val padV = 10.dp.toPx()
                        val chartH = (height - padV * 2f).coerceAtLeast(1f)
                        val span = (maxVal - minVal).coerceAtLeast(10f)

                        fun yFor(v: Float): Float {
                            val norm = ((v - minVal) / span).coerceIn(0f, 1f)
                            return padV + chartH * (1f - norm)
                        }

                        val targetHighY = yFor(settings.highInt.toFloat())
                        val targetLowY = yFor(settings.lowInt.toFloat())
                        drawRect(
                            color = glucoseColors.inRange.copy(alpha = 0.10f),
                            topLeft = Offset(0f, targetHighY),
                            size = Size(width, (targetLowY - targetHighY).coerceAtLeast(2f))
                        )

                        val slotW = width / dailySpread.size.coerceAtLeast(1)
                        val barW = (slotW * 0.42f).coerceIn(6.dp.toPx(), 18.dp.toPx())

                        dailySpread.forEachIndexed { idx, pt ->
                            val cx = slotW * idx + slotW / 2f
                            val topY = yFor(pt.maxMgDl.toFloat())
                            val bottomY = yFor(pt.minMgDl.toFloat())
                            val barH = (bottomY - topY).coerceAtLeast(6.dp.toPx())

                            drawRoundRect(
                                color = primaryColor.copy(alpha = 0.35f),
                                topLeft = Offset(cx - barW / 2f, topY),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                            )

                            val avgY = yFor(pt.avgMgDl.toFloat())
                            drawCircle(
                                color = surfaceColor,
                                radius = 4.5.dp.toPx(),
                                center = Offset(cx, avgY)
                            )
                            drawCircle(
                                color = primaryColor,
                                radius = 3.dp.toPx(),
                                center = Offset(cx, avgY)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 34.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = dailySpread.first().label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (dailySpread.size > 2) {
                        Text(
                            text = dailySpread[dailySpread.size / 2].label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = dailySpread.last().label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun statusColorFor(status: GlucoseStatus): Color {
    val colors = LocalGlucoseColors.current
    return when (status) {
        GlucoseStatus.LOW -> colors.low
        GlucoseStatus.IN_RANGE -> colors.inRange
        GlucoseStatus.ELEVATED -> colors.elevated
        GlucoseStatus.HIGH -> colors.high
    }
}

@Composable
fun statusContainerColorFor(status: GlucoseStatus): Color {
    val colors = LocalGlucoseColors.current
    return when (status) {
        GlucoseStatus.LOW -> colors.lowContainer
        GlucoseStatus.IN_RANGE -> colors.inRangeContainer
        GlucoseStatus.ELEVATED -> colors.elevatedContainer
        GlucoseStatus.HIGH -> colors.highContainer
    }
}
