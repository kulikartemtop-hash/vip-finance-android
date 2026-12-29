package com.example.vipfinance.ui.screens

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.*
import com.example.vipfinance.ui.components.*
import java.util.Calendar
import kotlin.math.roundToInt

@Composable
internal fun EnvelopesScreen(
    config: EnvelopeConfig,
    transactions: List<Transaction>,
    currency: String,
    auto: Boolean,
    rates: Map<String, Double>,
    onSaveConfig: (EnvelopeConfig) -> Unit
) {
    var needsPct by remember(config) { mutableIntStateOf(config.needsPct) }
    var wantsPct by remember(config) { mutableIntStateOf(config.wantsPct) }
    val savingsPct = (100 - needsPct - wantsPct).coerceAtLeast(5)

    val monthStart = remember {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val monthTx = remember(transactions, monthStart) {
        transactions.filter { it.operationType != "transfer" && it.timestamp >= monthStart }
    }
    val monthIncome = remember(monthTx, currency, auto, rates) {
        monthTx.filter { it.income }.sumOf { conv(it.amount, it.currency, currency, auto, rates) }
    }
    val monthExpenses = remember(monthTx) { monthTx.filter { !it.income } }
    val needsSpent = remember(monthExpenses, config, currency, auto, rates) {
        monthExpenses.filter { it.category in config.needsCategories }.sumOf { conv(it.amount, it.currency, currency, auto, rates) }
    }
    val wantsSpent = remember(monthExpenses, config, currency, auto, rates) {
        monthExpenses.filter { it.category !in config.needsCategories && it.category != "Цели" }.sumOf { conv(it.amount, it.currency, currency, auto, rates) }
    }
    val savingsActual = (monthIncome - needsSpent - wantsSpent).coerceAtLeast(0.0)

    val needsBudget = monthIncome * needsPct / 100.0
    val wantsBudget = monthIncome * wantsPct / 100.0
    val savingsTarget = monthIncome * savingsPct / 100.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 128.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = ObsidianTokens.ShellMid, contentColor = ObsidianTokens.WarmWhite),
                border = BorderStroke(1.2.dp, ObsidianTokens.Gold.copy(alpha = 0.45f))
            ) {
                Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(ObsidianTokens.ShellTop, ObsidianTokens.ShellMid, ObsidianTokens.ShellBottom))).padding(20.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("КОНВЕРТЫ • ПРАВИЛО $needsPct / $wantsPct / $savingsPct", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Gold, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                        Text(money(monthIncome, currency), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold, color = ObsidianTokens.WarmWhite)
                        Text("Доход текущего месяца, распределённый по 3 конвертам", style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.MutedBeige)
                    }
                }
            }
        }

        item {
            EnvelopeCard(
                title = "Обязательные ($needsPct%)",
                subtitle = "Продукты, жильё, транспорт, связь, здоровье",
                spent = needsSpent,
                limit = needsBudget,
                currency = currency,
                isSavings = false
            )
        }
        item {
            EnvelopeCard(
                title = "Жизнь и желания ($wantsPct%)",
                subtitle = "Кафе, развлечения, покупки, подписки",
                spent = wantsSpent,
                limit = wantsBudget,
                currency = currency,
                isSavings = false
            )
        }
        item {
            EnvelopeCard(
                title = "Накопления и цели ($savingsPct%)",
                subtitle = "Остаток капитала и отложенные средства",
                spent = savingsActual,
                limit = savingsTarget,
                currency = currency,
                isSavings = true
            )
        }

        item {
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Настроить пропорции конвертов", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                    Text("Обязательные: $needsPct%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Slider(
                        value = needsPct.toFloat(),
                        onValueChange = { v ->
                            val nv = v.roundToInt().coerceIn(20, 75)
                            needsPct = nv
                            if (needsPct + wantsPct > 95) wantsPct = 95 - needsPct
                        },
                        valueRange = 20f..75f
                    )
                    Text("Жизнь и желания: $wantsPct%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Slider(
                        value = wantsPct.toFloat(),
                        onValueChange = { v ->
                            val maxW = (95 - needsPct).coerceAtLeast(10)
                            wantsPct = v.roundToInt().coerceIn(10, maxW)
                        },
                        valueRange = 10f..(95 - needsPct).coerceAtLeast(10).toFloat()
                    )
                    Text("Накопления (остаток): $savingsPct%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { needsPct = 50; wantsPct = 30; onSaveConfig(config.copy(needsPct = 50, wantsPct = 30, savingsPct = 20)) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text("50/30/20") }
                        Button(
                            onClick = { onSaveConfig(config.copy(needsPct = needsPct, wantsPct = wantsPct, savingsPct = savingsPct)) },
                            modifier = Modifier.weight(1.3f),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text("Сохранить", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}

@Composable
private fun EnvelopeCard(
    title: String,
    subtitle: String,
    spent: Double,
    limit: Double,
    currency: String,
    isSavings: Boolean
) {
    val ratio = if (limit > 0.0) (spent / limit).toFloat().coerceAtLeast(0f) else 0f
    val color = when {
        isSavings -> if (ratio >= 1f) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
        ratio >= 1f -> MaterialTheme.colorScheme.error
        ratio >= 0.8f -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.tertiary
    }
    VipCard(modifier = Modifier.fillMaxWidth(), borderColor = color.copy(alpha = 0.30f)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("${(ratio * 100).toInt()}%", fontWeight = FontWeight.ExtraBold, color = color, style = MaterialTheme.typography.titleMedium)
            }
            VipAnimatedProgressBar(progress = ratio, color = color, height = 8.dp)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text((if (isSavings) "Отложено: " else "Потрачено: ") + money(spent, currency), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                Text("План: ${money(limit, currency)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun ProjectsScreen(
    projects: List<FinanceProject>,
    transactions: List<Transaction>,
    currency: String,
    auto: Boolean,
    rates: Map<String, Double>,
    onAddProject: (FinanceProject) -> Unit,
    onDeleteProject: (FinanceProject) -> Unit,
    onAddExpenseToProject: (FinanceProject) -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 128.dp)
    ) {
        item {
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    VipSectionHeader(
                        eyebrow = "Поездки и события",
                        title = "Проекты",
                        subtitle = "Отдельный бюджет для отпуска, ремонта или ТО авто",
                        action = {
                            Button(onClick = { showCreate = true }, shape = RoundedCornerShape(14.dp)) {
                                Text("+ Проект", fontWeight = FontWeight.Bold)
                            }
                        }
                    )
                }
            }
        }

        if (projects.isEmpty()) {
            item {
                PremiumEmptyState(
                    title = "Проектов пока нет",
                    description = "Создайте проект (например «Отпуск» с тегом Отпуск) — все траты с этим тегом соберутся в отдельный отчёт.",
                    actionLabel = "Создать проект",
                    onAction = { showCreate = true },
                    iconVector = Icons.Rounded.FlightTakeoff
                )
            }
        } else {
            items(projects, key = { it.id }) { proj ->
                val projTx = transactions.filter { t ->
                    !t.income && t.operationType != "transfer" &&
                        t.tags.split(",").map { it.trim() }.any { it.equals(proj.tag, ignoreCase = true) }
                }
                val spent = projTx.sumOf { conv(it.amount, it.currency, proj.currency, auto, rates) }
                val ratio = if (proj.budget > 0.0) (spent / proj.budget).toFloat() else 0f
                val accent = if (ratio >= 1f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary

                VipCard(modifier = Modifier.fillMaxWidth(), borderColor = accent.copy(alpha = 0.35f)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Text(proj.name, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge)
                                Text("Тег: #${proj.tag} • ${projTx.size} операций", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Text("${(ratio * 100).toInt()}%", fontWeight = FontWeight.ExtraBold, color = accent, style = MaterialTheme.typography.titleMedium)
                        }
                        VipAnimatedProgressBar(progress = ratio, color = accent, height = 8.dp)
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Text("Потрачено: ${money(spent, proj.currency)}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                            Text("Бюджет: ${money(proj.budget, proj.currency)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = { onAddExpenseToProject(proj) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp)
                            ) { Text("+ Трата в проект", fontWeight = FontWeight.Bold) }
                            IconButton(onClick = { onDeleteProject(proj) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        var tag by remember { mutableStateOf("") }
        var budgetText by remember { mutableStateOf("") }
        val budget = budgetText.replace(',', '.').toDoubleOrNull() ?: 0.0

        VipModalDialog(
            title = "Новый проект",
            subtitle = "Поездка, ремонт или крупное событие",
            badge = "ПРОЕКТ",
            iconVector = Icons.Rounded.FlightTakeoff,
            onDismiss = { showCreate = false },
            footer = {
                ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f)) { showCreate = false }
                ObsidianGoldButton(
                    text = "Создать",
                    icon = Icons.Rounded.Check,
                    enabled = name.isNotBlank() && budget > 0.0,
                    modifier = Modifier.weight(1.4f)
                ) {
                    val finalTag = tag.trim().ifBlank { name.trim() }
                    onAddProject(FinanceProject(name = name.trim(), budget = budget, currency = currency, tag = finalTag))
                    showCreate = false
                }
            }
        ) {
            DialogGroup("Параметры проекта") {
                DialogField("Название", "Например: Отпуск в Сочи, Ремонт авто", name, { name = it; if (tag.isBlank()) tag = it.split(" ").firstOrNull().orEmpty() })
                DialogField("Тег для автосбора", "Операции с этим тегом попадут в проект", tag, { tag = it })
                DialogField("Бюджет ($currency)", "", budgetText, { budgetText = it })
            }
        }
    }
}
