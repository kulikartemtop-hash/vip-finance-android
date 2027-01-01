package com.example.vipfinance.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.*
import com.example.vipfinance.ui.components.*
import com.example.vipfinance.ui.theme.LocalVipFinish
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val incColor = Color(0xFF84E0C5)
private val expColor = Color(0xFFFFA2AE)

@Composable
private fun ReportCard(hero: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val f = LocalVipFinish.current
    val stops = if (hero) f.heroStops else f.cardStops
    val top by animateColorAsState(stops.first(), tween(400), label = "reportTop")
    val middle by animateColorAsState(stops[1], tween(400), label = "reportMiddle")
    val bottom by animateColorAsState(stops.last(), tween(400), label = "reportBottom")
    val shape = RoundedCornerShape(26.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Brush.linearGradient(listOf(top, middle, bottom)))
            .border(1.dp, Brush.linearGradient(listOf(f.highlight.copy(alpha = .65f), f.accent.copy(alpha = .15f), f.highlight.copy(alpha = .32f))), shape)
            .padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content
    )
}
@Composable
private fun ReportHeading(eyebrow: String, title: String, subtitle: String? = null) {
    val f = LocalVipFinish.current
    Text(eyebrow, color = f.highlight, style = MaterialTheme.typography.labelSmall, letterSpacing = 1.sp, fontWeight = FontWeight.ExtraBold)
    Text(title, color = f.text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
    if (subtitle != null) Text(subtitle, color = f.muted, style = MaterialTheme.typography.bodySmall)
}
@Composable
private fun MiniValue(title: String, value: String, tint: Color, modifier: Modifier = Modifier) {
    val f = LocalVipFinish.current
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = .18f))
        .border(1.dp, f.accent.copy(alpha = .18f), RoundedCornerShape(16.dp)).padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = f.muted, style = MaterialTheme.typography.labelSmall)
        Text(value, color = tint, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun MonthlyReportScreen(
    tx: List<Transaction>, accounts: List<Account>, currency: String, auto: Boolean, rates: Map<String, Double>,
    wantsCategories: Set<String>, hidden: Boolean, onDrilldown: (String, Set<Long>) -> Unit = { _, _ -> }
) {
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var selectedWeek by rememberSaveable(offset) { mutableIntStateOf(-1) }
    var selectedCategory by rememberSaveable(offset) { mutableStateOf<String?>(null) }
    val now = System.currentTimeMillis()
    val report = remember(tx, accounts, currency, auto, rates, wantsCategories, offset, now / 60_000) {
        calculateMonthlyReport(tx, accounts, currency, auto, rates, wantsCategories, offset, now)
    }
    val f = LocalVipFinish.current
    val totals = report.totals
    val previous = report.previous
    val fmt = { v: Double -> money(v, currency) }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(bottom = 128.dp)) {
        item {
            ReportCard(hero = true) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VipVectorBadge(Icons.Rounded.Assessment, f.highlight, size = 42.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("ИТОГИ МЕСЯЦА", color = f.highlight, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                        Text("Личный финансовый отчёт", color = f.muted, style = MaterialTheme.typography.bodySmall)
                    }
                    Text("VIP", color = f.highlight, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { offset = (offset + 1).coerceAtMost(1200) }, enabled = offset < 1200) {
                        Icon(Icons.Rounded.ChevronLeft, "Предыдущий месяц", tint = f.highlight)
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(report.window.label, color = f.text, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                        Text(if (offset == 0) "На сегодня · ${report.window.range}" else report.window.range, color = f.muted, style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = { offset = (offset - 1).coerceAtLeast(0) }, enabled = offset > 0) {
                        Icon(Icons.Rounded.ChevronRight, "Следующий месяц", tint = if (offset > 0) f.highlight else f.muted.copy(alpha = .35f))
                    }
                }
                if (offset > 0) TextButton(onClick = { offset = 0 }, modifier = Modifier.fillMaxWidth()) { Text("Текущий месяц", color = f.highlight) }
                HorizontalDivider(color = f.accent.copy(alpha = .22f))
                if (hidden) {
                    Text("Суммы скрыты", color = f.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Отключите приватный режим, чтобы увидеть отчёт.", color = f.muted, style = MaterialTheme.typography.bodySmall)
                } else {
                    Text("Чистый денежный поток", color = f.muted, style = MaterialTheme.typography.labelMedium)
                    Text(fmt(totals.net), color = if (totals.net >= 0) incColor else expColor,
                        style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniValue("Доходы", fmt(totals.income), incColor, Modifier.weight(1f).clickable(enabled = report.incomeIds.isNotEmpty()) { onDrilldown("Итоги месяца · ${report.window.label} · Доходы", report.incomeIds) })
                        MiniValue("Расходы", fmt(totals.expense), expColor, Modifier.weight(1f).clickable(enabled = report.expenseIds.isNotEmpty()) { onDrilldown("Итоги месяца · ${report.window.label} · Расходы", report.expenseIds) })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val pct = totals.savingsRate?.let { String.format(Locale.US, "%.1f%%", it).replace('.', ',') } ?: "—"
                        MiniValue("Доля накоплений", pct, f.highlight, Modifier.weight(1f))
                        MiniValue("Учтено операций", totals.count.toString(), f.text, Modifier.weight(1f))
                    }
                    Text("Только записанные доходы и расходы, без переводов и плановых операций.", color = f.muted, style = MaterialTheme.typography.labelSmall)
                    if (report.partial) Text("Неполные суммы: не учтено операций без курса — ${totals.excluded} в этом периоде и ${previous.excluded} в прошлом. Сравнение недоступно.", color = Color(0xFFFFD58D), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (!hidden) {
            item {
                ReportCard {
                    ReportHeading("СРАВНЕНИЕ", "Предыдущий месяц", "${report.previousWindow.label} · ${report.previousWindow.range}")
                    Text(if (offset == 0) "Сравнение за прошедшую часть месяца (до текущего времени), с учётом длины месяцев." else "Сравнение полных календарных месяцев.", color = f.muted, style = MaterialTheme.typography.labelSmall)
                    if (!report.comparable) Text(if (report.partial) "Недостаточно данных для точного сравнения." else "Недостаточно записанных операций в одном из периодов.", color = f.muted, style = MaterialTheme.typography.bodyMedium)
                    else {
                        ComparisonMetric("Доходы", totals.income, previous.income, currency, incColor)
                        ComparisonMetric("Расходы", totals.expense, previous.expense, currency, expColor)
                        Text("Изменение чистого потока: ${fmt(totals.net - previous.net)}", color = if (totals.net >= previous.net) incColor else expColor, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        Text("● Выбранный месяц     ○ Предыдущий месяц", color = f.muted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            item {
                ReportCard {
                    ReportHeading("ДИНАМИКА", "Денежный поток по неделям", "Выберите группу дней, чтобы открыть соответствующие операции.")
                    if (totals.count == 0) Text("Пока нет операций", color = f.muted)
                    else {
                        WeeklyChart(report.weeks, selectedWeek, { selectedWeek = if (selectedWeek == it) -1 else it })
                        val active = report.weeks.getOrNull(selectedWeek)
                        Text(if (active != null) "Дни ${active.label}: доходы ${fmt(active.income)} · расходы ${fmt(active.expense)}"
                            else "● Доходы   ● Расходы · выберите период", color = f.text, style = MaterialTheme.typography.bodySmall)
                        if (active != null && active.operationIds.isNotEmpty()) ChartOperationButtons("Итоги месяца · ${report.window.label} · Дни ${active.label}", active.incomeIds, active.expenseIds, onDrilldown)
                    }
                }
            }
            item {
                ReportCard {
                    ReportHeading("СТРУКТУРА РАСХОДОВ", "Куда ушли деньги", "Выберите категорию в легенде для детализации.")
                    if (report.categories.isEmpty()) Text("Нет записанных расходов за месяц.", color = f.muted)
                    else {
                        val palette = listOf(f.highlight, incColor, f.deep, expColor, Color(0xFF98A8CA), Color(0xFFBFA08B), f.accent)
                        val top = report.categories.take(6)
                        val tail = report.categories.drop(6)
                        val otherName = groupedChartLabel(report.categories.map { it.name }, "Другие категории")
                        val groups = if (tail.isEmpty()) top else top + MonthCategory(otherName, tail.sumOf { it.amount }, tail.sumOf { it.previous }, tail.sumOf { it.count }, tail.flatMapTo(linkedSetOf()) { it.ids })
                        val active = groups.firstOrNull { it.name == selectedCategory }
                        val slices = groups.mapIndexed { index, g -> DonutSlice(g.name, g.amount, palette[index % palette.size]) }
                        VipDonutChart(slices, active?.name ?: "Всего расходов", fmt(active?.amount ?: totals.expense), size = 172.dp,
                            strokeWidth = 22.dp, selectedLabel = active?.name, onSelect = { selectedCategory = it }, selectionDescription = "Категория месяца")
                        if (active != null) {
                            Text("${active.name}: операций ${active.count} · ${fmt(active.amount)}", color = f.text, fontWeight = FontWeight.Bold)
                            if (report.comparable) Text("Предыдущий период: ${fmt(active.previous)} · разница ${fmt(active.amount-active.previous)}", color = f.muted, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { onDrilldown("Итоги месяца · ${report.window.label} · ${active.name}", active.ids) }, modifier = Modifier.fillMaxWidth()) { Text("Операции категории", color = f.highlight) }
                        }
                    }
                }
            }
            item {
                ReportCard {
                    ReportHeading("ЛИЧНЫЕ СОВЕТЫ", "Где можно сэкономить", "Расчёт на устройстве по записанным операциям.")
                    report.tips.forEachIndexed { index, tip ->
                        if (index > 0) HorizontalDivider(color = f.accent.copy(alpha = .15f))
                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            VipVectorBadge(Icons.Rounded.Lightbulb, f.highlight, size = 34.dp)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(tip.title, color = f.text, fontWeight = FontWeight.Bold)
                                Text(tip.detail, color = f.muted, style = MaterialTheme.typography.bodySmall)
                                tip.scenario?.let { Text("≈ ${fmt(it)}", color = incColor, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium) }
                            }
                        }
                    }
                    Text("Советы — ориентиры, не гарантии экономии. Учитывайте обязательные платежи.", color = f.muted, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun ComparisonMetric(title: String, current: Double, previous: Double, currency: String, tint: Color) {
    val f = LocalVipFinish.current
    val max = maxOf(current, previous, 1.0)
    val pct = monthPercentChange(current, previous)
    val currentRatio by animateFloatAsState((current / max).toFloat().coerceIn(0f,1f), tween(550), label = "currentBar")
    val previousRatio by animateFloatAsState((previous / max).toFloat().coerceIn(0f,1f), tween(550), label = "previousBar")
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, color = f.text, fontWeight = FontWeight.Bold)
            Text(pct?.let { (if (it > 0) "+" else "") + String.format(Locale.US,"%.1f%%",it).replace('.', ',') } ?: "Нет базы для %", color = f.highlight, fontWeight = FontWeight.Bold)
        }
        Text(money(current, currency), color = tint, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)).background(f.inner)) {
            Box(Modifier.fillMaxWidth(currentRatio).fillMaxHeight().background(Brush.horizontalGradient(listOf(tint.copy(alpha = .5f), tint))))
        }
        Text(money(previous, currency), color = f.muted, style = MaterialTheme.typography.bodySmall)
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(8.dp)).background(f.inner)) {
            Box(Modifier.fillMaxWidth(previousRatio).fillMaxHeight().background(f.highlight.copy(alpha = .45f)))
        }
    }
}
@Composable
private fun WeeklyChart(weeks: List<MonthWeek>, selected: Int, onSelect: (Int) -> Unit) {
    val f = LocalVipFinish.current
    val max = weeks.maxOfOrNull { maxOf(it.income, it.expense) }?.coerceAtLeast(1.0) ?: 1.0
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
        weeks.forEachIndexed { i, w ->
            val inc by animateFloatAsState((w.income/max).toFloat().coerceIn(0f,1f), tween(550), label = "weeklyIncome")
            val exp by animateFloatAsState((w.expense/max).toFloat().coerceIn(0f,1f), tween(550), label = "weeklyExpense")
            val shape = RoundedCornerShape(12.dp)
            Column(Modifier.weight(1f).clip(shape).background(if (selected == i) f.accent.copy(alpha = .18f) else Color.Transparent)
                .border(1.dp, if (selected == i) f.accent.copy(alpha = .7f) else Color.Transparent, shape)
                .semantics { contentDescription = "Неделя графика: ${w.label}" }.clickable { onSelect(i) }.padding(5.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(Modifier.height(108.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
                    Box(Modifier.width(10.dp).height((108*inc).dp).clip(RoundedCornerShape(7.dp)).background(incColor))
                    Box(Modifier.width(10.dp).height((108*exp).dp).clip(RoundedCornerShape(7.dp)).background(expColor))
                }
                Text(w.label, color = if (selected == i) f.highlight else f.muted, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
