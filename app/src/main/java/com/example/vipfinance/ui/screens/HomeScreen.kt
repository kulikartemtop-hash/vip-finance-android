package com.example.vipfinance.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.*
import com.example.vipfinance.core.*
import com.example.vipfinance.ui.components.*
import com.example.vipfinance.ui.theme.LocalVipFinish
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs

/**
 * Only the untouched default layout is reprioritized; explicit customer ordering/visibility is
 * never rewritten. "money_flow" is a presentation-only companion to the hero, not a stored key.
 */
internal fun homeDisplayBlocks(configured: List<String>): List<String> {
    val blocks = configured.ifEmpty { FinanceStore.DEFAULT_HOME_BLOCKS }
    val distinct = blocks.distinct()
    val shown = if ("hero" in distinct || "pulse" in distinct) distinct.filterNot { it == "safe_to_spend" } else distinct
    if (blocks == FinanceStore.DEFAULT_HOME_BLOCKS) {
        val preferred = listOf("hero", "quick_actions", "accounts", "push_inbox", "money_flow", "pulse", "recent", "budgets")
        return preferred + shown.filterNot { it in preferred }
    }
    return shown.flatMap { key -> if (key == "hero") listOf(key, "money_flow") else listOf(key) }
}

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
    subscriptions: List<Subscription>,
    categories: List<Category>,
    budgets: List<Budget>,
    transactions: List<Transaction>,
    templates: List<QuickTemplate>,
    bankReviewCount: Int,
    homeBlocks: List<String>,
    chartMode: HomeChartMode,
    onChartModeChange: (HomeChartMode) -> Unit,
    hideBalances: Boolean,
    onDrilldown: (String, Set<Long>) -> Unit = { _, _ -> },
    onToggleHideBalances: () -> Unit,
    onQuickExpense: () -> Unit,
    onQuickIncome: () -> Unit,
    onQuickTransfer: () -> Unit,
    onSmartInputSubmit: (SmartParsedTx) -> Unit,
    onOpenBankReview: () -> Unit,
    onRunTemplate: (QuickTemplate) -> Unit,
    onAddTemplate: (QuickTemplate) -> Unit,
    onDeleteTemplate: (QuickTemplate) -> Unit,
    onVoiceTransaction: (Transaction) -> Unit,
    onOpenBudgets: () -> Unit,
    onAddAccount: () -> Unit,
    onManageAccount: (Account) -> Unit = {},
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
    val recentTx = remember(transactions) { transactions.sortedByDescending { it.timestamp }.take(4) }
    var pulseNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) { delay(60_000); pulseNow = System.currentTimeMillis() }
    }
    val financialPulse = remember(accounts, transactions, budgets, reminders, debts, subscriptions, c, auto, r, pulseNow) {
        calculateFinancialPulse(accounts, transactions, budgets, reminders, debts, subscriptions, c, auto, r, pulseNow)
    }

    val chartNow = System.currentTimeMillis()
    val chartTransactions = remember(transactions, accounts, pulseNow) { factualAnalyticsTransactions(transactions, accounts, chartNow) }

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
    val finish = LocalVipFinish.current
    val accountsListState = rememberLazyListState()
    val orderedBlocks = remember(homeBlocks) { homeDisplayBlocks(homeBlocks) }
    val heroVisible = "hero" in orderedBlocks

    // Retain list position and selected-account state while rebuilding one masked subtree.
    // Avoid incremental child removal in the real-device Compose gap-buffer recomposer.
    val homeListState = rememberLazyListState()
    Box(Modifier.fillMaxSize()) {
        key(hideBalances) {
    LazyColumn(
        state = homeListState,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 128.dp)
    ) {
        orderedBlocks.forEachIndexed { blockIdx, blockKey ->
            when (blockKey) {
                "hero" -> item(key = "blk_hero") {
                    PremiumHomeHero(
                        balance = selectedBalance, currency = c, selected = selected,
                        hidden = hideBalances, transactions = transactions, auto = auto, rates = r,
                        chartMode = chartMode, onChartModeChange = onChartModeChange,
                        toggle = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onToggleHideBalances() },
                        pulse = financialPulse, includeFlow = false
                    )
                }

                "money_flow" -> item(key = "blk_money_flow") {
                    PremiumHomeMoneyFlow(c, selected, hideBalances, chartTransactions, auto, r, chartMode, onChartModeChange, onDrilldown, chartNow)
                }

                "quick_actions" -> item(key = "blk_quick") {
                    VipStaggeredAppear(blockIdx) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            CircularQuickAction("Расход", Icons.Rounded.ArrowDownward, MaterialTheme.colorScheme.error, Modifier.weight(1f)) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onQuickExpense() }
                            CircularQuickAction("Доход", Icons.Rounded.ArrowUpward, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f)) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onQuickIncome() }
                            CircularQuickAction("Перевод", Icons.Rounded.SwapHoriz, MaterialTheme.colorScheme.primary, Modifier.weight(1f)) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onQuickTransfer() }
                            CircularQuickAction("Кэшбэк", Icons.Rounded.Percent, MaterialTheme.colorScheme.primary, Modifier.weight(1f)) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onNavigate("Кэшбэк") }
                        }
                    }
                }

                "smart_input" -> item(key = "blk_smart") {
                    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface) {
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
                                            if (smartParsed != null) Brush.linearGradient(finish.buttonStops)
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
                                    Icon(Icons.Rounded.ArrowForward, contentDescription = "Записать", tint = if (smartParsed != null) finish.buttonText else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                                }
                            }
                            if (smartParsed != null) {
                                val accent = if (smartParsed.income) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                                Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = accent.copy(alpha = 0.12f)) {
                                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("${smartParsed.title} • ${smartParsed.category}" + if (smartParsed.accountName.isNotBlank()) " • ${smartParsed.accountName}" else "", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                                        Text((if (smartParsed.income) "+" else "−") + masked(smartParsed.amount, smartParsed.currency), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = accent)
                                    }
                                }
                            }
                        }
                    }
                }

                "push_inbox" -> if (bankReviewCount > 0) item(key = "blk_push") {
                    VipCard(modifier = Modifier.fillMaxWidth(), borderColor = ObsidianTokens.Gold.copy(alpha = 0.50f)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("БАНКОВСКАЯ СВЕРКА", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                            Text("На проверку: $bankReviewCount", fontWeight = FontWeight.Bold)
                            Text("Операции и остатки меняются только после вашего подтверждения.", style = MaterialTheme.typography.bodySmall)
                            Button(onClick = onOpenBankReview, enabled = !hideBalances, modifier = Modifier.fillMaxWidth()) { Text("Проверить") }
                        }
                    }
                }

                "safe_to_spend" -> item(key = "blk_safe") {
                    VipCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("ЛИМИТ НА СЕГОДНЯ", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text(financialPulse.availableToday?.let { masked(it, c) } ?: "—", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                            Text("Ориентир с учётом предстоящих платежей", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ) {
                                    Row(Modifier.padding(start = 10.dp, end = if (isCustom) 4.dp else 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        VipIconBadge(icon = catObj?.icon ?: "shopping_cart", colorHex = catObj?.color ?: "#D9B86C", size = 34.dp, cornerRadius = 11.dp)
                                        Column {
                                            Text(tpl.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                                            Text((if (tpl.income) "+" else "−") + masked(tpl.amount, tpl.currency), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = if (tpl.income) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error)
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
                    val tilt = rememberCardTilt(!hideBalances && visible.any { it.type == "Карта" })
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        VipSectionHeader(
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
                                val cardAccent = finish.accent
                                val isSelected = selected == a.name
                                val tapAccount by rememberUpdatedState {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    pick(if (isSelected) null else a.name)
                                }
                                val holdAccount by rememberUpdatedState {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onManageAccount(a)
                                }
                                Card(
                                    modifier = Modifier
                                        .width(204.dp)
                                        .walletPerspective(accountsListState, idx, isSelected)
                                        .semantics(mergeDescendants = true) {
                                            contentDescription = "Счёт ${a.name}"
                                            role = Role.Button
                                            onClick(label = "Выбрать счёт") { tapAccount(); true }
                                            onLongClick(label = "Управление счётом") { holdAccount(); true }
                                        }
                                        .pointerInput(a.name) {
                                            awaitEachGesture {
                                                awaitFirstDown(requireUnconsumed = false)
                                                // Let the horizontal/vertical parent scroll consume movement.
                                                // A real held touch opens management after two seconds, never toggling the balance.
                                                val shortPress = withTimeoutOrNull(2_000L) { Pair(true, waitForUpOrCancellation()) }
                                                if (shortPress == null) {
                                                    holdAccount()
                                                    do {
                                                        val event = awaitPointerEvent()
                                                        event.changes.forEach { it.consume() }
                                                    } while (event.changes.any { it.pressed })
                                                } else {
                                                    shortPress.second?.let { it.consume(); tapAccount() }
                                                }
                                            }
                                        },
                                    shape = RoundedCornerShape(24.dp),
                                    elevation = CardDefaults.cardElevation(3.dp),
                                    colors = CardDefaults.cardColors(containerColor = finish.shellMid, contentColor = finish.text),
                                    border = BorderStroke(if (isSelected) 2.dp else .8.dp, if (isSelected) cardAccent else cardAccent.copy(alpha = 0.28f))
                                ) {
                                    AccountFace(a, masked(conv(a.balance, a.currency, c, auto, r), c), isSelected, tilt)
                                }
                            }
                            if (visible.isEmpty()) item {
                                VipCard(modifier = Modifier.width(154.dp).height(146.dp), shape = RoundedCornerShape(24.dp), containerColor = MaterialTheme.colorScheme.surfaceVariant, borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), onClick = onAddAccount) {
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
                    FinancialPulseCard(financialPulse, hideBalances, onCalendar = { onNavigate("Календарь") }, onBudgets = onOpenBudgets, dailyShownInHero = heroVisible)
                }

                "recent" -> if (recentTx.isNotEmpty()) item(key = "blk_recent") {
                    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Последние операции", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                TextButton(onClick = { onNavigate("Операции") }) {
                                    Text("Все", fontWeight = FontWeight.Bold)
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                            recentTx.forEachIndexed { idx, t ->
                                val isTransfer = t.operationType == "transfer"
                                val catObj = categories.firstOrNull { it.name == t.category }
                                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    VipIconBadge(icon = if (isTransfer) "credit_card" else (catObj?.icon ?: "category"), colorHex = "#D9B86C", size = 38.dp, cornerRadius = 12.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(t.title, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                        Text(if (t.reimbursementDebtId != null) "Возврат долга • ${t.accountName}" else if (isTransfer) "${t.accountName} → ${t.toAccountName}" else "${t.category} • ${t.accountName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    }
                                    Text((if (t.reimbursementDebtId != null) "+ " else if (isTransfer) "⇄ " else if (t.income) "+ " else "− ") + masked(conv(t.amount, t.currency, c, auto, r), c), fontWeight = FontWeight.ExtraBold, color = if (isTransfer) MaterialTheme.colorScheme.primary else if (t.income) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error)
                                }
                                if (idx < recentTx.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
                            }
                        }
                    }
                }

                "budgets" -> item(key = "blk_budgets") {
                    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Бюджеты", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                                    Text(if (budgets.isEmpty()) "Контроль лимитов расходов" else "${budgets.size} активных лимитов", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = onOpenBudgets) {
                                    Text("Все", fontWeight = FontWeight.Bold)
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (budgets.isEmpty()) {
                                Text("Установите лимит по названию расхода или по категории.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                OutlinedButton(onClick = onOpenBudgets, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text("Создать бюджет") }
                            } else {
                                budgets.take(3).forEach { budget ->
                                    val spent = budgetSpent(budget, transactions, auto, r)
                                    val spentInDisplay = budgetCurrencyAmount(spent, budget.currency, c, auto, r)
                                    val effectiveLimit = budgetEffectiveLimit(budget, transactions, auto, r, pulseNow)
                                    val remaining = effectiveLimit - spent
                                    val usage = allocationUsage(budget, spent, effectiveLimit)
                                    val statusColor = budgetStatusColor(usage, hideBalances)
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(budget.name, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1)
                                            Text(if (hideBalances) "••••••" else usage.percentLabel, color = statusColor, style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold, textAlign = TextAlign.End, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 144.dp))
                                        }
                                        BudgetStatusBadge(usage, hideBalances)
                                        BudgetProgressIndicator(usage, hideBalances, height = 7.dp)
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text("Потрачено ${if (!hideBalances && !spentInDisplay.isFinite()) "—" else masked(spentInDisplay, c)}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            val remainder = when {
                                                !usage.valid -> null
                                                usage.level == BudgetLevel.EXHAUSTED -> 0.0
                                                usage.level == BudgetLevel.EXCEEDED -> budgetCurrencyAmount(-remaining, budget.currency, c, auto, r)
                                                else -> budgetCurrencyAmount(remaining, budget.currency, c, auto, r)
                                            }
                                            Text(when {
                                                hideBalances -> "Остаток ••••••"
                                                remainder == null || !remainder.isFinite() -> "Остаток —"
                                                usage.level == BudgetLevel.EXCEEDED -> "Превышение ${masked(remainder, c)}"
                                                else -> "Остаток ${masked(remainder, c)}"
                                            }, modifier = Modifier.weight(1f), textAlign = TextAlign.End, style = MaterialTheme.typography.labelSmall,
                                                color = if (!hideBalances && usage.level == BudgetLevel.EXCEEDED) statusColor else MaterialTheme.colorScheme.onSurfaceVariant)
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
private fun CircularQuickAction(label: String, icon: ImageVector, accent: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.heightIn(min = 70.dp).clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(vertical = 4.dp)) {
        Box(modifier = Modifier.size(46.dp).clip(CircleShape).background(accent.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
        }
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}


