package com.example.vipfinance.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.*
import com.example.vipfinance.core.*
import com.example.vipfinance.ui.components.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun Home(
    total: Double,
    c: String,
    accounts: List<Account>,
    auto: Boolean,
    r: Map<String, Double>,
    selected: String?,
    income: Double,
    expense: Double,
    goals: List<Goal>,
    debts: List<Debt>,
    reminders: List<Reminder>,
    categories: List<Category>,
    budgets: List<Budget>,
    transactions: List<Transaction>,
    hideBalances: Boolean,
    onToggleHideBalances: () -> Unit,
    onVoiceTransaction: (Transaction) -> Unit,
    onOpenBudgets: () -> Unit,
    onAddAccount: () -> Unit,
    onNavigate: (String) -> Unit,
    pick: (String?) -> Unit
) {
    val visible = accounts.filter { !it.hidden }
    val selectedBalance = selected?.let { n ->
        visible.firstOrNull { it.name == n }?.let { conv(it.balance, it.currency, c, auto, r) }
    } ?: total
    val net = income - expense
    val spendRate = if (income > 0) (expense / income).coerceIn(0.0, 1.0) else 0.0
    val recentTx = remember(transactions) {
        transactions.sortedByDescending { it.timestamp }.take(4)
    }
    fun masked(amount: Double, currencyCode: String) = if (hideBalances) "••••••" else money(amount, currencyCode)

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        // 1. LUXURY HERO CARD
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(30.dp),
                elevation = CardDefaults.cardElevation(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                    MaterialTheme.colorScheme.secondary
                                )
                            )
                        )
                ) {
                    Canvas(Modifier.matchParentSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color.White.copy(alpha = 0.20f), Color.Transparent),
                                center = Offset(size.width * 0.92f, size.height * 0.10f),
                                radius = size.width * 0.55f
                            ),
                            center = Offset(size.width * 0.92f, size.height * 0.10f),
                            radius = size.width * 0.55f
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color.Black.copy(alpha = 0.16f), Color.Transparent),
                                center = Offset(size.width * 0.10f, size.height * 0.95f),
                                radius = size.width * 0.65f
                            ),
                            center = Offset(size.width * 0.10f, size.height * 0.95f),
                            radius = size.width * 0.65f
                        )
                    }
                    Column(
                        Modifier.fillMaxWidth().padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(Color.White))
                                Text(
                                    "VIP FINANCE  •  PRIVATE",
                                    color = Color.White.copy(alpha = 0.88f),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.4.sp
                                )
                            }
                            Surface(
                                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onToggleHideBalances),
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
                            ) {
                                Text(
                                    if (hideBalances) "🙈 Скрыто" else "👁 Баланс",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    if (selected == null) "ОБЩИЙ КАПИТАЛ" else "СЧЁТ • ${selected.uppercase(Locale.getDefault())}",
                                    color = Color.White.copy(alpha = 0.78f),
                                    style = MaterialTheme.typography.labelMedium,
                                    letterSpacing = 0.8.sp
                                )
                                AnimatedContent(
                                    targetState = masked(selectedBalance, c),
                                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                                    label = "heroBalance"
                                ) { formatted ->
                                    Text(
                                        formatted,
                                        color = Color.White,
                                        style = MaterialTheme.typography.displaySmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1
                                    )
                                }
                            }
                            Box(
                                Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color.White.copy(alpha = 0.18f))
                                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(18.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(sym(c), color = Color.White, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.headlineSmall)
                            }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HeroKpiPill("↑ ДОХОДЫ", masked(income, c), Modifier.weight(1f))
                            HeroKpiPill("↓ РАСХОДЫ", masked(expense, c), Modifier.weight(1f))
                            HeroKpiPill("↗ ОСТАТОК", masked(net, c), Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 2. QUICK ACCESS GRID
        item {
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    VipSectionHeader(
                        eyebrow = SimpleDateFormat("LLLL yyyy", Locale.getDefault()).format(Date()),
                        title = "Быстрый доступ",
                        subtitle = "Основные разделы в одно касание"
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickAccessTile("↔", "Операции", "История и фильтры", MaterialTheme.colorScheme.primary, Modifier.weight(1f)) { onNavigate("Операции") }
                        QuickAccessTile("◈", "Категории", "Статистика и теги", MaterialTheme.colorScheme.secondary, Modifier.weight(1f)) { onNavigate("Категории") }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickAccessTile("📈", "Аналитика", "Графики и итоги", MaterialTheme.colorScheme.tertiary, Modifier.weight(1f)) { onNavigate("Аналитика") }
                        QuickAccessTile("🎯", "Цели", "Прогресс накоплений", MaterialTheme.colorScheme.primary, Modifier.weight(1f)) { onNavigate("Цели") }
                    }
                }
            }
        }

        // 3. ACCOUNTS CAROUSEL
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                VipSectionHeader(
                    eyebrow = "Кошельки",
                    title = "Мои счета",
                    subtitle = "${visible.size} активных счетов",
                    action = {
                        FilledTonalButton(onClick = onAddAccount, shape = RoundedCornerShape(14.dp)) {
                            Text("+ Счёт", fontWeight = FontWeight.Bold)
                        }
                    }
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { FilterChip(selected == null, { pick(null) }, label = { Text("Все счета") }) }
                    items(visible) { a -> FilterChip(selected == a.name, { pick(a.name) }, label = { Text(a.name) }) }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(visible) { a ->
                        val cardColor = uiColor(a.iconColor)
                        Card(
                            modifier = Modifier
                                .width(220.dp)
                                .clickable { pick(if (selected == a.name) null else a.name) },
                            shape = RoundedCornerShape(24.dp),
                            elevation = CardDefaults.cardElevation(6.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                            border = if (selected == a.name) BorderStroke(2.dp, Color.White) else BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .background(Brush.linearGradient(listOf(cardColor, cardColor.copy(alpha = 0.72f))))
                                    .padding(16.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(Color.White.copy(alpha = 0.20f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(iconText(a.icon), fontSize = 18.sp)
                                        }
                                        Surface(shape = RoundedCornerShape(10.dp), color = Color.White.copy(alpha = 0.18f)) {
                                            Text(a.currency, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Text(a.name, color = Color.White.copy(alpha = 0.88f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text(masked(conv(a.balance, a.currency, c, auto, r), c), color = Color.White, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                                    Text(a.type, color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    item {
                        VipCard(
                            modifier = Modifier.width(170.dp).height(158.dp),
                            shape = RoundedCornerShape(24.dp),
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                            onClick = onAddAccount
                        ) {
                            Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                                    Text("+", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.height(10.dp))
                                Text("Новый счёт", fontWeight = FontWeight.Bold)
                                Text("Карта или кэш", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // 4. FINANCIAL FLOW + SMART SUMMARY
        item {
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val expenseRate = if (income > 0) expense / income * 100.0 else 0.0
                    val status = when {
                        income <= 0.0 && expense > 0.0 -> "Расходы выше доступного дохода"
                        expenseRate <= 60.0 -> "Финансовый темп комфортный"
                        expenseRate <= 85.0 -> "Держите расходы под контролем"
                        else -> "Высокая нагрузка расходов"
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Финансовый поток", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                            Text(status, style = MaterialTheme.typography.bodySmall, color = if (expenseRate <= 60.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                        }
                        Text(masked(net, c), fontWeight = FontWeight.ExtraBold, color = if (net >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                    }
                    VipAnimatedProgressBar(
                        progress = spendRate.toFloat(),
                        color = if (spendRate <= 0.75) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        height = 10.dp
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Потрачено ${(spendRate * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Свободно ${((1 - spendRate) * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricCard("Нагрузка", "%.0f%%".format(expenseRate), if (expenseRate <= 60.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, Modifier.weight(1f))
                        MetricCard("Цели", goals.count { it.saved < it.target }.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        MetricCard("Долги", debts.count { it.paid < it.amount }.toString(), MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                    }
                    val next = reminders.filter { !it.done }.sortedBy { it.date }.firstOrNull()
                    if (next != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        ) {
                            Text(
                                "⏰ Ближайшее напоминание: ${next.title} • ${next.date}",
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        // 5. RECENT ACTIVITY BLOCK (NEW)
        if (recentTx.isNotEmpty()) {
            item {
                VipCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("Последние операции", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                Text("Свежая активность по счетам", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { onNavigate("Операции") }) { Text("Все →", fontWeight = FontWeight.Bold) }
                        }
                        recentTx.forEachIndexed { idx, t ->
                            val isTransfer = t.operationType == "transfer"
                            val catObj = categories.firstOrNull { it.name == t.category }
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                VipIconBadge(
                                    icon = if (isTransfer) "credit_card" else (catObj?.icon ?: "category"),
                                    colorHex = if (isTransfer) "#2979FF" else (catObj?.color ?: "#D4AF37"),
                                    size = 40.dp,
                                    cornerRadius = 13.dp
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(t.title, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text(
                                        if (isTransfer) "${t.accountName} → ${t.toAccountName}" else "${t.category} • ${t.accountName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    (if (isTransfer) "⇄ " else if (t.income) "+ " else "− ") + masked(conv(t.amount, t.currency, c, auto, r), c),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isTransfer) MaterialTheme.colorScheme.secondary else if (t.income) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                )
                            }
                            if (idx < recentTx.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.08f))
                            }
                        }
                    }
                }
            }
        }

        // 6. BUDGETS BLOCK
        item {
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Бюджеты", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                            Text(if (budgets.isEmpty()) "Контроль лимитов расходов" else "${budgets.size} активных лимитов", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = onOpenBudgets) { Text("Все →", fontWeight = FontWeight.Bold) }
                    }
                    if (budgets.isEmpty()) {
                        Text("Создайте лимит для любой категории, чтобы контролировать расходы в реальном времени.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedButton(onClick = onOpenBudgets, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text("Создать бюджет") }
                    } else {
                        budgets.take(3).forEach { budget ->
                            val spent = budgetSpent(budget, transactions, auto, r)
                            val spentInDisplay = conv(spent, budget.currency, c, auto, r)
                            val remaining = budget.limit - spent
                            val ratio = if (budget.limit > 0.0) (spent / budget.limit).coerceAtLeast(0.0) else 0.0
                            val statusColor = when {
                                ratio >= 1.0 -> MaterialTheme.colorScheme.error
                                ratio >= 0.8 -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.primary
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(budget.name, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text("${(ratio * 100).toInt()}%", color = statusColor, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                }
                                VipAnimatedProgressBar(progress = ratio.toFloat(), color = statusColor, height = 7.dp)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Потрачено ${masked(spentInDisplay, c)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        if (remaining >= 0.0) "Остаток ${masked(conv(remaining, budget.currency, c, auto, r), c)}"
                                        else "Превышение ${masked(conv(-remaining, budget.currency, c, auto, r), c)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (remaining < 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7. VOICE INPUT
        item { VoiceInputCard(accounts, categories, onVoiceTransaction) }
    }
}

@Composable
private fun HeroKpiPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
        modifier = modifier
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, color = Color.White.copy(alpha = 0.76f), style = MaterialTheme.typography.labelSmall, maxLines = 1)
            Text(value, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
        }
    }
}

@Composable
private fun QuickAccessTile(
    icon: String,
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    VipCard(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        containerColor = accent.copy(alpha = 0.10f),
        borderColor = accent.copy(alpha = 0.24f),
        elevation = 0.dp,
        onClick = onClick
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Text(icon, fontSize = 18.sp, color = accent, fontWeight = FontWeight.Bold)
            }
            Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}
