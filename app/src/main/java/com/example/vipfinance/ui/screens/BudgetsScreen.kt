package com.example.vipfinance.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.vipfinance.*
import com.example.vipfinance.core.*
import com.example.vipfinance.ui.components.*

@Composable
internal fun BudgetAiCard(
    budgets: List<Budget>,
    transactions: List<Transaction>,
    c: String,
    auto: Boolean,
    rates: Map<String, Double>,
    edit: (Budget) -> Unit,
    collapsed: Boolean,
    toggle: () -> Unit
) {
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
            spent <= 0.0 && avg <= 0.0 -> "Пока нет расходов для точного прогноза."
            forecastRatio >= 1.0 -> "При текущем темпе лимит будет превышен примерно на " + money(forecast - limit, budget.currency) + "."
            forecastRatio >= 0.85 -> "Темп высокий: прогноз " + money(forecast, budget.currency) + " при лимите " + money(limit, budget.currency) + "."
            avg > limit * 1.15 -> "Исторический расход выше лимита. Стоит пересмотреть лимит."
            avg < limit * 0.55 && spent < limit * 0.55 -> "Лимит заметно выше обычных трат. Можно снизить до " + money(avg * 1.10, budget.currency) + "."
            else -> "Лимит сбалансирован. Продолжайте в том же темпе."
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

    VipCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("🤖 AI-помощник бюджета", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
                    Text("Локальный прогноз расходов", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = toggle) {
                    Text(if (collapsed) "Развернуть ↓" else "Свернуть ↑", style = MaterialTheme.typography.labelMedium)
                }
            }
            if (collapsed) {
                Text(
                    if (budgets.isEmpty()) "Создайте бюджет, чтобы получить прогноз расходов."
                    else "В риске: $over • Внимание: $warning",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (budgets.isEmpty()) {
                Text("Создайте бюджет — AI сравнит фактические расходы, историю и прогноз.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricCard("В риске", over.toString(), MaterialTheme.colorScheme.error, Modifier.weight(1f))
                    MetricCard("Внимание", warning.toString(), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                }
                insights.take(4).forEach { (budget, message, severity) ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(budget.name, fontWeight = FontWeight.Bold)
                            Text((if (severity >= 3) "🔴 " else if (severity == 2) "🟠 " else if (severity == 1) "🔵 " else "🟢 ") + message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TextButton(onClick = { edit(budget) }, contentPadding = PaddingValues(0.dp)) { Text("Изменить бюджет") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Budgets(
    budgets: List<Budget>,
    transactions: List<Transaction>,
    c: String,
    auto: Boolean,
    rates: Map<String, Double>,
    accounts: List<Account>,
    categories: List<Category>,
    add: () -> Unit,
    edit: (Budget) -> Unit,
    remove: (Budget) -> Unit
) {
    val now = System.currentTimeMillis()
    val matched = budgets.associate { it.id to budgetMatchingTransactions(it, transactions, now) }
    val current = budgets.map { budget ->
        budget to matched[budget.id].orEmpty().sumOf { conv(it.amount, it.currency, budget.currency, auto, rates) }
    }
    val totalLimit = current.sumOf { conv(it.first.limit, it.first.currency, c, auto, rates) }
    // The allocation summary must reconcile with each budget. Also show unique actual
    // expenses separately if several overlapping budgets count the same transaction.
    val totalSpent = current.sumOf { conv(it.second, it.first.currency, c, auto, rates) }
    val allMatched = matched.values.flatten()
    val uniqueMatched = allMatched.distinctBy { it.id }
    val uniqueSpent = uniqueMatched.sumOf { conv(it.amount, it.currency, c, auto, rates) }
    val totalRemaining = totalLimit - totalSpent
    val totalPercent = if (totalLimit > 0) (totalSpent / totalLimit * 100).coerceAtLeast(0.0) else 0.0
    val exceeded = current.count { it.first.limit > 0 && it.second > it.first.limit + 0.000001 }
    var aiCollapsed by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 104.dp)
    ) {
        item {
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    VipSectionHeader(
                        eyebrow = "Контроль лимитов",
                        title = "Бюджеты",
                        subtitle = "${budgets.size} лимитов • превышено: $exceeded",
                        action = { Button(onClick = add, shape = RoundedCornerShape(14.dp)) { Text("+ Бюджет", fontWeight = FontWeight.Bold) } }
                    )
                    if (budgets.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricCard("Лимит", money(totalLimit, c), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                            MetricCard("Учтено", money(totalSpent, c), MaterialTheme.colorScheme.error, Modifier.weight(1f))
                        }
                        VipAnimatedProgressBar(
                            progress = (totalPercent / 100.0).toFloat(),
                            color = if (exceeded > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            height = 9.dp
                        )
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Text("${totalPercent.toInt()}% использовано", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Остаток: ${money(totalRemaining, c)}", fontWeight = FontWeight.Bold, color = if (totalRemaining >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                        }
                        if (allMatched.size != uniqueMatched.size) {
                            Text("Бюджеты пересекаются. Расходы без повторов: ${money(uniqueSpent, c)}.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (budgets.isEmpty()) {
            item {
                PremiumEmptyState(
                    title = "Бюджетов пока нет",
                    description = "Создайте первый лимит по названию расхода или по категории.",
                    actionLabel = "Создать бюджет",
                    onAction = add,
                    symbol = "◔"
                )
            }
        }
        items(current, key = { it.first.id }) { (x, spent) ->
            val ratio = if (x.limit > 0) spent / x.limit else 0.0
            val remaining = x.limit - spent
            val status = when {
                spent > x.limit + 0.000001 -> "Лимит превышен"
                spent >= x.limit - 0.000001 -> "Лимит исчерпан"
                spent >= x.limit * .9 -> "Осталось меньше 10%"
                spent >= x.limit * .75 -> "Использовано >75%"
                else -> "В норме"
            }
            val statusColor = when {
                spent >= x.limit -> MaterialTheme.colorScheme.error
                spent >= x.limit * .75 -> MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.primary
            }
            VipCard(modifier = Modifier.fillMaxWidth(), borderColor = statusColor.copy(alpha = 0.28f)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Text(x.name, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(listOf(x.period, if (x.matchingMode == BUDGET_MATCH_SMART) "По названию" else x.category.ifBlank { "Все категории" }, x.accountName.ifBlank { "Все счета" }).joinToString(" • "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Учтено операций: ${matched[x.id].orEmpty().size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${(ratio * 100).toInt()}%", fontWeight = FontWeight.ExtraBold, color = statusColor, style = MaterialTheme.typography.titleMedium)
                    }
                    VipAnimatedProgressBar(progress = ratio.toFloat(), color = statusColor, height = 8.dp)
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Column { Text("Потрачено", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(money(spent, x.currency), fontWeight = FontWeight.Bold) }
                        Column(horizontalAlignment = Alignment.End) { Text("Осталось", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(money(remaining, x.currency), fontWeight = FontWeight.Bold, color = if (remaining >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error) }
                    }
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text(status, style = MaterialTheme.typography.labelMedium, color = statusColor, fontWeight = FontWeight.SemiBold)
                        Row {
                            TextButton(onClick = { edit(x) }) { Text("Изменить") }
                            TextButton(onClick = { remove(x) }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
        item {
            BudgetAiCard(budgets, transactions, c, auto, rates, edit, aiCollapsed) { aiCollapsed = !aiCollapsed }
        }
    }
}

