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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
internal fun Analytics(tx: List<Transaction>, c: String, auto: Boolean, r: Map<String, Double>) {
    var preset by remember { mutableStateOf("Сегодня") }
    var fromText by remember { mutableStateOf("") }
    var toText by remember { mutableStateOf("") }
    val now = Calendar.getInstance()
    val from = when (preset) {
        "Сегодня" -> startOfDay(now).timeInMillis
        "7 дней" -> daysAgoStart(6).timeInMillis
        "14 дней" -> daysAgoStart(13).timeInMillis
        "Месяц" -> Calendar.getInstance().apply {
            timeInMillis = now.timeInMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        "Год" -> Calendar.getInstance().apply {
            timeInMillis = now.timeInMillis
            set(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        else -> parseDateStart(fromText) ?: startOfDay(now).timeInMillis
    }
    val to = if (preset == "Свои даты") parseDateEnd(toText) ?: endOfDay(now).timeInMillis else endOfDay(now).timeInMillis
    val parsedCustomFrom = if (preset == "Свои даты") parseDateStart(fromText) else null
    val parsedCustomTo = if (preset == "Свои даты") parseDateEnd(toText) else null
    val invalidCustomRange = preset == "Свои даты" && (
        fromText.isBlank() || toText.isBlank() ||
        parsedCustomFrom == null || parsedCustomTo == null ||
        parsedCustomFrom > parsedCustomTo
    )
    val periodTx = if (invalidCustomRange || from > minOf(to, System.currentTimeMillis())) emptyList() else tx.filter { it.timestamp in from..minOf(to, System.currentTimeMillis()) && it.operationType != "transfer" }
    val income = periodTx.filter { it.income }.sumOf { conv(it.amount, it.currency, c, auto, r) }
    val expense = periodTx.filter { !it.income }.sumOf { conv(it.amount, it.currency, c, auto, r) }
    val cats = periodTx.filter { !it.income }.groupBy { it.category }.mapValues { (_, values) -> values.sumOf { conv(it.amount, it.currency, c, auto, r) } }.toList().sortedByDescending { it.second }
    val maxCat = cats.maxOfOrNull { it.second }?.coerceAtLeast(1.0) ?: 1.0
    val days = (0..6).map { offset ->
        val day = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
        val key = SimpleDateFormat("dd.MM", Locale.getDefault()).format(day.time)
        val dayTx = tx.filter { it.timestamp in startOfDay(day).timeInMillis..endOfDay(day).timeInMillis && it.operationType != "transfer" }
        Triple(key, dayTx.filter { it.income }.sumOf { conv(it.amount, it.currency, c, auto, r) }, dayTx.filter { !it.income }.sumOf { conv(it.amount, it.currency, c, auto, r) })
    }.reversed()
    val maxDay = days.maxOfOrNull { maxOf(it.second, it.third) }?.coerceAtLeast(1.0) ?: 1.0
    val periodDays = maxOf(1, ((to - from) / 86400000L + 1).toInt())
    val previousFrom = from - periodDays * 86400000L
    val previousTo = from - 1L
    val previousTx = tx.filter { it.timestamp in previousFrom..previousTo && it.operationType != "transfer" }
    val previousIncome = previousTx.filter { it.income }.sumOf { conv(it.amount, it.currency, c, auto, r) }
    val previousExpense = previousTx.filter { !it.income }.sumOf { conv(it.amount, it.currency, c, auto, r) }
    val savingsRate = if (income > 0) ((income - expense) / income * 100.0).coerceIn(-100.0, 100.0) else 0.0
    val healthScore = (50.0 + savingsRate * 0.5 +
        (if (expense <= previousExpense || previousExpense == 0.0) 10 else -10) +
        (if (income >= previousIncome || previousIncome == 0.0) 10 else -10)
    ).toInt().coerceIn(0, 100)
    val canSpend = (income - expense).coerceAtLeast(0.0)
    val largestExpense = periodTx.filter { !it.income }.maxByOrNull { conv(it.amount, it.currency, c, auto, r) }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("VIP FINANCE  •  INSIGHTS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
                    Text("Аналитика", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    Text("Финансовая картина за выбранный период", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) { listOf("Сегодня", "7 дней", "14 дней", "Месяц", "Год", "Свои даты").forEach { p -> FilterChip(preset == p, { preset = p }, label = { Text(p) }) } } }
        if (preset == "Свои даты") item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(fromText, { fromText = it }, label = { Text("С даты") }, placeholder = { Text("дд.мм.гггг") }, modifier = Modifier.weight(1f), singleLine = true, isError = fromText.isNotBlank() && parsedCustomFrom == null)
                    OutlinedTextField(toText, { toText = it }, label = { Text("По дату") }, placeholder = { Text("дд.мм.гггг") }, modifier = Modifier.weight(1f), singleLine = true, isError = toText.isNotBlank() && parsedCustomTo == null)
                }
                if (invalidCustomRange) {
                    Text(
                        "Укажите обе корректные даты в формате дд.мм.гггг. Начало периода не должно быть позже окончания.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { MetricCard("Доходы", money(income, c), MaterialTheme.colorScheme.primary, Modifier.weight(1f)); MetricCard("Расходы", money(expense, c), MaterialTheme.colorScheme.error, Modifier.weight(1f)) } }
        item {
            val netFlow = income - expense
            val expenseShare = if (income > 0.0) (expense / income).coerceIn(0.0, 1.0) else if (expense > 0.0) 1.0 else 0.0
            val flowAccent = if (netFlow >= 0.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, flowAccent.copy(alpha = 0.22f)),
                elevation = CardDefaults.cardElevation(3.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("ЧИСТЫЙ ДЕНЕЖНЫЙ ПОТОК", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
                            Text(money(netFlow, c), style = MaterialTheme.typography.headlineMedium, color = flowAccent, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        }
                        Surface(shape = RoundedCornerShape(14.dp), color = flowAccent.copy(alpha = 0.12f)) {
                            Text(if (netFlow >= 0.0) "Плюс" else "Минус", modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = flowAccent, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    LinearProgressIndicator(
                        progress = { expenseShare.toFloat() },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)),
                        color = flowAccent,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (income > 0.0) "Расходы — ${(expense / income * 100.0).toInt()}% доходов" else if (expense > 0.0) "Расходы без учтённых доходов" else "Пока нет движения денег",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text("${periodTx.size} оп.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(4.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Финансовое здоровье", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricCard("Оценка", "$healthScore/100", if (healthScore >= 70) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, Modifier.weight(1f))
                        MetricCard("Остаток периода", money(canSpend, c), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    }
                    Text("Норма накоплений: %.1f%%".format(savingsRate), style = MaterialTheme.typography.bodySmall)
                    if (largestExpense != null) Text("Самая крупная трата: " + largestExpense.title + " • " + money(conv(largestExpense.amount, largestExpense.currency, c, auto, r), c), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(4.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Сравнение с предыдущим периодом", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    val incomeDelta = if (previousIncome > 0.0) (income - previousIncome) / previousIncome * 100.0 else null
                    val expenseDelta = if (previousExpense > 0.0) (expense - previousExpense) / previousExpense * 100.0 else null
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Доходы", fontWeight = FontWeight.SemiBold)
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(money(income, c), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Text(if (incomeDelta == null) "Нет базы для сравнения" else (if (incomeDelta >= 0) "↑ " else "↓ ") + "%.1f%%".format(incomeDelta), style = MaterialTheme.typography.labelSmall, color = if (incomeDelta == null || incomeDelta >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                                }
                            }
                            LinearProgressIndicator(progress = { if (income + previousIncome > 0.0) (income / (income + previousIncome)).toFloat() else 0f }, modifier = Modifier.fillMaxWidth().height(6.dp), color = MaterialTheme.colorScheme.primary)
                            Text("Предыдущий период: " + money(previousIncome, c), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Расходы", fontWeight = FontWeight.SemiBold)
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(money(expense, c), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                                    Text(if (expenseDelta == null) "Нет базы для сравнения" else (if (expenseDelta > 0) "↑ " else if (expenseDelta < 0) "↓ " else "• ") + "%.1f%%".format(expenseDelta), style = MaterialTheme.typography.labelSmall, color = if (expenseDelta == null || expenseDelta <= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                                }
                            }
                            LinearProgressIndicator(progress = { if (expense + previousExpense > 0.0) (expense / (expense + previousExpense)).toFloat() else 0f }, modifier = Modifier.fillMaxWidth().height(6.dp), color = MaterialTheme.colorScheme.error)
                            Text("Предыдущий период: " + money(previousExpense, c), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(4.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Финансовый поток", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Динамика за последние 7 дней", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth().height(145.dp), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.Bottom) {
                        days.forEach { (label, inc, exp) ->
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(Modifier.height(105.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
                                    Box(Modifier.width(7.dp).height((8f + 90f * (inc / maxDay).toFloat()).dp).clip(RoundedCornerShape(5.dp)).background(MaterialTheme.colorScheme.primary))
                                    Box(Modifier.width(7.dp).height((8f + 90f * (exp / maxDay).toFloat()).dp).clip(RoundedCornerShape(5.dp)).background(MaterialTheme.colorScheme.error))
                                }
                                Text(label, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) { Text("Доходы", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary); Text("Расходы", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error) }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(4.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Итог за период", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(money(income - expense, c), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = if (income >= expense) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                    Text("${periodTx.size} операций учтено", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { Text("Куда уходят деньги", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        items(cats.take(8)) { (category, value) ->
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(2.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text(category, fontWeight = FontWeight.SemiBold); Text(money(value, c), fontWeight = FontWeight.Bold) }
                    LinearProgressIndicator(progress = { (value / maxCat).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(7.dp))
                    Text("${((value / expense.coerceAtLeast(1.0)) * 100).toInt()}% расходов", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            val repeated = periodTx.filter { !it.income }.groupBy { it.title.trim().lowercase(Locale.getDefault()) }.filter { it.key.isNotBlank() && it.value.size >= 2 }.entries.sortedByDescending { it.value.size }.take(3)
            val averageExpense = if (periodTx.count { !it.income } > 0) expense / periodTx.count { !it.income } else 0.0
            val unusual = periodTx.filter { !it.income }.filter { conv(it.amount, it.currency, c, auto, r) > averageExpense * 2 && averageExpense > 0 }.maxByOrNull { it.amount }
            val daysCount = maxOf(1.0, ((to - from).toDouble() / 86400000.0) + 1.0)
            val forecast30 = expense / daysCount * 30.0
            Card(shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(4.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Умные сигналы", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (repeated.isNotEmpty()) {
                        val r0 = repeated.first()
                        Text("Повторяющаяся трата: " + r0.value.first().title + " • " + r0.value.size + " раза", color = MaterialTheme.colorScheme.primary)
                    } else Text("Повторяющихся трат за период не найдено.", style = MaterialTheme.typography.bodySmall)
                    if (unusual != null) {
                        Text("Крупная трата: " + unusual.title + " • " + money(conv(unusual.amount, unusual.currency, c, auto, r), c), color = MaterialTheme.colorScheme.error)
                    } else Text("Необычно крупных трат не обнаружено.", style = MaterialTheme.typography.bodySmall)
                    if (expense > 0) {
                        Text("Ориентир расходов на 30 дней: " + money(forecast30, c), fontWeight = FontWeight.SemiBold)
                        Text("Расчёт основан только на расходах выбранного периода.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (periodTx.isEmpty()) item {
            PremiumEmptyState(
                title = if (invalidCustomRange) "Проверьте даты периода" else "Нет операций за выбранный период",
                description = if (invalidCustomRange) "Исправьте даты выше — аналитика пересчитается автоматически." else "Добавьте доход или расход, чтобы увидеть аналитику.",
                symbol = if (invalidCustomRange) "!" else "◔"
            )
        }
    }
}
