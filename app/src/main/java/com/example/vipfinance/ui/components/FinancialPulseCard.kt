package com.example.vipfinance.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.FinancialPulse
import com.example.vipfinance.BudgetLevel
import com.example.vipfinance.BudgetUsage
import com.example.vipfinance.budgetUsage
import com.example.vipfinance.money
import com.example.vipfinance.ui.theme.LocalVipFinish
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun FinancialPulseCard(
    pulse: FinancialPulse, hidden: Boolean, onCalendar: () -> Unit, onBudgets: () -> Unit,
    modifier: Modifier = Modifier, dailyShownInHero: Boolean = false
) {
    val finish = LocalVipFinish.current
    val accent by animateColorAsState(finish.accent, tween(480), label = "pulseAccent")
    val highlight by animateColorAsState(finish.highlight, tween(480), label = "pulseHighlight")
    val top by animateColorAsState(finish.cardStops.first(), tween(480), label = "pulseTop")
    val middle by animateColorAsState(finish.cardStops[1], tween(480), label = "pulseMiddle")
    val bottom by animateColorAsState(finish.cardStops.last(), tween(480), label = "pulseBottom")
    val text by animateColorAsState(finish.text, tween(480), label = "pulseText")
    val muted by animateColorAsState(finish.muted, tween(480), label = "pulseMuted")
    val positive = Color(0xFF83D9BD)
    val negative = Color(0xFFFF9BA5)
    val available = pulse.availableToday
    val ready = !hidden && available != null
    val ratio = if (ready && pulse.todayAllowance != null && pulse.variableToday != null) {
        if (pulse.todayAllowance > 0) (pulse.variableToday / pulse.todayAllowance).coerceIn(0.0, 1.0).toFloat()
        else if (pulse.variableToday > 0.0) 1f else 0f
    } else 0f
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val progress by animateFloatAsState(if (entered) ratio else 0f, tween(800, easing = FastOutSlowInEasing), label = "pulseRing")
    val ringColor by animateColorAsState(if (ready && available == 0.0) negative else accent, tween(450), label = "pulseRingColor")
    val shimmer = remember { Animatable(0f) }
    LaunchedEffect(finish.key) {
        shimmer.snapTo(0f)
        shimmer.animateTo(1f, tween(1300, easing = FastOutSlowInEasing))
    }
    val shape = RoundedCornerShape(28.dp)
    fun display(value: Double?) = when { hidden -> "••••••"; value == null -> "—"; else -> money(value, pulse.currency) }
    val incomeLabel = pulse.incomeTitle?.let {
        if (it.lowercase(Locale.ROOT).let { title -> "зарплат" in title || "аванс" in title || "salary" in title }) "До зарплаты" else "До поступления"
    } ?: "До конца месяца"
    val horizon = SimpleDateFormat("dd.MM", Locale.getDefault()).format(Date(pulse.horizon))
    val risk = pulse.budgetRisk
    val usage = risk?.takeIf { it.limitKnown }?.let { budgetUsage(it.usedRatio, 1.0) }
    val riskLabel = when {
        hidden -> "Сведения скрыты"
        pulse.budgetCount == 0 -> "Добавьте бюджет для контроля"
        risk == null -> "Нет корректного лимита для оценки"
        !risk.limitKnown -> "Нет данных для оценки"
        else -> usage?.statusLabel ?: "Нет данных для оценки"
    }
    Box(modifier.fillMaxWidth().clip(shape)
        .background(Brush.linearGradient(listOf(top, middle, bottom)))
        .border(.8.dp, Brush.linearGradient(listOf(highlight.copy(alpha = .38f), accent.copy(alpha = .10f), highlight.copy(alpha = .20f))), shape)) {
        Canvas(Modifier.matchParentSize()) {
            val phase = shimmer.value
            val glowCenter = Offset(size.width * .86f, size.height * .13f)
            drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = .20f), Color.Transparent),
                center = glowCenter, radius = size.width * .56f), radius = size.width * .56f, center = glowCenter)
            val shineX = size.width * (-.4f + 1.8f * phase)
            drawRect(Brush.linearGradient(listOf(Color.Transparent, highlight.copy(alpha = .075f), Color.Transparent),
                start = Offset(shineX - size.width * .22f, 0f), end = Offset(shineX + size.width * .22f, size.height)))
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Box(Modifier.size(35.dp).clip(RoundedCornerShape(11.dp))
                    .background(Brush.linearGradient(listOf(highlight.copy(alpha = .20f), accent.copy(alpha = .05f)))), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.ShowChart, null, tint = highlight, modifier = Modifier.size(21.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text("ФИНАНСОВЫЙ ПУЛЬС", color = highlight, fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.labelLarge, letterSpacing = 1.1.sp)
                    Text(if (hidden) "Приватный режим" else "$incomeLabel • $horizon", color = muted,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (dailyShownInHero) {
                        Text("Дневной ориентир", color = text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(when {
                            hidden -> "Суммы скрыты"
                            available == null && pulse.incomplete -> "Нужны курсы валют"
                            available == null -> "Добавьте счёт для расчёта"
                            available == 0.0 -> "Сначала обязательные платежи"
                            else -> "Использовано от дневного ориентира"
                        }, color = muted, style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text("Доступно сегодня", color = text, style = MaterialTheme.typography.bodyMedium)
                        PulseValue(display(available), if (ready && available == 0.0) negative else text, large = true, hidden = hidden)
                        Text(when {
                            hidden -> "Суммы скрыты"
                            available == null && pulse.incomplete -> "Нужны курсы валют"
                            available == null -> "Добавьте счёт для расчёта"
                            available == 0.0 -> "Сначала обязательные платежи"
                            else -> "Ориентир, не банковский лимит"
                        }, color = muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Box(Modifier.size(if (dailyShownInHero) 75.dp else 89.dp).semantics {
                    contentDescription = if (ready) "Использовано дневного ориентира ${(ratio * 100).toInt()} процентов" else "Дневной ориентир"
                }, contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val stroke = 7.dp.toPx()
                        val inset = 9.dp.toPx()
                        val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                        val offset = Offset(inset, inset)
                        val visibleProgress = if (hidden) 0f else progress
                        drawArc(accent.copy(alpha = .10f), 135f, 270f, false, offset, arcSize,
                            style = Stroke(stroke, cap = StrokeCap.Round))
                        if (visibleProgress > 0f) {
                            drawArc(ringColor.copy(alpha = .15f), 135f, 270f * visibleProgress, false, offset, arcSize,
                                style = Stroke(stroke + 6.dp.toPx(), cap = StrokeCap.Round))
                            drawArc(Brush.sweepGradient(listOf(highlight, ringColor, highlight), center), 135f,
                                270f * visibleProgress, false, offset, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                            val radians = Math.toRadians((135f + 270f * visibleProgress).toDouble())
                            val radius = arcSize.width / 2
                            drawCircle(highlight, 3.dp.toPx(), Offset(center.x + radius * cos(radians).toFloat(), center.y + radius * sin(radians).toFloat()))
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (ready) "${(ratio * 100).toInt()}%" else "—", color = text,
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("траты", color = muted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PulseMetric(if (pulse.averageDailyExpense != null && !hidden) "Прогноз остатка" else "После платежей",
                    display(pulse.projectedBalance), if (!hidden && (pulse.projectedBalance ?: 0.0) < 0) negative else text, muted, Modifier.weight(1f), hidden)
                PulseMetric("Платежи впереди", display(pulse.reserved), text, muted, Modifier.weight(1f), hidden)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PulseMetric("Траты сегодня", display(pulse.spentToday), text, muted, Modifier.weight(1f), hidden)
                PulseMetric("Ориентир/день", display(pulse.todayAllowance), text, muted, Modifier.weight(1f), hidden)
            }
            HorizontalDivider(color = accent.copy(alpha = .20f))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    // Stable nodes through hiding/unhiding: change the values, never remove the
                    // badge or the detail nodes during the same recomposition as the money cards.
                    BudgetStatusBadge(usage ?: BudgetUsage.invalid(riskLabel), hidden,
                        darkSurface = true, hiddenLabel = "Сведения скрыты")
                    val detail = if (!hidden && risk != null && usage?.valid == true)
                        "${risk.name} · использовано ${usage.percentLabel}" else ""
                    Text(detail, modifier = if (detail.isEmpty()) Modifier.height(0.dp).clearAndSetSemantics { } else Modifier,
                        color = muted, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    // Actual consumption and forecast risk are different signals.
                    val warning = !hidden && risk != null && usage?.valid == true &&
                        usage.level != BudgetLevel.EXCEEDED && usage.level != BudgetLevel.EXHAUSTED && risk.expectedRatio >= 1.0
                    Text(if (warning) "Есть риск превышения" else "",
                        modifier = if (warning) Modifier else Modifier.height(0.dp).clearAndSetSemantics { },
                        color = budgetStatusColor(BudgetLevel.URGENT, true), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    val incompleteNote = !hidden && pulse.incomplete && available != null
                    Text(if (incompleteNote) "Часть лимитов без курса валют" else "",
                        modifier = if (incompleteNote) Modifier else Modifier.height(0.dp).clearAndSetSemantics { },
                        color = muted, style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = onBudgets, colors = ButtonDefaults.textButtonColors(contentColor = highlight)) {
                    Text("Бюджеты")
                    Icon(Icons.Rounded.ChevronRight, null, Modifier.size(17.dp))
                }
            }
            TextButton(onClick = onCalendar, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColors(contentColor = highlight)) {
                Text(if (hidden) "Календарь" else "Детали прогноза • ${pulse.days} дн.")
                Icon(Icons.Rounded.ChevronRight, null, Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun PulseMetric(label: String, value: String, text: Color, muted: Color, modifier: Modifier, hidden: Boolean) {
    Column(modifier.padding(vertical = 3.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, color = muted, style = MaterialTheme.typography.bodySmall, maxLines = 2)
        PulseValue(value, text, large = false, hidden = hidden)
    }
}

@Composable
private fun PulseValue(value: String, color: Color, large: Boolean, hidden: Boolean) {
    val style = if (large) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.titleMedium
    // Animate only the new visible string's opacity, never retain an old amount in
    // AnimatedContent when privacy changes. The Text layout node remains stable.
    val reveal = remember { Animatable(1f) }
    LaunchedEffect(value, hidden) {
        reveal.snapTo(if (hidden) 1f else .78f)
        if (!hidden) reveal.animateTo(1f, tween(240))
    }
    Text(value, modifier = Modifier.graphicsLayer { alpha = if (hidden) 1f else reveal.value },
        color = color, fontFamily = FontFamily.Default, fontWeight = FontWeight.ExtraBold,
        style = style, maxLines = 2, overflow = TextOverflow.Clip)
}
