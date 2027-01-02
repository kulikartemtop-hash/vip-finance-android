package com.example.vipfinance.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
    hideBalances: Boolean = false,
    toggle: () -> Unit
) {
    val now = System.currentTimeMillis()
    val insights = if (hideBalances) emptyList() else budgets.mapNotNull { budget ->
        val effectiveLimit = budgetEffectiveLimit(budget, transactions, auto, rates, now)
        if (!effectiveLimit.isFinite() || effectiveLimit <= 0.0) return@mapNotNull null
        val bounds = budgetPeriodBounds(budget.period, now)
        val spent = budgetSpent(budget, transactions, auto, rates, now)
        val avg = budgetHistoricalAverage(budget, transactions, auto, rates, now)
        if (!spent.isFinite() || !avg.isFinite()) return@mapNotNull null
        val elapsed = ((now - bounds.start).toDouble() / (bounds.end - bounds.start).toDouble()).coerceIn(0.05, 1.0)
        val forecast = spent / elapsed
        if (!forecast.isFinite()) return@mapNotNull null
        val limit = effectiveLimit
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
            // Keep the surrounding layout stable; only the keyed contents of this single
            // disclosure column are replaced when masking potentially sensitive insights.
            Box(Modifier.fillMaxWidth()) {
                key(hideBalances, collapsed, budgets.isEmpty(), insights.isEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (hideBalances) {
                            Text("Суммы и прогноз скрыты. Отключите приватный режим для просмотра.", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else if (collapsed) {
                            Text(
                                if (budgets.isEmpty()) "Создайте бюджет, чтобы получить прогноз расходов."
                                else if (insights.isEmpty()) "Для прогноза нужны корректные лимиты."
                                else "В риске: $over • Внимание: $warning",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (budgets.isEmpty()) {
                            Text("Создайте бюджет — AI сравнит фактические расходы, историю и прогноз.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else if (insights.isEmpty()) {
                            Text("Для прогноза нужны корректные лимиты.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            val dark = MaterialTheme.colorScheme.surface.luminance() <= .5f
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MetricCard("В риске", over.toString(), budgetStatusColor(BudgetLevel.EXCEEDED, dark), Modifier.weight(1f))
                                MetricCard("Внимание", warning.toString(), budgetStatusColor(BudgetLevel.CAUTION, dark), Modifier.weight(1f))
                            }
                            insights.take(4).forEach { (budget, message, severity) ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(budget.name, fontWeight = FontWeight.Bold)
                                        Text((if (severity >= 3) "Риск • " else if (severity == 2) "Внимание • " else if (severity == 1) "Ориентир • " else "В норме • ") + message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        TextButton(onClick = { edit(budget) }, contentPadding = PaddingValues(0.dp)) { Text("Изменить бюджет") }
                                    }
                                }
                            }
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
    hideBalances: Boolean = false,
    redistribute: (List<Budget>) -> Unit = {},
    remove: (Budget) -> Unit
) {
    val now = System.currentTimeMillis()
    val matched = budgets.associate { it.id to budgetMatchingTransactions(it, transactions, now) }
    val current = budgets.map { budget ->
        budget to matched[budget.id].orEmpty().sumOf { budgetCurrencyAmount(it.amount, it.currency, budget.currency, auto, rates) }
    }
    val allocations = budgets.associate { it.id to budgetAllocation(it, transactions, auto, rates, now) }
    val totalLimit = current.sumOf { budgetCurrencyAmount(allocations.getValue(it.first.id).effective, it.first.currency, c, auto, rates) }
    // The allocation summary must reconcile with each budget. Also show unique actual
    // expenses separately if several overlapping budgets count the same transaction.
    val totalSpent = current.sumOf { budgetCurrencyAmount(it.second, it.first.currency, c, auto, rates) }
    val allMatched = matched.values.flatten()
    val uniqueMatched = allMatched.distinctBy { it.id }
    val uniqueSpent = uniqueMatched.sumOf { budgetCurrencyAmount(it.amount, it.currency, c, auto, rates) }
    val totalRemaining = totalLimit - totalSpent
    val usages = current.associate { (budget, spent) -> budget.id to allocationUsage(budget, spent, allocations.getValue(budget.id).effective) }
    val invalid = usages.values.count { !it.valid }
    val invalidLimits = current.count { (budget, _) -> !budget.limit.isFinite() || budget.limit <= 0.0 }
    val summary = when {
        invalidLimits > 0 -> BudgetUsage.invalid("Есть некорректные лимиты")
        invalid > 0 || !totalLimit.isFinite() || !totalSpent.isFinite() -> BudgetUsage.invalid("Есть бюджеты без данных")
        else -> if (totalLimit <= 0.0 && current.isNotEmpty()) {
            if (totalSpent == 0.0 && totalLimit == 0.0) BudgetUsage(BudgetLevel.EXHAUSTED, "Лимит исчерпан", "—", 1f)
            else BudgetUsage(BudgetLevel.EXCEEDED, "Лимит превышен", "—", 1f)
        } else budgetUsage(totalSpent, totalLimit)
    }
    val exceeded = usages.values.count { it.level == BudgetLevel.EXCEEDED }
    val exhausted = usages.values.count { it.level == BudgetLevel.EXHAUSTED }
    val urgent = usages.values.count { it.level == BudgetLevel.URGENT }
    val caution = usages.values.count { it.level == BudgetLevel.CAUTION }
    fun display(amount: Double, currency: String): String = when {
        hideBalances -> "••••••"
        !amount.isFinite() -> "—"
        else -> money(amount, currency)
    }
    var aiCollapsed by remember { mutableStateOf(false) }
    var transferSource by remember { mutableStateOf<Long?>(null) }
    if (!hideBalances) transferSource?.let { id ->
        BudgetRedistributionDialog(budgets, id, transactions, auto, rates, { transferSource = null }) { updated -> redistribute(updated); transferSource = null }
    }

    val budgetListState = rememberLazyListState()
    Box(Modifier.fillMaxSize()) {
        key(hideBalances) {
    LazyColumn(
        state = budgetListState,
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
                        subtitle = if (hideBalances) "${budgets.size} лимитов" else "${budgets.size} лимитов • превышено: $exceeded",
                        action = { Button(onClick = add, shape = RoundedCornerShape(14.dp)) { Text("+ Бюджет", fontWeight = FontWeight.Bold) } }
                    )
                    if (budgets.isNotEmpty()) {
                        val statusColor = budgetStatusColor(summary, hideBalances)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricCard("Лимит", display(totalLimit, c), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                            MetricCard("Учтено", display(totalSpent, c), if (hideBalances) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error, Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            BudgetStatusBadge(summary, hideBalances, Modifier.weight(1f))
                            Text(if (hideBalances) "••••••" else if (summary.valid) "${summary.percentLabel} использовано" else "—",
                                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = statusColor, textAlign = TextAlign.End)
                        }
                        BudgetProgressIndicator(summary, hideBalances)
                        Text(when {
                            hideBalances -> "Остаток: ••••••"
                            !summary.valid -> "Общий процент и остаток недоступны"
                            summary.level == BudgetLevel.EXCEEDED -> "Превышение: ${display(-totalRemaining, c)}"
                            summary.level == BudgetLevel.EXHAUSTED -> "Остаток: ${display(0.0, c)}"
                            else -> "Остаток: ${display(totalRemaining, c)}"
                        }, fontWeight = FontWeight.Bold, color = if (!hideBalances && summary.level == BudgetLevel.EXCEEDED) statusColor else MaterialTheme.colorScheme.onSurface)
                        // Do not remove sibling Text nodes when privacy changes; mask the
                        // values in place. Separate limits can be exhausted even with a healthy total.
                        Text(when {
                            hideBalances -> "Статус отдельных бюджетов скрыт"
                            exceeded + exhausted + urgent + caution + invalid == 0 -> "Все отдельные бюджеты в норме."
                            else -> "Отдельные бюджеты: " + listOfNotNull(
                                "превышено $exceeded".takeIf { exceeded > 0 },
                                "исчерпано $exhausted".takeIf { exhausted > 0 },
                                "почти исчерпано $urgent".takeIf { urgent > 0 },
                                "внимание $caution".takeIf { caution > 0 },
                                "нет корректного лимита $invalidLimits".takeIf { invalidLimits > 0 },
                                "нет данных ${invalid - invalidLimits}".takeIf { invalid > invalidLimits }
                            ).joinToString(" • ")
                        }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(when {
                            hideBalances -> "Подробности расходов скрыты."
                            allMatched.size != uniqueMatched.size -> "Бюджеты пересекаются. Расходы без повторов: ${display(uniqueSpent, c)}."
                            else -> "Бюджеты не пересекаются."
                        }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            val usage = usages.getValue(x.id)
            val allocation = allocations.getValue(x.id)
            val remaining = allocation.effective - spent
            val statusColor = budgetStatusColor(usage, hideBalances)
            VipCard(modifier = Modifier.fillMaxWidth(), borderColor = statusColor.copy(alpha = 0.28f)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Text(x.name, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(listOf(x.period, if (x.matchingMode == BUDGET_MATCH_SMART) "По названию" else x.category.ifBlank { "Все категории" }, x.accountName.ifBlank { "Все счета" }).joinToString(" • "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(if (hideBalances) "Количество операций скрыто" else "Учтено операций: ${matched[x.id].orEmpty().size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(if (hideBalances) "••••••" else usage.percentLabel, modifier = Modifier.widthIn(max = 144.dp), fontWeight = FontWeight.ExtraBold, color = statusColor,
                            style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (x.rolloverStartMonth > 0 || allocation.adjustment != 0.0) {
                        Text("Базовый лимит: " + display(allocation.base, x.currency), style = MaterialTheme.typography.labelMedium)
                        if (x.rolloverStartMonth > 0) Text("Накоплено: " + display(if (allocation.known) allocation.carry else Double.NaN, x.currency), style = MaterialTheme.typography.bodySmall)
                        if (allocation.adjustment != 0.0) Text("Перераспределение: " + display(allocation.adjustment, x.currency), style = MaterialTheme.typography.bodySmall)
                        Text("Доступный лимит: " + display(allocation.effective, x.currency), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                    BudgetStatusBadge(usage, hideBalances)
                    BudgetProgressIndicator(usage, hideBalances)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("Потрачено", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(display(spent, x.currency), fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            val label = when {
                                hideBalances || !usage.valid -> "Остаток"
                                usage.level == BudgetLevel.EXCEEDED -> "Превышение"
                                else -> "Осталось"
                            }
                            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(when {
                                hideBalances -> "••••••"
                                !usage.valid -> "—"
                                usage.level == BudgetLevel.EXHAUSTED -> display(0.0, x.currency)
                                usage.level == BudgetLevel.EXCEEDED -> display(-remaining, x.currency)
                                else -> display(remaining, x.currency)
                            }, fontWeight = FontWeight.Bold, color = if (!hideBalances && usage.level == BudgetLevel.EXCEEDED) statusColor else MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.End)
                        }
                    }
                    if (!hideBalances && isMonthlyBudget(x) && remaining > 0 && budgets.any { it.id != x.id && it.currency == x.currency && isMonthlyBudget(it) }) {
                        OutlinedButton(onClick = { transferSource = x.id }, modifier = Modifier.fillMaxWidth()) { Text("Перераспределить") }
                    }
                    Row(Modifier.fillMaxWidth(), Arrangement.End, Alignment.CenterVertically) {
                        TextButton(onClick = { edit(x) }) { Text("Изменить") }
                        TextButton(onClick = { remove(x) }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
        item {
            BudgetAiCard(budgets, transactions, c, auto, rates, edit, aiCollapsed, hideBalances) { aiCollapsed = !aiCollapsed }
        }
    }
        }
    }
}


@Composable
private fun BudgetRedistributionDialog(
    budgets: List<Budget>, sourceId: Long, transactions: List<Transaction>, auto: Boolean, rates: Map<String, Double>,
    close: () -> Unit, save: (List<Budget>) -> Unit
) {
    val source = budgets.firstOrNull { it.id == sourceId } ?: return
    val choices = budgets.filter { it.id != source.id && it.currency == source.currency && isMonthlyBudget(it) }
    var selected by remember(sourceId) { mutableStateOf(choices.firstOrNull()?.id) }
    var amountText by remember(sourceId) { mutableStateOf("") }
    val amount = amountText.replace(" ", "").replace(",", ".").toDoubleOrNull()
    val result = selected?.let { id -> amount?.let { redistributeBudget(budgets, sourceId, id, it, transactions, auto, rates) } }
    val remaining = budgetEffectiveLimit(source, transactions, auto, rates) - budgetSpent(source, transactions, auto, rates)
    VipModalDialog(
        title = "Перераспределение бюджета", subtitle = "Только лимиты текущего месяца; счета и операции не меняются",
        badge = "БЮДЖЕТ", onDismiss = close,
        footer = {
            ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f), onClick = close)
            ObsidianGoldButton("Перенести", modifier = Modifier.weight(1f), enabled = result != null, onClick = { result?.let(save) })
        }
    ) {
        Text("Из: ${source.name}")
        Text("Свободно: ${money(remaining, source.currency)}", fontWeight = FontWeight.Bold)
        Text("В бюджет:")
        choices.forEach { choice ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = selected == choice.id, onClick = { selected = choice.id })
                Text(choice.name, Modifier.weight(1f))
            }
        }
        OutlinedTextField(amountText, { amountText = it }, label = { Text("Сумма (${source.currency})") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        if (result == null && amountText.isNotBlank()) Text("Укажите сумму в пределах свободного остатка.", color = MaterialTheme.colorScheme.error)
        result?.let { updated ->
            val from = updated.first { it.id == sourceId }
            val to = updated.first { it.id == selected }
            Text("После: ${from.name} • ${money(budgetEffectiveLimit(from, transactions, auto, rates), from.currency)}")
            Text("После: ${to.name} • ${money(budgetEffectiveLimit(to, transactions, auto, rates), to.currency)}")
        }
    }
}
