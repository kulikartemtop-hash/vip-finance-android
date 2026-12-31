package com.example.vipfinance.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.*
import com.example.vipfinance.ui.theme.LocalVipFinish
import com.example.vipfinance.ui.theme.VipFinish
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

/** Subtle procedural materials: no external textures, no expensive per-frame bitmap effects. */
@Composable
internal fun PremiumMaterial(modifier: Modifier = Modifier, compact: Boolean = false) {
    val finish = LocalVipFinish.current
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        when (finish.key) {
            VipStyles.SAPPHIRE -> {
                // Guilloché, like the dial of a mechanical watch. Detail sits at the right edge.
                val n = if (compact) 9 else 23
                repeat(n) { i ->
                    val phase = i.toFloat() / n
                    val path = Path()
                    path.moveTo(w * 0.39f, h * (1.12f - phase * 0.18f))
                    path.cubicTo(w * 0.64f, h * (1.15f - phase * 0.38f), w * 0.56f, h * (0.25f - phase * 0.58f), w * 1.10f, h * (0.50f - phase * 0.57f))
                    drawPath(path, finish.accent.copy(alpha = 0.13f + phase * .11f), style = Stroke(width = .65.dp.toPx()))
                }
                drawLine(Brush.linearGradient(listOf(Color.Transparent, finish.highlight.copy(alpha = .55f), Color.Transparent)), Offset(w * .40f, h * .99f), Offset(w, h * .06f), strokeWidth = 1.2.dp.toPx())
            }
            VipStyles.CARBON -> {
                val step = 7.dp.toPx()
                val bandStart = w * if (compact) .77f else .70f
                val countX = ((w - bandStart) / step).toInt() + 1
                val countY = (h / step).toInt() + 1
                for (y in 0 until countY) for (x in 0 until countX) {
                    val left = bandStart + x * step
                    val top = y * step
                    if (left >= w * (.92f - .22f * top / h)) {
                        drawRect(Color.Black.copy(alpha = if ((x + y) % 2 == 0) .24f else .08f), Offset(left, top), Size(step, step))
                        drawLine(finish.highlight.copy(alpha = .07f), Offset(left, top), Offset(left + step, top + step), strokeWidth = 1.dp.toPx())
                    }
                }
                drawLine(Brush.linearGradient(listOf(Color.Transparent, finish.accent, Color.Transparent)), Offset(w * .96f, 0f), Offset(w * .64f, h), strokeWidth = 1.3.dp.toPx())
                repeat(24) { i ->
                    val y = (i + 1) * h / 25f
                    drawLine(finish.highlight.copy(alpha = .025f), Offset(0f, y), Offset(w * .72f, y), .6.dp.toPx())
                }
            }
            else -> {
                repeat(if (compact) 3 else 5) { i ->
                    val path = Path().apply {
                        moveTo(w * (.66f + i * .06f), h * 1.08f)
                        cubicTo(w * (.58f + i * .07f), h * .42f, w * .79f, h * (.12f + i * .14f), w * 1.05f, h * (.02f + i * .18f))
                    }
                    drawPath(path, Brush.linearGradient(listOf(finish.deep.copy(alpha = .24f), finish.highlight.copy(alpha = .65f), finish.deep.copy(alpha = .16f))), style = Stroke(width = .85.dp.toPx()))
                }
                repeat(28) { i ->
                    val y = i * h / 28f
                    drawLine(finish.highlight.copy(alpha = .025f), Offset(0f, y), Offset(w, y + h * .08f), .55.dp.toPx())
                }
            }
        }
    }
}

@Composable
internal fun PremiumHomeHero(
    balance: Double, currency: String, selected: String?, hidden: Boolean,
    transactions: List<Transaction>, auto: Boolean, rates: Map<String, Double>,
    chartMode: HomeChartMode, onChartModeChange: (HomeChartMode) -> Unit, toggle: () -> Unit
) {
    val f = LocalVipFinish.current
    val monthly = remember(transactions, selected, currency, auto, rates) { monthMoney(transactions, selected, currency, auto, rates) }
    fun masked(v: Double) = if (hidden) "••••••" else money(v, currency)
    val shape = RoundedCornerShape(if (f.key == VipStyles.CARBON) 20.dp else 24.dp)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(), shape = shape,
            colors = CardDefaults.cardColors(containerColor = f.shellMid, contentColor = f.text),
            elevation = CardDefaults.cardElevation(defaultElevation = 7.dp),
            border = BorderStroke(1.2.dp, Brush.linearGradient(listOf(f.highlight, f.accent.copy(alpha = .42f), f.deep)))
        ) {
            Box(Modifier.fillMaxWidth().background(Brush.linearGradient(f.heroStops))) {
                PremiumMaterial(Modifier.matchParentSize())
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AccountBalanceWallet, null, tint = f.highlight, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (selected == null) "ОБЩИЙ БАЛАНС" else selected, color = f.text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        IconButton(onClick = toggle, modifier = Modifier.size(44.dp)) {
                            Icon(if (hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, "Скрыть или показать баланс", tint = f.highlight)
                        }
                    }
                    Text(heroBalanceText(balance, currency, hidden, serifDigits = f.key != VipStyles.CARBON), color = f.text, fontSize = 34.sp, lineHeight = 40.sp,
                        fontFamily = FontFamily.Default,
                        fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(when (f.key) { VipStyles.SAPPHIRE -> "ROYAL SAPPHIRE"; VipStyles.CARBON -> "TITANIUM CARBON"; else -> "GRAPHITE GOLD" }, color = f.highlight, fontSize = 10.sp, letterSpacing = 1.9.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PremiumKpi("Доходы за месяц", if (hidden) "••••••" else "+ " + money(monthly.income, currency), Color(0xFF77E7D6), true, Modifier.weight(1f))
            PremiumKpi("Расходы за месяц", if (hidden) "••••••" else "− " + money(monthly.expense, currency), Color(0xFFFF9DA9), false, Modifier.weight(1f))
        }
        VipCard(Modifier.fillMaxWidth(), shape = shape, borderColor = MaterialTheme.colorScheme.outline.copy(alpha = .62f)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Движение денег", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Текущий месяц", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                HomeChartSelector(chartMode, onChartModeChange, f)
                when {
                    hidden -> Text("Суммы скрыты", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    monthly.income == 0.0 && monthly.expense == 0.0 -> Text("Пока нет операций за этот месяц", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    else -> Crossfade(targetState = chartMode, animationSpec = tween(180), label = "homeChartMode") { mode ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            when (mode) {
                                HomeChartMode.LINE -> LineFlow(monthly, currency, f)
                                HomeChartMode.BARS -> BarsFlow(monthly, currency, f)
                                HomeChartMode.RING -> RingFlow(monthly, currency, f)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Theme-colored segmented control; appearance changes never change the selected chart. */
@Composable
private fun HomeChartSelector(selected: HomeChartMode, onSelected: (HomeChartMode) -> Unit, f: VipFinish) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(f.deep.copy(alpha = .26f))
            .border(1.dp, f.accent.copy(alpha = .22f), shape)
            .padding(3.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        HomeChartMode.entries.forEach { mode ->
            val active = mode == selected
            val fill by animateColorAsState(
                if (active) f.accent.copy(alpha = .18f) else Color.Transparent,
                animationSpec = tween(200), label = "chartSelection"
            )
            val tint by animateColorAsState(
                if (active) f.highlight else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(200), label = "chartSelectionText"
            )
            val segment = RoundedCornerShape(11.dp)
            Row(
                Modifier.weight(1f).heightIn(min = 44.dp).clip(segment)
                    .background(fill)
                    .border(1.dp, if (active) f.accent.copy(alpha = .65f) else Color.Transparent, segment)
                    .selectable(selected = active, onClick = { onSelected(mode) }, role = Role.Tab)
                    .padding(horizontal = 3.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    when (mode) {
                        HomeChartMode.LINE -> Icons.Rounded.ShowChart
                        HomeChartMode.BARS -> Icons.Rounded.BarChart
                        HomeChartMode.RING -> Icons.Rounded.DonutLarge
                    },
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(17.dp)
                )
                Text(mode.label, color = tint, style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun PremiumKpi(title: String, amount: String, tint: Color, income: Boolean, modifier: Modifier) {
    val f = LocalVipFinish.current
    val shape = RoundedCornerShape(15.dp)
    Box(modifier.clip(shape).background(Brush.linearGradient(f.cardStops)).border(1.dp, f.accent.copy(alpha = .26f), shape)) {
        Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (income) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward, null, tint = tint, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(title, color = f.muted, style = MaterialTheme.typography.labelSmall, maxLines = 2)
            }
            Text(amount, color = tint, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun LineFlow(monthly: MonthMoney, currency: String, f: VipFinish) {
    val points = monthly.dailyNet
    val low = minOf(0.0, points.minOrNull() ?: 0.0)
    val high = maxOf(0.0, points.maxOrNull() ?: 0.0)
    val range = (high - low).coerceAtLeast(1.0)
    Canvas(Modifier.fillMaxWidth().height(80.dp).semantics { contentDescription = "График чистого денежного потока" }) {
        val w = size.width; val h = size.height
        val path = Path()
        val shade = Path()
        val zero = h - ((0.0 - low) / range * h).toFloat()
        repeat(3) { i ->
            val y = h * i / 2f
            drawLine(f.muted.copy(alpha = .16f), Offset(0f,y),Offset(w,y),.7.dp.toPx())
        }
        points.forEachIndexed { index, value ->
            val x = w * index / points.lastIndex.coerceAtLeast(1)
            val y = h - ((value - low) / range * h).toFloat()
            if (index == 0) { path.moveTo(x,y); shade.moveTo(x,zero); shade.lineTo(x,y) }
            else { path.lineTo(x,y); shade.lineTo(x,y) }
        }
        shade.lineTo(w,zero); shade.close()
        drawPath(shade, Brush.verticalGradient(listOf(f.accent.copy(alpha = .36f), f.accent.copy(alpha = .07f))))
        drawPath(path, f.accent, style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("1-е число", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Сегодня", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text("Итого: " + money(monthly.income - monthly.expense, currency), fontWeight = FontWeight.Bold, color = if (monthly.income >= monthly.expense) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error)
}

@Composable
private fun RingFlow(monthly: MonthMoney, currency: String, f: VipFinish) {
    val sum = monthly.income + monthly.expense
    val portion = if (sum > 0) (monthly.income / sum).toFloat().coerceIn(0f,1f) else 0f
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Canvas(Modifier.size(90.dp).semantics { contentDescription = "Круговой индикатор доходов и расходов" }) {
            val stroke = 11.dp.toPx()
            val top = Offset(stroke,stroke)
            val d = Size(size.width-2*stroke,size.height-2*stroke)
            drawArc(f.muted.copy(alpha = .5f), -90f,360f,false,topLeft=top,size=d,style=Stroke(stroke))
            if (portion > 0f) drawArc(Brush.sweepGradient(listOf(f.deep,f.accent,f.highlight,f.deep)), -90f,360f*portion,false,topLeft=top,size=d,style=Stroke(stroke,cap=StrokeCap.Round))
            drawCircle(f.highlight.copy(alpha=.18f), radius = size.minDimension / 2f - 1.dp.toPx(), style = Stroke(1.dp.toPx()))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Доходы", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            Text(money(monthly.income, currency), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("Расходы", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            Text(money(monthly.expense, currency), fontWeight = FontWeight.Bold)
            Text("Итого: " + money(monthly.income-monthly.expense,currency), fontWeight = FontWeight.Bold, color = if (monthly.income >= monthly.expense) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun BarsFlow(monthly: MonthMoney, currency: String, f: VipFinish) {
    val maxAmount = max(monthly.income, monthly.expense).coerceAtLeast(1.0)
    val barLabels = listOf("Доходы" to monthly.income, "Расходы" to monthly.expense)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.weight(1f).semantics { contentDescription = "Полосовой график доходов и расходов" }, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            barLabels.forEachIndexed { index, (label, amount) ->
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(7.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                    Box(Modifier.fillMaxWidth((amount/maxAmount).toFloat().coerceIn(0f,1f)).fillMaxHeight().background(Brush.horizontalGradient(if (index==0) listOf(f.deep, f.accent) else listOf(f.muted, f.highlight))))
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Категории расходов", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (monthly.categoryExpenses.isEmpty()) Text("Нет расходов", style = MaterialTheme.typography.bodySmall)
            monthly.categoryExpenses.take(2).forEach { (category, amount) ->
                Text(category, style = MaterialTheme.typography.labelSmall, maxLines=1, overflow=TextOverflow.Ellipsis)
                Text(money(amount,currency), color = MaterialTheme.colorScheme.primary, fontWeight=FontWeight.Bold, style=MaterialTheme.typography.labelMedium, maxLines=2)
            }
        }
    }
    Text("Итого: " + money(monthly.income-monthly.expense,currency), fontWeight = FontWeight.Bold, color = if (monthly.income>=monthly.expense) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error)
}
