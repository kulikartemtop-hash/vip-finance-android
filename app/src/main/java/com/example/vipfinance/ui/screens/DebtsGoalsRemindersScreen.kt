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

@Composable internal fun Debts(items: List<Debt>, add: () -> Unit, progress: (Debt) -> Unit, remove: (Debt) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column { Text("Долги", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold); Text(items.size.toString() + " обязательств", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            FilledTonalButton(onClick = add) { Text("+ Долг") }
        }
        if (items.isEmpty()) Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Долгов пока нет", fontWeight = FontWeight.SemiBold)
                Text("Добавьте обязательство, чтобы видеть сумму и проценты.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items.forEach { d ->
            val interestAmount = d.interestSurcharge()
            val total = d.totalDue()
            val remaining = (total - d.paid).coerceAtLeast(0.0)
            val paidRatio = if (total > 0) (d.paid / total).coerceIn(0.0, 1.0) else 0.0
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), elevation = CardDefaults.cardElevation(3.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) { Text(if (d.mine) "Я должен" else "Мне должны", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary); Text(d.person, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) }
                        TextButton(onClick = { remove(d) }) { Text("Удалить") }
                    }
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                        MetricCard("Основной долг", "%.2f RUB".format(d.amount), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        MetricCard("Итого", "%.2f RUB".format(total), if (d.interest) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    }
                    if (d.interest) Text("Разовая надбавка: %.2f RUB (%.2f%% от суммы)".format(interestAmount, d.interestRate), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    Text("Погашено: " + money(d.paid, "RUB") + " • Осталось: " + money(remaining, "RUB"), style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(progress = { paidRatio.toFloat() }, Modifier.fillMaxWidth().height(7.dp))
                    if (d.dueDate.isNotBlank()) Text("Срок: " + d.dueDate, style = MaterialTheme.typography.bodySmall)
                    if (d.note.isNotBlank()) Text(d.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), Arrangement.End) { TextButton(onClick = { progress(d) }, enabled = remaining > 0.0) { Text("Погасить") }; TextButton(onClick = { remove(d) }) { Text("Удалить") } }
                }
            }
        }
    }
}

@Composable
internal fun Goals(items: List<Goal>, currency: String, auto: Boolean, rates: Map<String, Double>, add: () -> Unit, progress: (Goal) -> Unit, edit: (Goal) -> Unit, remove: (Goal) -> Unit) {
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
    }.sortedWith(when(sort) {
        "Прогресс" -> compareByDescending<Goal> { if (it.target > 0) it.saved / it.target else 0.0 }
        "Сумма" -> compareByDescending { it.target - it.saved }
        else -> compareBy { days(it) ?: Long.MAX_VALUE }
    })
    val target = items.sumOf { conv(it.target, it.currency, currency, auto, rates) }
    val saved = items.sumOf { conv(it.saved, it.currency, currency, auto, rates) }
    val remaining = items.sumOf { conv((it.target - it.saved).coerceAtLeast(0.0), it.currency, currency, auto, rates) }
    val percent = if (target > 0) (saved / target).coerceIn(0.0, 1.0) else 0.0
    val cur = currency
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Цели", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Планы, накопления и большие покупки", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalButton(onClick = add) { Text("+ Цель") }
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(5.dp)) {
            Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Column {
                        Text("Общий прогресс", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text((percent * 100).toInt().toString() + "%", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(items.count { done(it) }.toString() + "/" + items.size + " выполнено", style = MaterialTheme.typography.labelMedium)
                }
                LinearProgressIndicator({ percent.toFloat() }, Modifier.fillMaxWidth().height(9.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricCard("Накоплено", money(saved, cur), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    MetricCard("Осталось", money(remaining, cur), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                }
                Text("Общая сумма целей: " + money(target, cur), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Поиск цели") }, shape = RoundedCornerShape(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf("Все", "Активные", "Выполнены", "Просрочены").forEach { x -> FilterChip(filter == x, { filter = x }, label = { Text(x) }) }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.End, Alignment.CenterVertically) {
            Text("Сортировка ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            listOf("Срок", "Прогресс", "Сумма").forEach { x -> FilterChip(sort == x, { sort = x }, label = { Text(x) }) }
        }
        if (list.isEmpty()) {
            PremiumEmptyState(
                title = if (items.isEmpty()) "Целей пока нет" else "Ничего не найдено",
                description = if (items.isEmpty()) "Создайте первую цель и начните копить." else "Попробуйте изменить фильтр или поиск.",
                actionLabel = if (items.isEmpty()) "Создать цель" else null,
                onAction = if (items.isEmpty()) add else null,
                symbol = "◎"
            )
        }
        list.forEach { g ->
            val p = if (g.target > 0) (g.saved / g.target).coerceIn(0.0, 1.0) else 0.0
            val left = (g.target - g.saved).coerceAtLeast(0.0)
            val d = days(g)
            val isDone = done(g)
            val isLate = late(g)
            val month = if (d != null && d > 0) left / (d.toDouble() / 30.44) else 0.0
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(5.dp)) {
                Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Text(g.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(when {
                                isDone -> "✓ Цель достигнута"
                                isLate -> "⚠ Срок прошёл"
                                d != null -> "До срока: " + d.coerceAtLeast(0) + " дн."
                                else -> "Без срока"
                            }, style = MaterialTheme.typography.bodySmall, color = if (isLate) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text((p * 100).toInt().toString() + "%", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    LinearProgressIndicator({ p.toFloat() }, Modifier.fillMaxWidth().height(10.dp))
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Column { Text("Накоплено", style = MaterialTheme.typography.labelSmall); Text(money(g.saved, g.currency), fontWeight = FontWeight.Bold) }
                        Column(horizontalAlignment = Alignment.End) { Text("Цель", style = MaterialTheme.typography.labelSmall); Text(money(g.target, g.currency), fontWeight = FontWeight.Bold) }
                    }
                    Text("Осталось: " + money(left, g.currency), fontWeight = FontWeight.SemiBold)
                    if (d != null && d > 0 && !isDone) Text("Рекомендуемый темп: " + money(month, g.currency) + "/мес.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    if (g.deadline.isNotBlank()) Text("Срок: " + g.deadline, style = MaterialTheme.typography.labelSmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        FilledTonalButton(onClick = { progress(g) }, Modifier.weight(1f), enabled = !isDone) { Text(if (isDone) "Готово" else "+ Пополнить") }
                        OutlinedButton(onClick = { edit(g) }, Modifier.weight(1f)) { Text("Изменить") }
                        TextButton(onClick = { remove(g) }) { Text("Удалить") }
                    }
                }
            }
        }
    }
}

@Composable internal fun Reminders(items: List<Reminder>, add: () -> Unit, toggle: (Reminder) -> Unit, remove: (Reminder) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column { Text("Напоминания", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold); Text("Платежи и финансовые задачи", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            FilledTonalButton(onClick = add) { Text("+ Напоминание") }
        }
        if (items.isEmpty()) PremiumEmptyState(
            title = "Напоминаний пока нет",
            description = "Добавьте дату, чтобы не забыть важный платёж.",
            actionLabel = "Добавить напоминание",
            onAction = add,
            symbol = "◷"
        )
        items.forEach { item ->
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), elevation = CardDefaults.cardElevation(3.dp)) {
                Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(if (item.done) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                        Text(if (item.done) "✓" else "!", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.title, fontWeight = FontWeight.Bold)
                        Text(item.date + " • " + item.repeat, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (item.amount > 0) Text(money(item.amount, "RUB"), style = MaterialTheme.typography.labelMedium)
                    }
                    Switch(item.done, { toggle(item) })
                    TextButton(onClick = { remove(item) }) { Text("Удалить") }
                }
            }
        }
    }
}
