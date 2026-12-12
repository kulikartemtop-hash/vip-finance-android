package com.example.vipfinance.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.*
import com.example.vipfinance.core.*
import com.example.vipfinance.ui.components.*

@Composable
internal fun BudgetAiCard(budgets: List<Budget>, transactions: List<Transaction>, c: String, auto: Boolean, rates: Map<String, Double>, edit: (Budget) -> Unit, collapsed: Boolean, toggle: () -> Unit) {
    val now = System.currentTimeMillis()
    val insights = budgets.mapNotNull { budget ->
        val bounds = budgetPeriodBounds(budget.period, now)
        val spent = budgetSpent(budget, transactions, auto, rates, now)
        val avg = budgetHistoricalAverage(budget, transactions, auto, rates, now)
        val elapsed = ((now - bounds.start).toDouble() / (bounds.end - bounds.start).toDouble()).coerceIn(0.05, 1.0)
        val forecast = spent / elapsed
        val limit = budget.limit
        val forecastRatio = if (limit > 0) forecast / limit else 0.0
        val text = when {
            spent <= 0.0 && avg <= 0.0 -> "Пока нет расходов для точного прогноза. После первых операций AI сможет оценить лимит."
            forecastRatio >= 1.0 -> "При текущем темпе лимит будет превышен примерно на " + money(forecast - limit, budget.currency) + "."
            forecastRatio >= 0.85 -> "Темп высокий: прогноз " + money(forecast, budget.currency) + " при лимите " + money(limit, budget.currency) + "."
            avg > limit * 1.15 -> "Исторический расход выше лимита. Стоит увеличить лимит или найти категорию для сокращения."
            avg < limit * 0.55 && spent < limit * 0.55 -> "Лимит заметно выше обычных расходов. Можно снизить его примерно до " + money(avg * 1.10, budget.currency) + "."
            else -> "Лимит выглядит сбалансированным. Продолжайте контролировать темп расходов."
        }
        val severity = when {
            forecastRatio >= 1.0 -> 3
            forecastRatio >= 0.85 -> 2
            avg > limit * 1.15 -> 2
            avg < limit * 0.55 && spent < limit * 0.55 -> 1
            else -> 0
        }
        Triple(budget, text, severity)
    }.sortedByDescending { it.third }
    val over = insights.count { it.third >= 3 }
    val warning = insights.count { it.third == 2 }
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(5.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f))) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("🤖 AI-помощник бюджета", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    Text("Локальный анализ расходов без отправки финансовых данных в облако.", style = MaterialTheme.typography.bodySmall)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)) {
                        Text(insights.size.toString() + " бюджетов", Modifier.padding(horizontal = 10.dp, vertical = 7.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = toggle, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                        Text(if (collapsed) "Развернуть ↓" else "Свернуть ↑", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if (collapsed) {
                val urgent = insights.count { it.third >= 3 }
                val warnings = insights.count { it.third == 2 }
                Text(
                    if (budgets.isEmpty()) "Создайте бюджет, чтобы получить прогноз расходов."
                    else "Кратко: " + urgent + " превышений прогноза • " + warnings + " предупреждений. Нажмите «Развернуть», чтобы увидеть советы.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (budgets.isEmpty()) {
                Text("Создайте бюджет — AI начнёт сравнивать фактические расходы, историю и прогноз.")
            } else if (!collapsed) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricCard("В риске", over.toString(), MaterialTheme.colorScheme.error, Modifier.weight(1f))
                    MetricCard("Внимание", warning.toString(), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                }
                insights.take(4).forEach { item ->
                    val budget = item.first; val message = item.second; val severity = item.third
                    Surface(shape = RoundedCornerShape(17.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(budget.name, fontWeight = FontWeight.Bold)
                            Text((if (severity >= 3) "🔴 " else if (severity == 2) "🟠 " else if (severity == 1) "🔵 " else "🟢 ") + message, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { edit(budget) }) { Text("Изменить бюджет") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Budgets(budgets: List<Budget>, transactions: List<Transaction>, c: String, auto: Boolean, rates: Map<String, Double>, accounts: List<Account>, categories: List<Category>, add: () -> Unit, edit: (Budget) -> Unit, remove: (Budget) -> Unit) {
    val now = System.currentTimeMillis()
    val current = budgets.map { it to budgetSpent(it, transactions, auto, rates, now) }
    val totalLimit = current.sumOf { conv(it.first.limit, it.first.currency, c, auto, rates) }
    val totalSpent = current.sumOf { conv(it.second, it.first.currency, c, auto, rates) }
    val totalRemaining = totalLimit - totalSpent
    val totalPercent = if (totalLimit > 0) (totalSpent / totalLimit * 100).coerceAtLeast(0.0) else 0.0
    val active = current.count { it.first.limit > 0 && it.second < it.first.limit }
    val exceeded = current.count { it.first.limit > 0 && it.second >= it.first.limit }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Бюджеты", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Лимиты, прогнозы и умный контроль расходов", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalButton(onClick = add) { Text("+ Бюджет") }
        }
        if (budgets.isNotEmpty()) {
            Card(shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(4.dp)) {
                Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("Обзор бюджета", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        MetricCard("Лимит", money(totalLimit, c), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        MetricCard("Потрачено", money(totalSpent, c), MaterialTheme.colorScheme.error, Modifier.weight(1f))
                        MetricCard("Активны", active.toString(), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Text("Остаток", fontWeight = FontWeight.SemiBold)
                        Text(money(totalRemaining, c), fontWeight = FontWeight.Bold, color = if (totalRemaining >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                    }
                    LinearProgressIndicator(progress = { (totalPercent / 100.0).toFloat().coerceIn(0f, 1f) }, Modifier.fillMaxWidth().height(8.dp))
                    Text(totalPercent.toInt().toString() + "% лимитов использовано • превышено: " + exceeded, style = MaterialTheme.typography.labelMedium, color = if (exceeded > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        var aiCollapsed by remember { mutableStateOf(false) }
        if (budgets.isEmpty()) {
            PremiumEmptyState(
                title = "Бюджетов пока нет",
                description = "Создайте первый лимит — затем его можно будет в любой момент изменить.",
                actionLabel = "Создать бюджет",
                onAction = add,
                symbol = "▥"
            )
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
            items(current, key = { it.first.id }) { pair ->
                val x = pair.first; val spent = pair.second
                val ratio = if (x.limit > 0) spent / x.limit else 0.0
                val progress = ratio.coerceIn(0.0, 1.0).toFloat()
                val remaining = x.limit - spent
                val status = when { spent >= x.limit -> "Лимит превышен"; spent >= x.limit * .9 -> "Осталось меньше 10%"; spent >= x.limit * .75 -> "Использовано больше 75%"; else -> "В норме" }
                val statusColor = when { spent >= x.limit -> MaterialTheme.colorScheme.error; spent >= x.limit * .75 -> MaterialTheme.colorScheme.tertiary; else -> MaterialTheme.colorScheme.primary }
                ElevatedCard(Modifier.fillMaxWidth(), elevation = CardDefaults.elevatedCardElevation(5.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Text(x.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text(listOf(x.period, x.category.ifBlank { "Все категории" }, x.accountName.ifBlank { "Все счета" }).joinToString(" • "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Лимит: " + money(x.limit, x.currency), style = MaterialTheme.typography.labelMedium)
                            }
                            Row {
                                TextButton(onClick = { edit(x) }) { Text("Изменить") }
                                TextButton(onClick = { remove(x) }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
                            }
                        }
                        LinearProgressIndicator(progress = { progress }, Modifier.fillMaxWidth().height(8.dp), color = statusColor)
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Column { Text("Потрачено", style = MaterialTheme.typography.labelSmall); Text(money(spent, x.currency), fontWeight = FontWeight.Bold) }
                            Column(horizontalAlignment = Alignment.End) { Text("Осталось", style = MaterialTheme.typography.labelSmall); Text(money(remaining, x.currency), fontWeight = FontWeight.Bold, color = if (remaining >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error) }
                        }
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Text((ratio * 100).toInt().toString() + "% использовано", style = MaterialTheme.typography.labelMedium, color = statusColor)
                            Text(status, style = MaterialTheme.typography.labelMedium, color = statusColor, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            item {
                BudgetAiCard(
                    budgets = budgets,
                    transactions = transactions,
                    c = c,
                    auto = auto,
                    rates = rates,
                    edit = edit,
                    collapsed = aiCollapsed,
                    toggle = { aiCollapsed = !aiCollapsed }
                )
            }
        }
    }
}
