package com.example.vipfinance.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.atan2
import kotlin.math.hypot
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal data class DonutSlice(
    val label: String,
    val value: Double,
    val color: Color
)

/** Angle measured clockwise from 12 o'clock, matching the arc renderer. */
internal fun donutSliceAt(slices: List<DonutSlice>, angle: Double): DonutSlice? {
    if (!angle.isFinite()) return null
    val valid = slices.filter { it.value.isFinite() && it.value > 0.0 }
    val total = valid.sumOf { it.value }
    if (total <= 0.0 || !total.isFinite()) return null
    val fraction = ((angle % 360.0 + 360.0) % 360.0) / 360.0
    var cumulative = 0.0
    for (slice in valid) {
        cumulative += slice.value / total
        if (fraction < cumulative) return slice
    }
    return valid.lastOrNull()
}

@Composable
internal fun VipDonutChart(
    slices: List<DonutSlice>,
    centerTitle: String,
    centerValue: String,
    modifier: Modifier = Modifier,
    size: Dp = 196.dp,
    strokeWidth: Dp = 24.dp,
    selectedLabel: String? = null,
    selectionDescription: String? = null,
    onSelect: ((String?) -> Unit)? = null
) {
    val total = remember(slices) { slices.sumOf { it.value }.coerceAtLeast(0.0001) }
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(slices) { started = true }
    val sweepProgress by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "donutSweep"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val latestSelect by rememberUpdatedState(onSelect)
    val latestSelected by rememberUpdatedState(selectedLabel)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize().then(if (onSelect != null) Modifier.pointerInput(slices, strokeWidth) {
                detectTapGestures { point ->
                    val x = point.x - this.size.width / 2f
                    val y = point.y - this.size.height / 2f
                    val radial = hypot(x.toDouble(), y.toDouble())
                    val outer = minOf(this.size.width, this.size.height) / 2.0
                    val stroke = strokeWidth.toPx().toDouble()
                    if (radial in (outer - stroke * 1.25)..(outer + stroke * .15)) {
                        val angle = (Math.toDegrees(atan2(y.toDouble(), x.toDouble())) + 450.0) % 360.0
                        val slice = donutSliceAt(slices, angle)
                        if (slice != null) latestSelect?.invoke(if (latestSelected == slice.label) null else slice.label)
                    }
                }
            } else Modifier)) {
                val strokePx = strokeWidth.toPx()
                val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
                val topLeft = Offset(strokePx / 2f, strokePx / 2f)

                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )

                var currentAngle = -90f
                val gap = if (slices.size > 1) 4f else 0f
                slices.forEach { slice ->
                    val fraction = (slice.value / total).toFloat()
                    val fullSweep = (fraction * 360f - gap).coerceAtLeast(2f)
                    val animatedSweep = fullSweep * sweepProgress
                    val isDimmed = selectedLabel != null && selectedLabel != slice.label
                    val activeStroke = if (selectedLabel == slice.label) strokePx * 1.15f else strokePx

                    drawArc(
                        color = if (isDimmed) slice.color.copy(alpha = 0.28f) else slice.color,
                        startAngle = currentAngle + gap / 2f,
                        sweepAngle = animatedSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = activeStroke, cap = StrokeCap.Round)
                    )
                    currentAngle += fraction * 360f
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                Text(
                    text = centerTitle.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 0.8.sp,
                    maxLines = 1
                )
                Text(
                    text = centerValue,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        }

        if (slices.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                slices.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { slice ->
                            val pct = ((slice.value / total) * 100.0).toInt()
                            val selected = selectedLabel == slice.label
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .then(if (selectionDescription != null) Modifier.semantics { contentDescription = "$selectionDescription: ${slice.label}" } else Modifier)
                                    .clickable(enabled = onSelect != null) {
                                        onSelect?.invoke(if (selected) null else slice.label)
                                    },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) slice.color.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(Modifier.size(9.dp).clip(CircleShape).background(slice.color))
                                    Text(
                                        slice.label,
                                        modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                    Text(
                                        "$pct%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = slice.color
                                    )
                                }
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
internal fun VipHealthGauge(
    score: Int,
    modifier: Modifier = Modifier
) {
    val clamped = score.coerceIn(0, 100)
    val animated by animateFloatAsState(
        targetValue = clamped / 100f,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "healthGauge"
    )
    val gaugeColor = when {
        clamped >= 70 -> MaterialTheme.colorScheme.tertiary
        clamped >= 45 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.error
    }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Box(modifier = modifier.size(110.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val stroke = 11.dp.toPx()
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(stroke / 2f, stroke / 2f)
            drawArc(
                color = trackColor,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = gaugeColor,
                startAngle = 140f,
                sweepAngle = 260f * animated,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "$clamped",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = gaugeColor
            )
            Text(
                "из 100",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}


@Composable
internal fun VipSpendingHeatmap(
    transactions: List<com.example.vipfinance.Transaction>,
    currency: String,
    auto: Boolean,
    rates: Map<String, Double>
) {
    val calToday = java.util.Calendar.getInstance()
    val dailyTotals = remember(transactions, currency, auto, rates) {
        val now = System.currentTimeMillis()
        val expenses = transactions.filter { !it.income && it.operationType != "transfer" && it.timestamp <= now }
        (41 downTo 0).map { offset ->
            val d = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -offset) }
            val start = (d.clone() as java.util.Calendar).apply { set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0) }.timeInMillis
            val end = (d.clone() as java.util.Calendar).apply { set(java.util.Calendar.HOUR_OF_DAY, 23); set(java.util.Calendar.MINUTE, 59); set(java.util.Calendar.SECOND, 59); set(java.util.Calendar.MILLISECOND, 999) }.timeInMillis
            val sum = expenses.filter { it.timestamp in start..end }.sumOf { com.example.vipfinance.conv(it.amount, it.currency, currency, auto, rates) }
            val label = java.text.SimpleDateFormat("dd.MM", java.util.Locale.getDefault()).format(d.time)
            label to sum
        }
    }

    val maxDay = remember(dailyTotals) { (dailyTotals.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0) }
    val currentNoSpendStreak = remember(dailyTotals) {
        var streak = 0
        for (i in dailyTotals.lastIndex downTo 0) {
            if (dailyTotals[i].second <= 0.001) streak++ else break
        }
        streak
    }
    val bestNoSpendStreak = remember(dailyTotals) {
        var best = 0
        var cur = 0
        dailyTotals.forEach { (_, s) ->
            if (s <= 0.001) { cur++; if (cur > best) best = cur } else cur = 0
        }
        best
    }
    var tappedDay by remember { mutableStateOf<Pair<String, Double>?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricCard("Дней без трат", "$currentNoSpendStreak дн.", MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
            MetricCard("Рекорд (6 нед.)", "$bestNoSpendStreak дн.", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
        }

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            dailyTotals.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    week.forEach { (lbl, amt) ->
                        val ratio = (amt / maxDay).toFloat().coerceIn(0f, 1f)
                        val cellColor = when {
                            amt <= 0.001 -> MaterialTheme.colorScheme.surfaceVariant
                            ratio < 0.25f -> ObsidianTokens.Gold.copy(alpha = 0.28f)
                            ratio < 0.55f -> ObsidianTokens.Gold.copy(alpha = 0.55f)
                            ratio < 0.82f -> ObsidianTokens.Gold.copy(alpha = 0.82f)
                            else -> ObsidianTokens.Coral.copy(alpha = 0.90f)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1.15f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(cellColor)
                                .clickable { tappedDay = lbl to amt },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                lbl.substringBefore("."),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ratio >= 0.55f) Color(0xFF181204) else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (ratio >= 0.55f) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        tappedDay?.let { (lbl, amt) ->
            Text(
                "$lbl: ${if (amt <= 0.001) "День без трат ✓" else com.example.vipfinance.money(amt, currency)}",
                style = MaterialTheme.typography.labelMedium,
                color = if (amt <= 0.001) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
