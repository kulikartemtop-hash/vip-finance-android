package com.example.vipfinance.ui.screens

import com.example.vipfinance.ui.theme.LocalVipFinish
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.*
import com.example.vipfinance.core.*
import com.example.vipfinance.ui.components.*
import java.util.Calendar

@Composable
internal fun CashbackScreen(
    rules: List<CashbackRule>,
    accounts: List<Account>,
    categories: List<Category>,
    transactions: List<Transaction>,
    currency: String,
    auto: Boolean,
    rates: Map<String, Double>,
    onAddRule: (CashbackRule) -> Unit,
    onDeleteRule: (CashbackRule) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedCheckCategory by remember { mutableStateOf("Продукты") }

    val monthStart = remember {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    val monthExpenses = remember(transactions, monthStart) {
        transactions.filter { !it.income && it.operationType != "transfer" && it.timestamp >= monthStart }
    }

    // Calculate estimated cashback this month per transaction using best matching rule for its account
    val cashbackByAccount = remember(monthExpenses, rules, currency, auto, rates) {
        val map = mutableMapOf<String, Double>()
        monthExpenses.forEach { t ->
            val matching = rules.filter {
                it.accountName.equals(t.accountName, ignoreCase = true) &&
                    (it.category.equals(t.category, ignoreCase = true) || it.category == "Все покупки")
            }
            val bestPct = matching.maxOfOrNull { it.percent } ?: 0.0
            if (bestPct > 0.0) {
                val earned = conv(t.amount, t.currency, currency, auto, rates) * (bestPct / 100.0)
                map[t.accountName] = (map[t.accountName] ?: 0.0) + earned
            }
        }
        map
    }

    val totalCashbackMonth = remember(cashbackByAccount) { cashbackByAccount.values.sum() }
    val expenseCategories = remember(categories) { categories.filter { it.kind == "expense" }.map { it.name }.distinct() }

    val bestRecommendations = remember(rules, selectedCheckCategory) {
        rules.filter { it.category.equals(selectedCheckCategory, ignoreCase = true) || it.category == "Все покупки" }
            .groupBy { it.accountName }
            .mapValues { (_, list) -> list.maxByOrNull { it.percent }!! }
            .values
            .sortedByDescending { it.percent }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 124.dp)
    ) {
        // Hero Summary Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = LocalVipFinish.current.shellMid, contentColor = LocalVipFinish.current.text),
                border = BorderStroke(1.2.dp, LocalVipFinish.current.accent.copy(alpha = 0.45f))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(LocalVipFinish.current.heroStops))
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("КЭШБЭК ЗА ТЕКУЩИЙ МЕСЯЦ", style = MaterialTheme.typography.labelSmall, color = LocalVipFinish.current.accent, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                                Text(money(totalCashbackMonth, currency), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold, color = LocalVipFinish.current.text)
                            }
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showAddDialog = true
                                },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Правило", fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(
                            if (rules.isEmpty()) "Добавьте повышенные категории ваших карт, чтобы видеть выгоду"
                            else "Активных правил: ${rules.size} • Учтено трат за месяц: ${monthExpenses.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFB3ACA0)
                        )
                    }
                }
            }
        }

        // Smart Recommender: "Чем платить?"
        item {
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    VipSectionHeader(
                        eyebrow = "Умный советник",
                        title = "Чем выгоднее платить?",
                        subtitle = "Выберите категорию покупки"
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(expenseCategories.ifEmpty { listOf("Продукты", "Транспорт", "Рестораны и кафе", "Топливо") }) { catName ->
                            FilterChip(
                                selected = selectedCheckCategory == catName,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedCheckCategory = catName
                                },
                                label = { Text(catName) }
                            )
                        }
                    }
                    if (bestRecommendations.isEmpty()) {
                        Text(
                            "Для категории «$selectedCheckCategory» пока нет правил кэшбэка.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        bestRecommendations.take(3).forEachIndexed { idx, rule ->
                            val isTop = idx == 0
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = if (isTop) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, if (isTop) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                            ) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    VipVectorBadge(
                                        imageVector = if (isTop) Icons.Rounded.WorkspacePremium else Icons.Rounded.CreditCard,
                                        tint = if (isTop) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                        size = 40.dp
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(rule.accountName, fontWeight = FontWeight.ExtraBold)
                                        Text(if (isTop) "Лучший выбор • ${rule.category}" else rule.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        "${"%.1f".format(rule.percent).removeSuffix(".0")}%",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isTop) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Active Rules List
        item {
            VipSectionHeader(
                eyebrow = "Мои карты",
                title = "Категории кэшбэка",
                subtitle = if (rules.isEmpty()) "Пока пусто" else "Нажмите на корзину, чтобы удалить правило"
            )
        }

        if (rules.isEmpty()) {
            item {
                PremiumEmptyState(
                    title = "Правил кэшбэка пока нет",
                    description = "Добавьте, например: Тинькофф → Продукты 5%, АЗС 3% — и приложение само посчитает вашу выгоду.",
                    actionLabel = "Добавить правило",
                    onAction = { showAddDialog = true },
                    iconVector = Icons.Rounded.Percent
                )
            }
        } else {
            items(rules, key = { it.id }) { rule ->
                val earnedOnCard = cashbackByAccount[rule.accountName] ?: 0.0
                VipCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        VipVectorBadge(Icons.Rounded.Percent, MaterialTheme.colorScheme.primary, size = 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(rule.accountName, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall)
                            Text(rule.category, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (earnedOnCard > 0.0) {
                                Text("Накоплено по карте: ${money(earnedOnCard, currency)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                "${"%.1f".format(rule.percent).removeSuffix(".0")}%",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        IconButton(onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDeleteRule(rule)
                        }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var acc by remember { mutableStateOf(accounts.firstOrNull { !it.hidden }?.name ?: accounts.firstOrNull()?.name.orEmpty()) }
        var cat by remember { mutableStateOf(expenseCategories.firstOrNull() ?: "Продукты") }
        var pctText by remember { mutableStateOf("5") }
        val pctVal = pctText.replace(',', '.').toDoubleOrNull() ?: 0.0

        VipModalDialog(
            title = "Новое правило кэшбэка",
            subtitle = "Укажите карту, категорию и процент возврата",
            iconVector = Icons.Rounded.Percent,
            onDismiss = { showAddDialog = false },
            footer = {
                ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f)) { showAddDialog = false }
                ObsidianGoldButton(
                    text = "Сохранить",
                    icon = Icons.Rounded.Check,
                    enabled = acc.isNotBlank() && cat.isNotBlank() && pctVal > 0.0 && pctVal <= 100.0,
                    modifier = Modifier.weight(1.4f)
                ) {
                    onAddRule(CashbackRule(accountName = acc, category = cat, percent = pctVal))
                    showAddDialog = false
                }
            }
        ) {
            DialogGroup("Карта / счёт") {
                if (accounts.isEmpty()) {
                    Text("Сначала создайте счёт или карту.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(accounts) { a ->
                            ObsidianChip(a.name, selected = acc == a.name, icon = vipIconVector(a.icon), onClick = { acc = a.name })
                        }
                    }
                }
            }
            DialogGroup("Категория") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item { ObsidianChip("Все покупки", selected = cat == "Все покупки", onClick = { cat = "Все покупки" }) }
                    items(expenseCategories) { name ->
                        ObsidianChip(name, selected = cat == name, onClick = { cat = name })
                    }
                }
            }
            DialogGroup("Процент кэшбэка") {
                DialogField("Процент (%)", "Например: 1, 3, 5, 10", pctText, { pctText = it })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("1", "3", "5", "10", "15").forEach { preset ->
                        ObsidianChip("$preset%", selected = pctText == preset, modifier = Modifier.weight(1f), onClick = { pctText = preset })
                    }
                }
            }
        }
    }
}
