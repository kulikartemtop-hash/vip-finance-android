package com.example.vipfinance.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.vipfinance.*
import com.example.vipfinance.core.*
import com.example.vipfinance.ui.components.*

@Composable
internal fun Debts(items: List<Debt>, add: () -> Unit, progress: (Debt) -> Unit, remove: (Debt) -> Unit) {
    val totalOwedByMe = items.filter { it.mine }.sumOf { (it.totalDue() - it.paid).coerceAtLeast(0.0) }
    val totalOwedToMe = items.filter { !it.mine }.sumOf { (it.totalDue() - it.paid).coerceAtLeast(0.0) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 104.dp)
    ) {
        item {
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    VipSectionHeader(
                        eyebrow = "Обязательства",
                        title = "Долги",
                        subtitle = "${items.size} активных записей",
                        action = { Button(onClick = add, shape = RoundedCornerShape(14.dp)) { Text("+ Долг", fontWeight = FontWeight.Bold) } }
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricCard("Я должен", money(totalOwedByMe, "RUB"), MaterialTheme.colorScheme.error, Modifier.weight(1f))
                        MetricCard("Мне должны", money(totalOwedToMe, "RUB"), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    }
                }
            }
        }
        if (items.isEmpty()) {
            item {
                PremiumEmptyState(
                    title = "Долгов пока нет",
                    description = "Добавьте обязательство, чтобы видеть остаток, проценты и сроки возврата.",
                    actionLabel = "Добавить долг",
                    onAction = add,
                    symbol = "↻"
                )
            }
        }
        items(items, key = { it.id }) { d ->
            val interestAmount = d.interestSurcharge()
            val total = d.totalDue()
            val remaining = (total - d.paid).coerceAtLeast(0.0)
            val paidRatio = if (total > 0) (d.paid / total).coerceIn(0.0, 1.0) else 0.0
            val accent = if (d.mine) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            VipCard(modifier = Modifier.fillMaxWidth(), borderColor = accent.copy(alpha = 0.25f)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (d.mine) "Я ДОЛЖЕН" else "МНЕ ДОЛЖНЫ", style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.ExtraBold)
                            Text(d.person, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge)
                        }
                        Surface(shape = RoundedCornerShape(12.dp), color = accent.copy(alpha = 0.14f)) {
                            Text("${(paidRatio * 100).toInt()}%", Modifier.padding(horizontal = 10.dp, vertical = 5.dp), color = accent, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricCard("Основной", money(d.amount, "RUB"), MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                        MetricCard("Итого", money(total, "RUB"), accent, Modifier.weight(1f))
                    }
                    if (d.interest) {
                        Text("Разовая надбавка: ${money(interestAmount, "RUB")} (${"%.2f".format(d.interestRate)}%)", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                    }
                    VipAnimatedProgressBar(progress = paidRatio.toFloat(), color = accent, height = 8.dp)
                    Text("Погашено: ${money(d.paid, "RUB")} • Осталось: ${money(remaining, "RUB")}", style = MaterialTheme.typography.bodySmall)
                    if (d.dueDate.isNotBlank()) Text("Срок: ${d.dueDate}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (d.note.isNotBlank()) Text(d.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { progress(d) }, enabled = remaining > 0.0, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                            Text(if (remaining <= 0.0) "Погашено ✓" else "Погасить")
                        }
                        TextButton(onClick = { remove(d) }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Goals(
    items: List<Goal>,
    currency: String,
    auto: Boolean,
    rates: Map<String, Double>,
    add: () -> Unit,
    progress: (Goal) -> Unit,
    edit: (Goal) -> Unit,
    remove: (Goal) -> Unit
) {
    var filter by remember { mutableStateOf("Все") }
    var search by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf("Срок") }
    val now = System.currentTimeMillis()
    fun days(g: Goal): Long? = parseDateEnd(g.deadline)?.let { (it - now) / 86400000L }
    fun done(g: Goal) = g.target > 0 && g.saved >= g.target
    fun late(g: Goal) = !done(g) && (days(g)?.let { it < 0 } == true)

    val list = items.filter { g ->
        (search.isBlank() || g.name.contains(search, true)) && when (filter) {
            "Активные" -> !done(g) && !late(g)
            "Выполнены" -> done(g)
            "Просрочены" -> late(g)
            else -> true
        }
    }.sortedWith(when (sort) {
        "Прогресс" -> compareByDescending<Goal> { if (it.target > 0) it.saved / it.target else 0.0 }
        "Сумма" -> compareByDescending { it.target - it.saved }
        else -> compareBy { days(it) ?: Long.MAX_VALUE }
    })

    val target = items.sumOf { conv(it.target, it.currency, currency, auto, rates) }
    val saved = items.sumOf { conv(it.saved, it.currency, currency, auto, rates) }
    val remaining = items.sumOf { conv((it.target - it.saved).coerceAtLeast(0.0), it.currency, currency, auto, rates) }
    val percent = if (target > 0) (saved / target).coerceIn(0.0, 1.0) else 0.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 104.dp)
    ) {
        item {
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    VipSectionHeader(
                        eyebrow = "Накопления",
                        title = "Цели",
                        subtitle = "${items.count { done(it) }} из ${items.size} достигнуто",
                        action = { Button(onClick = add, shape = RoundedCornerShape(14.dp)) { Text("+ Цель", fontWeight = FontWeight.Bold) } }
                    )
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("Общий прогресс", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${(percent * 100).toInt()}%", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                    }
                    VipAnimatedProgressBar(progress = percent.toFloat(), color = MaterialTheme.colorScheme.primary, height = 10.dp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricCard("Накоплено", money(saved, currency), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        MetricCard("Осталось", money(remaining, currency), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                    }
                }
            }
        }
        item {
            OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Поиск цели") }, shape = RoundedCornerShape(18.dp))
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("Все", "Активные", "Выполнены", "Просрочены")) { x ->
                    FilterChip(filter == x, { filter = x }, label = { Text(x) })
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.End, Alignment.CenterVertically) {
                Text("Сортировка: ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf("Срок", "Прогресс", "Сумма").forEach { x ->
                    FilterChip(sort == x, { sort = x }, label = { Text(x) }, modifier = Modifier.padding(start = 4.dp))
                }
            }
        }
        if (list.isEmpty()) {
            item {
                PremiumEmptyState(
                    title = if (items.isEmpty()) "Целей пока нет" else "Ничего не найдено",
                    description = if (items.isEmpty()) "Создайте первую цель и отслеживайте прогресс накоплений." else "Попробуйте изменить фильтр или поиск.",
                    actionLabel = if (items.isEmpty()) "Создать цель" else null,
                    onAction = if (items.isEmpty()) add else null,
                    symbol = "🎯"
                )
            }
        }
        items(list, key = { it.id }) { g ->
            val p = if (g.target > 0) (g.saved / g.target).coerceIn(0.0, 1.0) else 0.0
            val left = (g.target - g.saved).coerceAtLeast(0.0)
            val d = days(g)
            val isDone = done(g)
            val isLate = late(g)
            val month = if (d != null && d > 0) left / (d.toDouble() / 30.44) else 0.0
            val accent = if (isLate) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            VipCard(modifier = Modifier.fillMaxWidth(), borderColor = accent.copy(alpha = 0.24f)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Text(g.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                            Text(
                                when {
                                    isDone -> "✓ Цель достигнута"
                                    isLate -> "⚠ Срок прошёл"
                                    d != null -> "До срока: ${d.coerceAtLeast(0)} дн."
                                    else -> "Без срока"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isLate) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text("${(p * 100).toInt()}%", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = accent)
                    }
                    VipAnimatedProgressBar(progress = p.toFloat(), color = accent, height = 10.dp)
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Column { Text("Накоплено", style = MaterialTheme.typography.labelSmall); Text(money(g.saved, g.currency), fontWeight = FontWeight.Bold) }
                        Column(horizontalAlignment = Alignment.End) { Text("Цель", style = MaterialTheme.typography.labelSmall); Text(money(g.target, g.currency), fontWeight = FontWeight.Bold) }
                    }
                    Text("Осталось: ${money(left, g.currency)}", fontWeight = FontWeight.SemiBold)
                    if (d != null && d > 0 && !isDone) Text("Рекомендуемый темп: ${money(month, g.currency)}/мес.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    if (g.deadline.isNotBlank()) Text("Срок: ${g.deadline}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(onClick = { progress(g) }, Modifier.weight(1f), enabled = !isDone, shape = RoundedCornerShape(14.dp)) { Text(if (isDone) "Готово ✓" else "+ Пополнить") }
                        OutlinedButton(onClick = { edit(g) }, Modifier.weight(0.9f), shape = RoundedCornerShape(14.dp)) { Text("Изменить") }
                        TextButton(onClick = { remove(g) }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Reminders(items: List<Reminder>, add: () -> Unit, toggle: (Reminder) -> Unit, remove: (Reminder) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 104.dp)
    ) {
        item {
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    VipSectionHeader(
                        eyebrow = "Расписание",
                        title = "Напоминания",
                        subtitle = "Регулярные платежи и финансовые задачи",
                        action = { Button(onClick = add, shape = RoundedCornerShape(14.dp)) { Text("+ Добавить", fontWeight = FontWeight.Bold) } }
                    )
                }
            }
        }
        if (items.isEmpty()) {
            item {
                PremiumEmptyState(
                    title = "Напоминаний пока нет",
                    description = "Добавьте дату важного платежа, чтобы ничего не пропустить.",
                    actionLabel = "Добавить напоминание",
                    onAction = add,
                    symbol = "⏰"
                )
            }
        }
        items(items, key = { it.id }) { item ->
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (item.done) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (item.done) "✓" else "⏰", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.title, fontWeight = FontWeight.Bold)
                        Text("${item.date} • ${item.repeat}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (item.amount > 0) Text(money(item.amount, "RUB"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Switch(item.done, { toggle(item) })
                    TextButton(onClick = { remove(item) }) { Text("✕", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}
