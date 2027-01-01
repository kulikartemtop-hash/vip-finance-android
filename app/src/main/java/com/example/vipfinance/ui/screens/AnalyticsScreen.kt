package com.example.vipfinance.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.vipfinance.*
import com.example.vipfinance.core.*
import com.example.vipfinance.ui.components.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val donutPalette = listOf(
    Color(0xFFD9B86C), // Champagne Gold
    Color(0xFF62D4B8), // Muted Mint
    Color(0xFFA88642), // Warm Bronze
    Color(0xFFE56B6F), // Muted Coral
    Color(0xFFC9C0B0), // Warm Stone
    Color(0xFF7D7465), // Deep Taupe
    Color(0xFFF3DC9B), // Light Gold
    Color(0xFF5A5666)  // Obsidian Slate
)

@Composable
internal fun Analytics(tx: List<Transaction>, c: String, auto: Boolean, r: Map<String, Double>, accounts: List<Account> = emptyList(), hideBalances: Boolean = false) {
    var preset by remember { mutableStateOf("Месяц") }
    var fromText by remember { mutableStateOf("") }
    var toText by remember { mutableStateOf("") }
    var selectedSlice by remember { mutableStateOf<String?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val now = Calendar.getInstance()
    val from = when (preset) {
        "Сегодня" -> startOfDay(now).timeInMillis
        "7 дней" -> daysAgoStart(6).timeInMillis
        "14 дней" -> daysAgoStart(13).timeInMillis
        "Месяц" -> Calendar.getInstance().apply {
            timeInMillis = now.timeInMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        "Год" -> Calendar.getInstance().apply {
            timeInMillis = now.timeInMillis
            set(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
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
    val periodTx = if (invalidCustomRange || from > minOf(to, System.currentTimeMillis())) emptyList() else tx.filter { it.timestamp in from..minOf(to, System.currentTimeMillis()) && it.operationType != "transfer" && it.balanceApplied && (accounts.isEmpty() || accounts.any { account -> !account.hidden && account.name == it.accountName }) }
    val income = periodTx.filter { it.income }.sumOf { conv(it.amount, it.currency, c, auto, r) }
    val expense = periodTx.filter { !it.income }.sumOf { conv(it.amount, it.currency, c, auto, r) }
    val cats = periodTx.filter { !it.income }.groupBy { it.category }
        .mapValues { (_, values) -> values.sumOf { conv(it.amount, it.currency, c, auto, r) } }
        .toList().sortedByDescending { it.second }
    val maxCat = cats.maxOfOrNull { it.second }?.coerceAtLeast(1.0) ?: 1.0

    val donutSlices = remember(cats) {
        val top = cats.take(6)
        val otherSum = cats.drop(6).sumOf { it.second }
        buildList {
            top.forEachIndexed { idx, (name, value) ->
                add(DonutSlice(name, value, donutPalette[idx % donutPalette.size]))
            }
            if (otherSum > 0.0) add(DonutSlice("Прочее", otherSum, donutPalette.last()))
        }
    }

    val days = (0..6).map { offset ->
        val day = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
        val key = SimpleDateFormat("dd.MM", Locale.getDefault()).format(day.time)
        val dayTx = tx.filter { it.timestamp in startOfDay(day).timeInMillis..endOfDay(day).timeInMillis && it.operationType != "transfer" }
        Triple(key, dayTx.filter { it.income }.sumOf { conv(it.amount, it.currency, c, auto, r) }, dayTx.filter { !it.income }.sumOf { conv(it.amount, it.currency, c, auto, r) })
    }.reversed()
    val maxDay = days.maxOfOrNull { maxOf(it.second, it.third) }?.coerceAtLeast(1.0) ?: 1.0

    val periodDays = maxOf(1, ((to - from) / 86400000L + 1).toInt())
    val previousTx = tx.filter { it.timestamp in (from - periodDays * 86400000L)..(from - 1L) && it.operationType != "transfer" }
    val previousIncome = previousTx.filter { it.income }.sumOf { conv(it.amount, it.currency, c, auto, r) }
    val previousExpense = previousTx.filter { !it.income }.sumOf { conv(it.amount, it.currency, c, auto, r) }
    val savingsRate = if (income > 0) ((income - expense) / income * 100.0).coerceIn(-100.0, 100.0) else 0.0
    val healthScore = (50.0 + savingsRate * 0.5 +
        (if (expense <= previousExpense || previousExpense == 0.0) 10 else -10) +
        (if (income >= previousIncome || previousIncome == 0.0) 10 else -10)
        ).toInt().coerceIn(0, 100)
    val largestExpense = periodTx.filter { !it.income }.maxByOrNull { conv(it.amount, it.currency, c, auto, r) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 124.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("ПЕРИОД АНАЛИЗА", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                FilledTonalButton(
                    onClick = { showExportDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.IosShare, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("PDF / Wrapped", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Сегодня", "7 дней", "14 дней", "Месяц", "Год", "Свои даты").forEach { p ->
                    FilterChip(
                        selected = preset == p,
                        onClick = { preset = p; selectedSlice = null },
                        label = { Text(p, fontWeight = if (preset == p) FontWeight.Bold else FontWeight.Medium) }
                    )
                }
            }
        }

        if (preset == "Свои даты") {
            item {
                VipCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(fromText, { fromText = it }, label = { Text("С даты") }, placeholder = { Text("дд.мм.гггг") }, modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(14.dp), isError = fromText.isNotBlank() && parsedCustomFrom == null)
                            OutlinedTextField(toText, { toText = it }, label = { Text("По дату") }, placeholder = { Text("дд.мм.гггг") }, modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(14.dp), isError = toText.isNotBlank() && parsedCustomTo == null)
                        }
                        if (invalidCustomRange) {
                            Text("Укажите обе корректные даты (дд.мм.гггг).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // KPI Row
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricCard("Доходы", money(income, c), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                MetricCard("Расходы", money(expense, c), MaterialTheme.colorScheme.error, Modifier.weight(1f))
            }
        }

        item { CashFlowSankeyCard(periodTx, c, auto, r, hideBalances) { _, _ -> } }

        // Interactive Donut Chart Card
        if (donutSlices.isNotEmpty()) {
            item {
                val activeSlice = donutSlices.firstOrNull { it.label == selectedSlice }
                VipCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        VipSectionHeader(
                            eyebrow = "Структура трат",
                            title = "Куда уходят деньги",
                            subtitle = "Нажмите на категорию для детализации"
                        )
                        VipDonutChart(
                            slices = donutSlices,
                            centerTitle = activeSlice?.label ?: "Всего трат",
                            centerValue = money(activeSlice?.value ?: expense, c),
                            selectedLabel = selectedSlice,
                            onSelect = { selectedSlice = it }
                        )
                    }
                }
            }
        }

        // Health Score Gauge Card
        item {
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    VipHealthGauge(score = healthScore)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("ИНДЕКС ЗДОРОВЬЯ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                        Text(
                            when {
                                healthScore >= 75 -> "Отличный баланс"
                                healthScore >= 50 -> "Стабильный темп"
                                else -> "Требует внимания"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text("Норма накоплений: %.1f%%".format(savingsRate), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Чистый поток: ${money(income - expense, c)}", style = MaterialTheme.typography.labelMedium, color = if (income >= expense) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 7-Day Cashflow Bar Chart
        item {
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    VipSectionHeader(eyebrow = "Динамика", title = "Поток за 7 дней")
                    Row(Modifier.fillMaxWidth().height(145.dp), horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.Bottom) {
                        days.forEach { (label, inc, exp) ->
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.height(106.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
                                    Box(Modifier.width(8.dp).height((6f + 92f * (inc / maxDay).toFloat()).dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.tertiary))
                                    Box(Modifier.width(8.dp).height((6f + 92f * (exp / maxDay).toFloat()).dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.error))
                                }
                                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("● Доходы", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                        Text("● Расходы", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Top Categories List
        if (cats.isNotEmpty()) {
            item { Text("ТОП КАТЕГОРИЙ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 4.dp)) }
            items(cats.take(8)) { (category, value) ->
                VipCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Text(category, fontWeight = FontWeight.Bold)
                            Text(money(value, c), fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                        }
                        VipAnimatedProgressBar(progress = (value / maxCat).toFloat(), color = MaterialTheme.colorScheme.primary, height = 7.dp)
                        Text("${((value / expense.coerceAtLeast(1.0)) * 100).toInt()}% расходов периода", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }


        // Heatmap + No-Spend Streak (v13.0)
        item {
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    VipSectionHeader(
                        eyebrow = "Активность 6 недель",
                        title = "Тепловая карта трат",
                        subtitle = "Нажмите на день, чтобы увидеть сумму"
                    )
                    VipSpendingHeatmap(transactions = tx, currency = c, auto = auto, rates = r)
                }
            }
        }

        // Latte Effect & Weekend Audit (v13.0)
        item {
            val allPeriodExp = periodTx.filter { !it.income }
            val smallThreshold = conv(500.0, "RUB", c, auto, r)
            val smallPurchases = allPeriodExp.filter { conv(it.amount, it.currency, c, auto, r) <= smallThreshold }
            val smallTotal = smallPurchases.sumOf { conv(it.amount, it.currency, c, auto, r) }

            val weekendExp = allPeriodExp.filter { t ->
                val dow = Calendar.getInstance().apply { timeInMillis = t.timestamp }.get(Calendar.DAY_OF_WEEK)
                dow == Calendar.FRIDAY || dow == Calendar.SATURDAY || dow == Calendar.SUNDAY
            }
            val weekdayExp = allPeriodExp.filter { t ->
                val dow = Calendar.getInstance().apply { timeInMillis = t.timestamp }.get(Calendar.DAY_OF_WEEK)
                dow in Calendar.MONDAY..Calendar.THURSDAY
            }
            val weekendDaysCount = weekendExp.map { SimpleDateFormat("yyyyMMdd", Locale.US).format(java.util.Date(it.timestamp)) }.distinct().size.coerceAtLeast(1)
            val weekdayDaysCount = weekdayExp.map { SimpleDateFormat("yyyyMMdd", Locale.US).format(java.util.Date(it.timestamp)) }.distinct().size.coerceAtLeast(1)
            val weekendAvg = weekendExp.sumOf { conv(it.amount, it.currency, c, auto, r) } / weekendDaysCount.toDouble()
            val weekdayAvg = weekdayExp.sumOf { conv(it.amount, it.currency, c, auto, r) } / weekdayDaysCount.toDouble()

            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    VipSectionHeader(
                        eyebrow = "Поведенческий аудит",
                        title = "Эффект латте и выходные",
                        subtitle = "Мелкие покупки и сравнение дней недели"
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricCard("Мелочи ≤ 500", money(smallTotal, c), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        MetricCard("Покупок", smallPurchases.size.toString(), MaterialTheme.colorScheme.secondary, Modifier.weight(0.7f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricCard("Будни / день", money(weekdayAvg, c), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                        MetricCard("Выходные / день", money(weekendAvg, c), if (weekendAvg > weekdayAvg * 1.2) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    }
                }
            }
        }

        // Personal Inflation (v13.0)
        item {
            val nowMs = System.currentTimeMillis()
            val d30 = nowMs - 30L * 86_400_000L
            val d120 = nowMs - 120L * 86_400_000L
            val recentExp = tx.filter { !it.income && it.operationType != "transfer" && it.timestamp in d30..nowMs }
            val olderExp = tx.filter { !it.income && it.operationType != "transfer" && it.timestamp in d120 until d30 }
            val inflationRows = recentExp.groupBy { it.category }.mapNotNull { (catName, rList) ->
                val oList = olderExp.filter { it.category == catName }
                if (oList.isEmpty()) null else {
                    val rAvg = rList.map { conv(it.amount, it.currency, c, auto, r) }.average()
                    val oAvg = oList.map { conv(it.amount, it.currency, c, auto, r) }.average()
                    if (oAvg <= 0.0) null else Triple(catName, rAvg, (rAvg - oAvg) / oAvg * 100.0)
                }
            }.sortedByDescending { kotlin.math.abs(it.third) }.take(4)

            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    VipSectionHeader(
                        eyebrow = "Динамика среднего чека",
                        title = "Личная инфляция",
                        subtitle = "Последние 30 дней vs предыдущие 3 месяца"
                    )
                    if (inflationRows.isEmpty()) {
                        Text("Накопите историю за 2+ месяца, чтобы видеть рост среднего чека по вашим категориям.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        inflationRows.forEach { (catName, avgNow, deltaPct) ->
                            val col = if (deltaPct > 2.0) MaterialTheme.colorScheme.error else if (deltaPct < -2.0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(catName, fontWeight = FontWeight.Bold)
                                    Text("Средний чек сейчас: ${money(avgNow, c)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    (if (deltaPct >= 0) "+" else "") + "%.1f%%".format(deltaPct),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = col
                                )
                            }
                        }
                    }
                }
            }
        }

        // Smart Signals
        item {
            val repeated = periodTx.filter { !it.income }.groupBy { it.title.trim().lowercase(Locale.getDefault()) }.filter { it.key.isNotBlank() && it.value.size >= 2 }.entries.sortedByDescending { it.value.size }.take(2)
            val daysCount = maxOf(1.0, ((to - from).toDouble() / 86400000.0) + 1.0)
            val forecast30 = expense / daysCount * 30.0
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text("Умные сигналы", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    }
                    if (largestExpense != null) {
                        Text("Крупнейшая трата: ${largestExpense.title} • ${money(conv(largestExpense.amount, largestExpense.currency, c, auto, r), c)}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (repeated.isNotEmpty()) {
                        val r0 = repeated.first()
                        Text("Повторяется: ${r0.value.first().title} (${r0.value.size} раза)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    if (expense > 0) {
                        Text("Прогноз трат на 30 дней: ${money(forecast30, c)}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        if (periodTx.isEmpty()) {
            item {
                PremiumEmptyState(
                    title = if (invalidCustomRange) "Проверьте даты периода" else "Нет операций за период",
                    description = if (invalidCustomRange) "Укажите корректный диапазон дат." else "Добавьте доходы или расходы, чтобы увидеть графики и статистику.",
                    iconVector = Icons.Rounded.DonutLarge
                )
            }
        }
    }

    if (showExportDialog) {
        VipModalDialog(
            title = "Экспорт отчёта",
            subtitle = "Период: $preset • выберите формат выгрузки",
            badge = "VIP REPORT",
            iconVector = Icons.Rounded.PictureAsPdf,
            onDismiss = { showExportDialog = false },
            footer = {
                ObsidianGlassButton("Закрыть", modifier = Modifier.fillMaxWidth()) { showExportDialog = false }
            }
        ) {
            DialogGroup("Доступные форматы") {
                ObsidianGoldButton(
                    text = "Карточка итогов (Wrapped PNG)",
                    icon = Icons.Rounded.AutoAwesome,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    showExportDialog = false
                    ReportExporter.shareWrappedImage(context, preset, c, income, expense, healthScore, savingsRate, cats, periodTx.size)
                }
                ObsidianGlassButton(
                    text = "PDF-выписка за период",
                    icon = Icons.Rounded.PictureAsPdf,
                    accent = ObsidianTokens.Gold,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    showExportDialog = false
                    ReportExporter.sharePdfStatement(context, preset, c, income, expense, healthScore, savingsRate, cats, periodTx)
                }
                ObsidianGlassButton(
                    text = "Текстовая сводка",
                    icon = Icons.Rounded.Share,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    showExportDialog = false
                    val report = buildString {
                        appendLine("VIP Finance — Финансовый отчёт ($preset)")
                        appendLine("Доходы: ${money(income, c)}")
                        appendLine("Расходы: ${money(expense, c)}")
                        appendLine("Чистый поток: ${money(income - expense, c)}")
                        appendLine("Индекс здоровья: $healthScore/100")
                    }
                    context.startActivity(
                        Intent.createChooser(
                            Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, report)
                            },
                            "Отчёт VIP Finance"
                        )
                    )
                }
            }
        }
    }
}
