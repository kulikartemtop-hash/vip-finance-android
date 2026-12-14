package com.example.vipfinance.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.*
import com.example.vipfinance.core.*
import com.example.vipfinance.ui.components.*
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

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
    templates: List<QuickTemplate>,
    pendingPushes: List<PendingPushTx>,
    homeBlocks: List<String>,
    hideBalances: Boolean,
    onToggleHideBalances: () -> Unit,
    onQuickExpense: () -> Unit,
    onQuickIncome: () -> Unit,
    onQuickTransfer: () -> Unit,
    onSmartInputSubmit: (SmartParsedTx) -> Unit,
    onConfirmPush: (PendingPushTx) -> Unit,
    onDismissPush: (PendingPushTx) -> Unit,
    onRunTemplate: (QuickTemplate) -> Unit,
    onAddTemplate: (QuickTemplate) -> Unit,
    onDeleteTemplate: (QuickTemplate) -> Unit,
    onVoiceTransaction: (Transaction) -> Unit,
    onOpenBudgets: () -> Unit,
    onAddAccount: () -> Unit,
    onNavigate: (String) -> Unit,
    pick: (String?) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var showAddTemplateDialog by remember { mutableStateOf(false) }
    var smartInput by remember { mutableStateOf("") }
    val smartParsed = remember(smartInput, accounts, categories, c) { SmartInputParser.parse(smartInput, accounts, categories, c) }

    val visible = accounts.filter { !it.hidden }
    val selectedBalance = selected?.let { n ->
        visible.firstOrNull { it.name == n }?.let { conv(it.balance, it.currency, c, auto, r) }
    } ?: total
    val animatedBalance by animateFloatAsState(
        targetValue = selectedBalance.toFloat(),
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "rollingBalance"
    )

    val net = income - expense
    val spendRate = if (income > 0) (expense / income).coerceIn(0.0, 1.0) else 0.0
    val recentTx = remember(transactions) { transactions.sortedByDescending { it.timestamp }.take(4) }

    val safeToSpendData = remember(total, reminders, debts, transactions, c, auto, r) {
        val cal = Calendar.getInstance()
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val currentDay = cal.get(Calendar.DAY_OF_MONTH)
        val daysLeft = (daysInMonth - currentDay + 1).coerceAtLeast(1)
        val monthEnd = endOfDay(Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, daysInMonth) }).timeInMillis
        val todayStart = startOfDay(cal).timeInMillis

        val upcomingReminders = reminders.filter { !it.done && it.amount > 0.0 }.sumOf { rem ->
            val ts = parseDateEnd(rem.date)
            if (ts != null && ts in todayStart..monthEnd) conv(rem.amount, "RUB", c, auto, r) else 0.0
        }
        val upcomingDebts = debts.filter { it.mine && it.outstanding() > 0.0 }.sumOf { debt ->
            val ts = parseDateEnd(debt.dueDate)
            if (ts != null && ts in todayStart..monthEnd) conv(debt.outstanding(), "RUB", c, auto, r) else 0.0
        }
        val spentToday = transactions
            .filter { !it.income && it.operationType != "transfer" && it.timestamp >= todayStart }
            .sumOf { conv(it.amount, it.currency, c, auto, r) }

        val obligations = upcomingReminders + upcomingDebts
        val freeMoney = (total - obligations).coerceAtLeast(0.0)
        val dailyAllowance = freeMoney / daysLeft.toDouble()
        Triple(dailyAllowance, spentToday, Pair(daysLeft, obligations))
    }

    val displayedTemplates = remember(templates, transactions, accounts, c) {
        if (templates.isNotEmpty()) templates
        else {
            val defaultAcc = accounts.firstOrNull { !it.hidden }?.name ?: accounts.firstOrNull()?.name.orEmpty()
            val frequent = transactions
                .filter { !it.income && it.operationType != "transfer" && it.amount > 0.0 }
                .groupBy { it.title.trim().lowercase(Locale.getDefault()) }
                .values
                .sortedByDescending { it.size }
                .take(4)
                .mapIndexed { idx, group ->
                    val sample = group.first()
                    QuickTemplate(-(idx + 1L), sample.title, sample.amount, sample.category, sample.accountName.ifBlank { defaultAcc }, false, sample.currency)
                }
            if (frequent.isNotEmpty()) frequent
            else listOf(
                QuickTemplate(-101L, "Кофе", 250.0, "Рестораны и кафе", defaultAcc, false, c),
                QuickTemplate(-102L, "Обед", 550.0, "Рестораны и кафе", defaultAcc, false, c),
                QuickTemplate(-103L, "Такси", 350.0, "Транспорт", defaultAcc, false, c)
            )
        }
    }

    fun masked(amount: Double, currencyCode: String) = if (hideBalances) "••••••" else money(amount, currencyCode)
    val themeAccent = MaterialTheme.colorScheme.primary
    val heroSheenTransition = rememberInfiniteTransition(label = "heroSheen")
    val sheenOffset by heroSheenTransition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.8f,
        animationSpec = infiniteRepeatable(tween(4800, delayMillis = 1600, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "sheenOffset"
    )
    val accountsListState = rememberLazyListState()
    val orderedBlocks = remember(homeBlocks) { homeBlocks.ifEmpty { FinanceStore.DEFAULT_HOME_BLOCKS } }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 128.dp)
    ) {
        orderedBlocks.forEachIndexed { blockIdx, blockKey ->
            when (blockKey) {
                "hero" -> item(key = "blk_hero") {
                    VipStaggeredAppear(blockIdx) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(30.dp),
                            elevation = CardDefaults.cardElevation(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1119), contentColor = Color(0xFFF7F4EC)),
                            border = BorderStroke(1.2.dp, Color(0xFFD9B86C).copy(alpha = 0.45f))
                        ) {
                            Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF0E111A), Color(0xFF171C2B), Color(0xFF211D16))))) {
                                Canvas(Modifier.matchParentSize()) {
                                    drawCircle(
                                        brush = Brush.radialGradient(listOf(themeAccent.copy(alpha = 0.24f), Color.Transparent), center = Offset(size.width * 0.92f, size.height * 0.08f), radius = size.width * 0.65f),
                                        center = Offset(size.width * 0.92f, size.height * 0.08f),
                                        radius = size.width * 0.65f
                                    )
                                    val sx = size.width * sheenOffset
                                    drawLine(
                                        brush = Brush.linearGradient(listOf(Color.Transparent, Color(0xFFF3DC9B).copy(alpha = 0.14f), Color.Transparent), start = Offset(sx - 90f, 0f), end = Offset(sx + 90f, size.height)),
                                        start = Offset(sx - 60f, 0f),
                                        end = Offset(sx + 60f, size.height),
                                        strokeWidth = 84f
                                    )
                                }
                                Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                            Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFD9B86C)))
                                            Text("VIP FINANCE  •  PRIVATE", color = Color(0xFFD9B86C), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.6.sp)
                                        }
                                        Surface(
                                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onToggleHideBalances()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            color = Color.White.copy(alpha = 0.09f),
                                            contentColor = Color(0xFFF7F4EC),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                                        ) {
                                            Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                Icon(if (hideBalances) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = null, tint = Color(0xFFD9B86C), modifier = Modifier.size(14.dp))
                                                Text(if (hideBalances) "Скрыто" else "Капитал", color = Color(0xFFF7F4EC), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(if (selected == null) "ОБЩИЙ БАЛАНС" else "СЧЁТ • ${selected.uppercase(Locale.getDefault())}", color = Color(0xFFA9B2C6), style = MaterialTheme.typography.labelSmall, letterSpacing = 1.0.sp)
                                            Text(if (hideBalances) "••••••" else money(animatedBalance.toDouble(), c), color = Color(0xFFFAF7F0), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                                        }
                                        Box(
                                            Modifier.size(50.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFFD9B86C).copy(alpha = 0.16f)).border(1.dp, Color(0xFFD9B86C).copy(alpha = 0.48f), RoundedCornerShape(16.dp)),
                                            contentAlignment = Alignment.Center
                                        ) { Text(sym(c), color = Color(0xFFD9B86C), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.headlineSmall) }
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        HeroKpiPill("Доходы", masked(income, c), Color(0xFF62D4B8), Icons.Rounded.ArrowUpward, Modifier.weight(1f))
                                        HeroKpiPill("Расходы", masked(expense, c), Color(0xFFE56B6F), Icons.Rounded.ArrowDownward, Modifier.weight(1f))
                                        HeroKpiPill("Остаток", masked(net, c), Color(0xFFD9B86C), Icons.Rounded.TrendingUp, Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                "quick_actions" -> item(key = "blk_quick") {
                    VipStaggeredAppear(blockIdx) {
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            CircularQuickAction("Расход", Icons.Rounded.ArrowDownward, MaterialTheme.colorScheme.error) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onQuickExpense() }
                            CircularQuickAction("Доход", Icons.Rounded.ArrowUpward, MaterialTheme.colorScheme.tertiary) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onQuickIncome() }
                            CircularQuickAction("Перевод", Icons.Rounded.SwapHoriz, MaterialTheme.colorScheme.primary) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onQuickTransfer() }
                            CircularQuickAction("Кэшбэк", Icons.Rounded.Percent, MaterialTheme.colorScheme.primary) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onNavigate("Кэшбэк") }
                        }
                    }
                }

                "smart_input" -> item(key = "blk_smart") {
                    VipCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        borderColor = if (smartParsed != null) ObsidianTokens.Gold.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
                    ) {
                        Column(Modifier.fillMaxWidth().animateContentSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = smartInput,
                                    onValueChange = { smartInput = it },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    placeholder = { Text("кофе 250 тинькофф  или  зп 90к", style = MaterialTheme.typography.bodySmall) },
                                    leadingIcon = { Icon(Icons.Rounded.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp)) },
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = {
                                        smartParsed?.let { parsed ->
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onSmartInputSubmit(parsed)
                                            smartInput = ""
                                        }
                                    })
                                )
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(15.dp))
                                        .background(
                                            if (smartParsed != null) Brush.linearGradient(listOf(ObsidianTokens.GoldLight, ObsidianTokens.Gold, ObsidianTokens.GoldDeep))
                                            else Brush.linearGradient(listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant))
                                        )
                                        .clickable(enabled = smartParsed != null) {
                                            smartParsed?.let { parsed ->
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onSmartInputSubmit(parsed)
                                                smartInput = ""
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.ArrowForward, contentDescription = "Записать", tint = if (smartParsed != null) Color(0xFF1A1304) else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                                }
                            }
                            if (smartParsed != null) {
                                val accent = if (smartParsed.income) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                                Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = accent.copy(alpha = 0.12f), border = BorderStroke(1.dp, accent.copy(alpha = 0.32f))) {
                                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("${smartParsed.title} • ${smartParsed.category}" + if (smartParsed.accountName.isNotBlank()) " • ${smartParsed.accountName}" else "", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                                        Text((if (smartParsed.income) "+" else "−") + money(smartParsed.amount, smartParsed.currency), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = accent)
                                    }
                                }
                            }
                        }
                    }
                }

                "push_inbox" -> if (pendingPushes.isNotEmpty()) item(key = "blk_push") {
                    val first = pendingPushes.first()
                    val accent = if (first.income) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                    VipCard(modifier = Modifier.fillMaxWidth(), borderColor = ObsidianTokens.Gold.copy(alpha = 0.50f)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Text("АВТОПИЛОТ • ${first.bankName.uppercase()} (${pendingPushes.size})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                                TextButton(onClick = { onNavigate("Автопилот") }, contentPadding = PaddingValues(0.dp)) { Text("Все →", style = MaterialTheme.typography.labelSmall) }
                            }
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(first.title, fontWeight = FontWeight.Bold)
                                    Text("${first.category} • ${first.accountName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text((if (first.income) "+" else "−") + money(first.amount, first.currency), fontWeight = FontWeight.ExtraBold, color = accent)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onConfirmPush(first) }, modifier = Modifier.weight(1.3f), shape = RoundedCornerShape(12.dp)) { Text("Записать", fontWeight = FontWeight.Bold) }
                                OutlinedButton(onClick = { onDismissPush(first) }, modifier = Modifier.weight(0.7f), shape = RoundedCornerShape(12.dp)) { Text("Скрыть") }
                            }
                        }
                    }
                }

                "safe_to_spend" -> item(key = "blk_safe") {
                    val dailyLimit = safeToSpendData.first
                    val spentToday = safeToSpendData.second
                    val daysLeft = safeToSpendData.third.first
                    val obligations = safeToSpendData.third.second
                    val todayLeft = (dailyLimit - spentToday).coerceAtLeast(0.0)
                    val todayRatio = if (dailyLimit > 0.0) (spentToday / dailyLimit).toFloat().coerceIn(0f, 1f) else if (spentToday > 0.0) 1f else 0f
                    val accent = if (spentToday <= dailyLimit) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                    VipCard(modifier = Modifier.fillMaxWidth(), borderColor = accent.copy(alpha = 0.35f)) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("ЛИМИТ НА СЕГОДНЯ • SAFE TO SPEND", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.0.sp)
                                    Text(masked(todayLeft, c), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = accent)
                                }
                                Surface(shape = RoundedCornerShape(12.dp), color = accent.copy(alpha = 0.14f)) {
                                    Text("$daysLeft дн. до конца", Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = accent)
                                }
                            }
                            VipAnimatedProgressBar(progress = todayRatio, color = accent, height = 8.dp)
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                Text("Потрачено сегодня: ${masked(spentToday, c)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Дневной бюджет: ${masked(dailyLimit, c)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (obligations > 0.0) Text("Учтены обязательные платежи: ${masked(obligations, c)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                "templates" -> item(key = "blk_tpl") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Column {
                                Text("БЫСТРЫЕ ТРАТЫ В 1 КАСАНИЕ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.0.sp)
                                Text("Нажмите — операция запишется сразу", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { showAddTemplateDialog = true }) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(2.dp))
                                Text("Шаблон", fontWeight = FontWeight.Bold)
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(displayedTemplates, key = { it.id }) { tpl ->
                                val catObj = categories.firstOrNull { it.name == tpl.category }
                                val isCustom = tpl.id > 0L
                                Surface(
                                    modifier = Modifier.clip(RoundedCornerShape(18.dp)).clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onRunTemplate(tpl)
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.32f))
                                ) {
                                    Row(Modifier.padding(start = 10.dp, end = if (isCustom) 4.dp else 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        VipIconBadge(icon = catObj?.icon ?: "shopping_cart", colorHex = catObj?.color ?: "#D9B86C", size = 34.dp, cornerRadius = 11.dp)
                                        Column {
                                            Text(tpl.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                                            Text((if (tpl.income) "+" else "−") + money(tpl.amount, tpl.currency), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = if (tpl.income) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error)
                                        }
                                        if (isCustom) {
                                            IconButton(onClick = { onDeleteTemplate(tpl) }, modifier = Modifier.size(26.dp)) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Удалить", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "accounts" -> item(key = "blk_accounts") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        VipSectionHeader(
                            eyebrow = "Кошельки • 3D-карусель",
                            title = "Мои счета",
                            subtitle = "${visible.size} активных счетов",
                            action = {
                                TextButton(onClick = onAddAccount) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Новый", fontWeight = FontWeight.Bold)
                                }
                            }
                        )
                        LazyRow(state = accountsListState, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            itemsIndexed(visible) { idx, a ->
                                val cardAccent = Color(0xFFD9B86C)
                                val isSelected = selected == a.name
                                // 3D perspective tilt based on viewport position
                                val layoutInfo = accountsListState.layoutInfo
                                val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.index == idx }
                                val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
                                val normOffset = if (itemInfo != null && viewportCenter > 0f) {
                                    val itemCenter = itemInfo.offset + itemInfo.size / 2f
                                    ((itemCenter - viewportCenter) / viewportCenter).coerceIn(-1f, 1f)
                                } else 0f
                                val rotY = -normOffset * 11f
                                val cardScale = 1f - abs(normOffset) * 0.045f

                                Card(
                                    modifier = Modifier
                                        .width(226.dp)
                                        .graphicsLayer {
                                            rotationY = rotY
                                            scaleX = cardScale
                                            scaleY = cardScale
                                            cameraDistance = 12f * density
                                        }
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            pick(if (isSelected) null else a.name)
                                        },
                                    shape = RoundedCornerShape(24.dp),
                                    elevation = CardDefaults.cardElevation(6.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFF131722), contentColor = Color(0xFFF7F4EC)),
                                    border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) Color(0xFFD9B86C) else cardAccent.copy(alpha = 0.45f))
                                ) {
                                    Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF131722), Color(0xFF1B2132))))) {
                                        Box(Modifier.fillMaxWidth().height(3.dp).background(Brush.horizontalGradient(listOf(cardAccent, cardAccent.copy(alpha = 0.15f)))))
                                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(cardAccent.copy(alpha = 0.24f)).border(1.dp, cardAccent.copy(alpha = 0.55f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                                                        Icon(vipIconVector(a.icon), contentDescription = null, tint = Color(0xFFF9F6EE), modifier = Modifier.size(21.dp))
                                                    }
                                                    Canvas(Modifier.size(width = 28.dp, height = 20.dp)) {
                                                        drawRoundRect(color = Color(0xFFE8C978).copy(alpha = 0.85f), cornerRadius = CornerRadius(6f, 6f), style = Stroke(width = 2.4f))
                                                        drawLine(Color(0xFFE8C978).copy(alpha = 0.60f), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 1.6f)
                                                        drawLine(Color(0xFFE8C978).copy(alpha = 0.60f), Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), 1.6f)
                                                    }
                                                }
                                                Surface(shape = RoundedCornerShape(9.dp), color = Color.White.copy(alpha = 0.14f), contentColor = Color(0xFFF9F6EE), border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))) {
                                                    Text(a.currency, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
                                                }
                                            }
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(a.name, color = Color(0xFFCDD4E3), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                                Text(masked(conv(a.balance, a.currency, c, auto, r), c), color = Color(0xFFFAF7F0), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                                            }
                                            Text(a.type.uppercase(), color = Color(0xFF838EA3), style = MaterialTheme.typography.labelSmall, letterSpacing = 0.9.sp)
                                        }
                                    }
                                }
                            }
                            item {
                                VipCard(modifier = Modifier.width(156.dp).height(152.dp), shape = RoundedCornerShape(24.dp), containerColor = MaterialTheme.colorScheme.surfaceVariant, borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), onClick = onAddAccount) {
                                    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary) }
                                        Spacer(Modifier.height(10.dp))
                                        Text("Новый счёт", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                        Text("Карта или кэш", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }

                "pulse" -> item(key = "blk_pulse") {
                    VipCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            val expenseRate = if (income > 0) expense / income * 100.0 else 0.0
                            val status = when {
                                income <= 0.0 && expense > 0.0 -> "Расходы превышают доход"
                                expenseRate <= 60.0 -> "Комфортный финансовый темп"
                                expenseRate <= 85.0 -> "Умеренная нагрузка расходов"
                                else -> "Высокая нагрузка расходов"
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Финансовый пульс", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                                    Text(status, style = MaterialTheme.typography.bodySmall, color = if (income > 0.0 && expenseRate <= 60.0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                                }
                                Text(masked(net, c), fontWeight = FontWeight.ExtraBold, color = if (net >= 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error)
                            }
                            val pulseProgress = if (income <= 0.0 && expense > 0.0) 1f else spendRate.toFloat()
                            VipAnimatedProgressBar(progress = pulseProgress, color = if (income > 0.0 && spendRate <= 0.75) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error, height = 9.dp)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MetricCard("Расходы", "%.0f%%".format(expenseRate), if (income > 0.0 && expenseRate <= 60.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, Modifier.weight(1f))
                                MetricCard("Цели", goals.count { it.saved < it.target }.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                                MetricCard("Долги", debts.count { it.paid < it.amount }.toString(), MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                            }
                        }
                    }
                }

                "recent" -> if (recentTx.isNotEmpty()) item(key = "blk_recent") {
                    VipCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text("Последние операции", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                    Text("Свежая активность по счетам", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = { onNavigate("Операции") }) {
                                    Text("Все", fontWeight = FontWeight.Bold)
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                            recentTx.forEachIndexed { idx, t ->
                                val isTransfer = t.operationType == "transfer"
                                val catObj = categories.firstOrNull { it.name == t.category }
                                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    VipIconBadge(icon = if (isTransfer) "credit_card" else (catObj?.icon ?: "category"), colorHex = "#D9B86C", size = 42.dp, cornerRadius = 13.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(t.title, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                        Text(if (isTransfer) "${t.accountName} → ${t.toAccountName}" else "${t.category} • ${t.accountName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    }
                                    Text((if (isTransfer) "⇄ " else if (t.income) "+ " else "− ") + masked(conv(t.amount, t.currency, c, auto, r), c), fontWeight = FontWeight.ExtraBold, color = if (isTransfer) MaterialTheme.colorScheme.primary else if (t.income) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error)
                                }
                                if (idx < recentTx.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
                            }
                        }
                    }
                }

                "budgets" -> item(key = "blk_budgets") {
                    VipCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Бюджеты", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                                    Text(if (budgets.isEmpty()) "Контроль лимитов расходов" else "${budgets.size} активных лимитов", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = onOpenBudgets) {
                                    Text("Все", fontWeight = FontWeight.Bold)
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (budgets.isEmpty()) {
                                Text("Установите лимит по категориям, чтобы видеть остаток в реальном времени.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                OutlinedButton(onClick = onOpenBudgets, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text("Создать бюджет") }
                            } else {
                                budgets.take(3).forEach { budget ->
                                    val spent = budgetSpent(budget, transactions, auto, r)
                                    val spentInDisplay = conv(spent, budget.currency, c, auto, r)
                                    val remaining = budget.limit - spent
                                    val ratio = if (budget.limit > 0.0) (spent / budget.limit).coerceAtLeast(0.0) else 0.0
                                    val statusColor = when {
                                        ratio >= 1.0 -> MaterialTheme.colorScheme.error
                                        ratio >= 0.8 -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.tertiary
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(budget.name, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1)
                                            Text("${(ratio * 100).toInt()}%", color = statusColor, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        }
                                        VipAnimatedProgressBar(progress = ratio.toFloat(), color = statusColor, height = 7.dp)
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Потрачено ${masked(spentInDisplay, c)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(if (remaining >= 0.0) "Остаток ${masked(conv(remaining, budget.currency, c, auto, r), c)}" else "Превышение ${masked(conv(-remaining, budget.currency, c, auto, r), c)}", style = MaterialTheme.typography.labelSmall, color = if (remaining < 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "voice" -> item(key = "blk_voice") { VoiceInputCard(accounts, categories, onVoiceTransaction) }
            }
        }
    }

    if (showAddTemplateDialog) {
        var title by remember { mutableStateOf("") }
        var amountText by remember { mutableStateOf("") }
        var acc by remember { mutableStateOf(accounts.firstOrNull { !it.hidden }?.name ?: accounts.firstOrNull()?.name.orEmpty()) }
        var cat by remember { mutableStateOf(categories.firstOrNull { it.kind == "expense" }?.name ?: "Продукты") }
        val amount = amountText.replace(',', '.').toDoubleOrNull() ?: 0.0
        val accCurrency = accounts.firstOrNull { it.name == acc }?.currency ?: c

        VipModalDialog(
            title = "Новый быстрый шаблон",
            subtitle = "Запись частой траты в одно касание",
            iconVector = Icons.Rounded.Bolt,
            onDismiss = { showAddTemplateDialog = false },
            footer = {
                ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f)) { showAddTemplateDialog = false }
                ObsidianGoldButton(
                    text = "Создать",
                    icon = Icons.Rounded.Check,
                    enabled = title.isNotBlank() && amount > 0.0 && acc.isNotBlank(),
                    modifier = Modifier.weight(1.4f)
                ) {
                    onAddTemplate(QuickTemplate(title = title.trim(), amount = amount, category = cat, accountName = acc, income = false, currency = accCurrency))
                    showAddTemplateDialog = false
                }
            }
        ) {
            DialogGroup("Параметры шаблона") {
                DialogField("Название", "Например: Кофе, Проезд, Обед", title, { title = it })
                DialogField("Сумма ($accCurrency)", "", amountText, { amountText = it })
            }
            DialogGroup("Счёт списания") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(accounts) { a -> ObsidianChip(a.name, selected = acc == a.name, icon = vipIconVector(a.icon), onClick = { acc = a.name }) }
                }
            }
            DialogGroup("Категория") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories.filter { it.kind == "expense" }) { z -> ObsidianChip(z.name, selected = cat == z.name, icon = vipIconVector(z.icon), onClick = { cat = z.name }) }
                }
            }
        }
    }
}

@Composable
private fun HeroKpiPill(label: String, value: String, accent: Color, icon: ImageVector, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(16.dp), color = Color.White.copy(alpha = 0.06f), contentColor = Color(0xFFF7F4EC), border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)), modifier = modifier) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
                Text(label, color = Color(0xFFB8C0D2), style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
            Text(value, color = Color(0xFFFAF7F0), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        }
    }
}

@Composable
private fun CircularQuickAction(label: String, icon: ImageVector, accent: Color, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 4.dp)) {
        Box(modifier = Modifier.size(58.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface).border(1.2.dp, accent.copy(alpha = 0.55f), CircleShape), contentAlignment = Alignment.Center) {
            Box(modifier = Modifier.size(46.dp).clip(CircleShape).background(accent.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(24.dp))
            }
        }
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
    }
}
