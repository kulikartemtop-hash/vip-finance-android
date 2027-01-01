package com.example.vipfinance.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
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


@Composable
internal fun PremiumHomeHero(
    balance: Double, currency: String, selected: String?, hidden: Boolean,
    transactions: List<Transaction>, auto: Boolean, rates: Map<String, Double>,
    chartMode: HomeChartMode, onChartModeChange: (HomeChartMode) -> Unit, toggle: () -> Unit,
    pulse: FinancialPulse? = null, includeFlow: Boolean = true
) {
    val f = LocalVipFinish.current
    val shape = RoundedCornerShape(if (f.key == VipStyles.CARBON) 20.dp else 24.dp)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(), shape = shape,
            colors = CardDefaults.cardColors(containerColor = f.shellMid, contentColor = f.text),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            border = BorderStroke(.8.dp, Brush.linearGradient(listOf(f.highlight.copy(.8f), f.accent.copy(alpha = .28f), f.deep)))
        ) {
            Box(Modifier.fillMaxWidth().background(Brush.linearGradient(f.heroStops))) {
                PremiumMaterial(Modifier.matchParentSize())
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AccountBalanceWallet, null, tint = f.highlight, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (selected == null) "ОБЩИЙ БАЛАНС" else selected, color = f.text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        IconButton(onClick = toggle, modifier = Modifier.size(44.dp)) {
                            Icon(if (hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, "Скрыть или показать баланс", tint = f.highlight)
                        }
                    }
                    HeroAmount(balance, currency, hidden, f)
                    Text(when (f.key) { VipStyles.SAPPHIRE -> "ROYAL SAPPHIRE"; VipStyles.CARBON -> "TITANIUM CARBON"; else -> "GRAPHITE GOLD" }, color = f.highlight, fontSize = 11.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.SemiBold)
                    if (pulse != null) {
                        HorizontalDivider(color = f.highlight.copy(.30f))
                        HeroDailyAvailable(pulse, selected, hidden, f)
                    }
                }
            }
        }
        if (includeFlow) PremiumHomeMoneyFlow(currency, selected, hidden, transactions, auto, rates, chartMode, onChartModeChange)
    }
}

/** The estimate is for all visible accounts, not the currently selected card. */
@Composable
private fun HeroDailyAvailable(pulse: FinancialPulse, selected: String?, hidden: Boolean, f: VipFinish) {
    val value = when {
        hidden -> "••••••"
        pulse.availableToday == null -> "—"
        else -> money(pulse.availableToday, pulse.currency)
    }
    val note = when {
        hidden -> "Суммы скрыты"
        pulse.availableToday == null && pulse.incomplete -> "Нужны курсы валют"
        pulse.availableToday == null -> "Добавьте счёт для расчёта"
        selected != null -> "Ориентир по всем видимым счетам"
        pulse.availableToday == 0.0 -> "Сначала обязательные платежи"
        else -> "Ориентир, не банковский лимит"
    }
    val tint = if (!hidden && pulse.availableToday == 0.0) Color(0xFFFF9DA9) else f.highlight
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val compact = maxWidth.value / LocalDensity.current.fontScale < 250f
        val label: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Доступно сегодня", color = f.text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(note, color = f.muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        val amount: @Composable () -> Unit = {
            BasicText(value, modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold, color = tint,
                    fontFeatureSettings = "tnum", shadow = Shadow(Color.Black.copy(.7f), Offset(0f, 1f), 2f), textAlign = if (compact) androidx.compose.ui.text.style.TextAlign.Start else androidx.compose.ui.text.style.TextAlign.End),
                autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 22.sp),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (compact) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { label(); amount() }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1.15f)) { label() }
                Box(Modifier.weight(1f)) { amount() }
            }
        }
    }
}

/** A single quiet surface replaces two KPI cards and a separately framed chart. */
@Composable
internal fun PremiumHomeMoneyFlow(
    currency: String, selected: String?, hidden: Boolean,
    transactions: List<Transaction>, auto: Boolean, rates: Map<String, Double>,
    chartMode: HomeChartMode, onChartModeChange: (HomeChartMode) -> Unit,
    onDrilldown: ((String, Set<Long>) -> Unit)? = null,
    now: Long = System.currentTimeMillis()
) {
    val f = LocalVipFinish.current
    val monthly = remember(transactions, selected, currency, auto, rates, now / 60_000L) { monthMoney(transactions, selected, currency, auto, rates, now) }
    val colors = MaterialTheme.colorScheme
    val scope = if (selected == null) "Главная · Текущий месяц" else "Главная · Текущий месяц · $selected"
    val shape = RoundedCornerShape(22.dp)
    // Keep the text in the actual light/dark palette, rather than pastel text on a dark extra frame.
    Surface(Modifier.fillMaxWidth(), shape = shape, color = colors.surface) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Движение денег", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Текущий месяц", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PremiumKpi("Доходы за месяц", if (hidden) "••••••" else "+ " + money(monthly.income, currency), colors.tertiary, true, Modifier.weight(1f).then(if (!hidden && onDrilldown != null) Modifier.clickable(enabled = monthly.incomeIds.isNotEmpty()) { onDrilldown("$scope · Доходы", monthly.incomeIds) } else Modifier))
                PremiumKpi("Расходы за месяц", if (hidden) "••••••" else "− " + money(monthly.expense, currency), colors.error, false, Modifier.weight(1f).then(if (!hidden && onDrilldown != null) Modifier.clickable(enabled = monthly.expenseIds.isNotEmpty()) { onDrilldown("$scope · Расходы", monthly.expenseIds) } else Modifier))
            }
            if (!hidden && monthly.omitted > 0) Text("Не учтено операций без курса: ${monthly.omitted}", style = MaterialTheme.typography.labelSmall, color = colors.error)
            HomeChartSelector(chartMode, onChartModeChange, f)
            when {
                hidden -> Text("Суммы скрыты", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                monthly.income == 0.0 && monthly.expense == 0.0 -> Text("Пока нет операций за этот месяц", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                else -> Crossfade(targetState = chartMode, animationSpec = tween(180), label = "homeChartMode") { mode ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        when (mode) {
                            HomeChartMode.LINE -> LineFlow(monthly, currency, f, onDrilldown?.let { { it("$scope · Все операции", monthly.operationIds) } })
                            HomeChartMode.BARS -> BarsFlow(monthly, currency, f, scope, onDrilldown)
                            HomeChartMode.RING -> RingFlow(monthly, currency, f, onDrilldown?.let { { it("$scope · Все операции", monthly.operationIds) } })
                        }
                    }
                }
            }
            if (!hidden && onDrilldown != null && monthly.operationIds.isNotEmpty()) {
                TextButton(onClick = { onDrilldown("$scope · Все операции", monthly.operationIds) }, modifier = Modifier.fillMaxWidth()) { Text("Операции месяца") }
            }
        }
    }
}

/** Theme-colored segmented control; appearance changes never change the selected chart. */
@Composable
private fun HomeChartSelector(selected: HomeChartMode, onSelected: (HomeChartMode) -> Unit, f: VipFinish) {
    val haptic = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val light = colors.surface.luminance() > .5f
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (light) colors.surfaceVariant else f.deep.copy(alpha = .26f))
            .padding(3.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        HomeChartMode.entries.forEach { mode ->
            val active = mode == selected
            val fill by animateColorAsState(
                when { !active -> Color.Transparent; light -> colors.primary; else -> f.accent.copy(alpha = .18f) },
                animationSpec = tween(200), label = "chartSelection"
            )
            val tint by animateColorAsState(
                when { !active -> colors.onSurfaceVariant; light -> colors.onPrimary; else -> f.highlight },
                animationSpec = tween(200), label = "chartSelectionText"
            )
            val segment = RoundedCornerShape(11.dp)
            Row(
                Modifier.weight(1f).heightIn(min = 44.dp).clip(segment)
                    .background(fill)
                    .selectable(selected = active, onClick = {
                        if (!active) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelected(mode)
                        }
                    }, role = Role.Tab)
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
    Column(modifier.padding(vertical = 3.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (income) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward, null, tint = tint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 2)
        }
        BasicText(amount, modifier = Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleLarge.copy(color = tint, fontWeight = FontWeight.Bold),
            autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 18.sp),
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun LineFlow(monthly: MonthMoney, currency: String, f: VipFinish, onOpen: (() -> Unit)? = null) {
    val reveal = chartReveal(monthly)
    val colors = MaterialTheme.colorScheme
    val line = if (colors.surface.luminance() > .5f) listOf(colors.primary, colors.secondary, colors.primary)
        else listOf(f.deep, f.accent, f.highlight)
    val points = monthly.dailyNet
    val low = minOf(0.0, points.minOrNull() ?: 0.0)
    val high = maxOf(0.0, points.maxOrNull() ?: 0.0)
    val range = (high - low).coerceAtLeast(1.0)
    Canvas(Modifier.fillMaxWidth().height(80.dp).then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier).semantics { contentDescription = "График чистого денежного потока" }) {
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
        clipRect(right = w * reveal.value, top = -4.dp.toPx(), bottom = h + 4.dp.toPx()) {
            drawPath(shade, Brush.verticalGradient(listOf(f.accent.copy(alpha = .32f), f.accent.copy(alpha = .02f))))
            drawPath(path, Brush.horizontalGradient(line),
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round))
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("1-е число", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Сегодня", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text("Итого: " + money(monthly.income - monthly.expense, currency), fontWeight = FontWeight.Bold, color = if (monthly.income >= monthly.expense) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error)
}

@Composable
private fun RingFlow(monthly: MonthMoney, currency: String, f: VipFinish, onOpen: (() -> Unit)? = null) {
    val reveal = chartReveal(monthly)
    val colors = MaterialTheme.colorScheme
    val light = colors.surface.luminance() > .5f
    val ring = if (light) listOf(colors.primary, colors.secondary, colors.primary)
        else listOf(f.deep, f.accent, f.highlight, f.deep)
    val track = if (light) colors.outline.copy(.55f) else f.muted.copy(.5f)
    val sum = monthly.income + monthly.expense
    val portion = if (sum > 0) (monthly.income / sum).toFloat().coerceIn(0f,1f) else 0f
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Canvas(Modifier.size(90.dp).then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier).semantics { contentDescription = "Круговой индикатор доходов и расходов" }) {
            val stroke = 11.dp.toPx()
            val top = Offset(stroke,stroke)
            val d = Size(size.width-2*stroke,size.height-2*stroke)
            drawArc(track, -90f,360f,false,topLeft=top,size=d,style=Stroke(stroke))
            if (portion > 0f) drawArc(Brush.sweepGradient(ring), -90f,360f*portion*reveal.value,false,topLeft=top,size=d,style=Stroke(stroke,cap=StrokeCap.Round))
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
private fun BarsFlow(monthly: MonthMoney, currency: String, f: VipFinish, scope: String, onDrilldown: ((String, Set<Long>) -> Unit)?) {
    val reveal = chartReveal(monthly)
    val colors = MaterialTheme.colorScheme
    val light = colors.surface.luminance() > .5f
    val bars = if (light) listOf(listOf(colors.primary, colors.primary), listOf(colors.secondary, colors.onSurfaceVariant))
        else listOf(listOf(f.deep, f.accent), listOf(f.muted, f.highlight))
    val maxAmount = max(monthly.income, monthly.expense).coerceAtLeast(1.0)
    val barLabels = listOf("Доходы" to monthly.income, "Расходы" to monthly.expense)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.weight(1f).semantics { contentDescription = "Полосовой график доходов и расходов" }, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            barLabels.forEachIndexed { index, (label, amount) ->
                val ids = if (index == 0) monthly.incomeIds else monthly.expenseIds
                val action = if (onDrilldown != null) Modifier.clickable(enabled = ids.isNotEmpty()) { onDrilldown("$scope · $label", ids) } else Modifier
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = action)
                Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(7.dp)).background(MaterialTheme.colorScheme.surfaceVariant).then(action)) {
                    Box(Modifier.fillMaxWidth((amount/maxAmount).toFloat().coerceIn(0f,1f)).fillMaxHeight()
                        .graphicsLayer { transformOrigin = TransformOrigin(0f, .5f); scaleX = reveal.value }
                        .background(Brush.horizontalGradient(bars[index])))
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Категории расходов", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (monthly.categoryExpenses.isEmpty()) Text("Нет расходов", style = MaterialTheme.typography.bodySmall)
            monthly.categoryExpenses.take(2).forEach { (category, amount) ->
                val ids = monthly.categoryIds[category].orEmpty()
                Column(Modifier.fillMaxWidth().then(if (onDrilldown != null) Modifier.clickable(enabled = ids.isNotEmpty()) { onDrilldown("$scope · $category", ids) } else Modifier)) {
                    Text(category, style = MaterialTheme.typography.labelSmall, maxLines=1, overflow=TextOverflow.Ellipsis)
                    Text(money(amount,currency), color = MaterialTheme.colorScheme.primary, fontWeight=FontWeight.Bold, style=MaterialTheme.typography.labelMedium, maxLines=2)
                }
            }
        }
    }
    Text("Итого: " + money(monthly.income-monthly.expense,currency), fontWeight = FontWeight.Bold, color = if (monthly.income>=monthly.expense) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error)
}

@Composable
private fun chartReveal(monthly: MonthMoney): Animatable<Float, androidx.compose.animation.core.AnimationVector1D> {
    val progress = remember(monthly) { Animatable(0f) }
    LaunchedEffect(progress) { progress.animateTo(1f, tween(420)) }
    return progress
}

internal fun balanceFrame(from: Double, to: Double, progress: Float): Double = when {
    progress <= 0f -> from
    progress >= 1f -> to
    else -> from + (to - from) * progress.toDouble()
}

@Composable
private fun HeroAmount(balance: Double, currency: String, hidden: Boolean, f: VipFinish) {
    // Animate only the fraction. Converting a large account balance to float loses cents.
    var shown by remember(currency, hidden) { mutableDoubleStateOf(balance) }
    LaunchedEffect(balance, currency, hidden) {
        val start = shown
        if (!hidden && start != balance) {
            animate(0f, 1f, animationSpec = tween(390)) { fraction, _ ->
                shown = balanceFrame(start, balance, fraction)
            }
        }
        shown = balance
    }
    BasicText(heroBalanceText(shown, currency, hidden, serifDigits = f.key != VipStyles.CARBON),
        modifier = Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.displaySmall.copy(fontFamily = FontFamily.Default, color = f.text,
            fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum",
            shadow = Shadow(Color.Black.copy(.65f), Offset(0f, 2f), 3f)),
        autoSize = TextAutoSize.StepBased(minFontSize = 15.sp, maxFontSize = 36.sp),
        maxLines = 1, overflow = TextOverflow.Ellipsis)
}
