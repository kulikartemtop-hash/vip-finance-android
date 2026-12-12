package com.example.vipfinance

import android.app.Activity
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.vipfinance.core.*
import com.example.vipfinance.ui.components.*
import com.example.vipfinance.ui.dialogs.*
import com.example.vipfinance.ui.screens.*
import com.example.vipfinance.ui.theme.VIPFinanceTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        enableEdgeToEdge()
        val s = FinanceStore(this)
        setContent {
            FinanceApp(s)
        }
        AppUpdater.checkAndOffer(this)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceApp(s: FinanceStore) {
    var theme by remember { mutableStateOf(s.loadTheme()) }
    var style by remember { mutableStateOf(s.loadStyle()) }
    var bgStyle by remember { mutableStateOf(s.loadBackgroundStyle()) }
    var hideBalances by remember { mutableStateOf(s.loadHideBalances()) }

    var unlocked by remember { mutableStateOf(!s.hasPin()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && s.hasPin()) unlocked = false
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    if (!unlocked) {
        VIPFinanceTheme(theme = theme, style = style) {
            PinLock { pin ->
                val ok = s.verifyPin(pin)
                if (ok) unlocked = true
                ok
            }
        }
        return
    }

    var accounts by remember { mutableStateOf(s.loadAccounts()) }
    var tx by remember { mutableStateOf(normalizeTransactionIds(s.loadTransactions())) }
    var debts by remember { mutableStateOf(s.loadDebts()) }
    var goals by remember { mutableStateOf(s.loadGoals()) }
    var reminders by remember { mutableStateOf(s.loadReminders()) }
    var budgets by remember { mutableStateOf(s.loadBudgets()) }
    var categories by remember {
        mutableStateOf(
            s.loadCategories().let { loaded ->
                if (loaded.isEmpty()) normalizeCategoryIds(defaultCategories)
                else normalizeCategoryIds(loaded.map { category ->
                    val legacyBrokenIcon = category.icon.startsWith("#")
                    val normalizedKind = when (category.kind) {
                        "income", "expense" -> category.kind
                        else -> if (category.name in incomeCategoryNames) "income" else "expense"
                    }
                    category.copy(
                        kind = if (category.name in incomeCategoryNames) "income" else normalizedKind,
                        icon = if (legacyBrokenIcon) "category" else category.icon,
                        color = if (legacyBrokenIcon) category.icon else category.color
                    )
                })
            }
        )
    }
    var newCategoryKind by remember { mutableStateOf("expense") }
    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var editingGoal by remember { mutableStateOf<Goal?>(null) }
    var editingGoalDetails by remember { mutableStateOf<Goal?>(null) }
    var editingDebt by remember { mutableStateOf<Debt?>(null) }
    var editingBudget by remember { mutableStateOf<Budget?>(null) }
    var page by remember { mutableStateOf("Главная") }
    var currency by remember { mutableStateOf(s.loadCurrency()) }
    var auto by remember { mutableStateOf(s.loadAutoConversion()) }
    var menu by remember { mutableStateOf(s.loadMenu().filter { it in pages }.distinct().ifEmpty { pages }) }
    var rates by remember { mutableStateOf(s.loadRates()) }
    var rateTime by remember { mutableStateOf(s.loadRatesTime()) }
    var loading by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf("") }
    var repeatSource by remember { mutableStateOf<Transaction?>(null) }
    var editingTransaction by remember { mutableStateOf<Transaction?>(null) }
    var editingAccount by remember { mutableStateOf<Account?>(null) }
    var deletingAccount by remember { mutableStateOf<Account?>(null) }
    var filter by remember { mutableStateOf<String?>(null) }
    var newest by remember { mutableStateOf(true) }
    var search by remember { mutableStateOf("") }
    var tagSearch by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("Все") }
    var categoryFilter by remember { mutableStateOf("Все") }
    var fromDate by remember { mutableStateOf("") }
    var toDate by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<String?>(null) }
    var receiptUri by remember { mutableStateOf<Uri?>(null) }
    var receiptText by remember { mutableStateOf("") }
    var receiptDraft by remember { mutableStateOf<Transaction?>(null) }
    var statementImportDraft by remember { mutableStateOf<List<Transaction>?>(null) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()
    val activity = LocalContext.current as? Activity

    LaunchedEffect(menu) { if (page !in menu && page !in setOf("Расходы", "Доходы") && menu.isNotEmpty()) page = menu.first() }
    LaunchedEffect(Unit) {
        if (s.loadTransactions() != tx) s.saveTransactions(tx)
        if (s.loadCategories() != categories) s.saveCategories(categories)
        loading = true
        runCatching { ExchangeRates.loadEcbRates() }.onSuccess {
            rates = it
            s.saveRates(it)
            rateTime = s.loadRatesTime()
        }
        loading = false
    }

    fun add(t: Transaction) {
        val id = if (tx.any { it.id == t.id }) {
            var candidate = maxOf(System.currentTimeMillis(), (tx.maxOfOrNull { it.id } ?: 0L) + 1L)
            while (tx.any { it.id == candidate }) candidate++
            candidate
        } else t.id
        val normalized = t.copy(id = id, balanceApplied = t.timestamp <= System.currentTimeMillis())
        val source = accounts.firstOrNull { it.name == normalized.accountName }
        val target = if (normalized.operationType == "transfer") accounts.firstOrNull { it.name == normalized.toAccountName } else null
        val recurring = if (normalized.repeat != "Не повторять" && normalized.recurringId == null) normalized.copy(recurringId = normalized.id) else normalized
        val stored = if (recurring.operationType == "transfer" && source != null && target != null) recurring.copy(transferTargetAmount = recurring.transferTargetAmount ?: ExchangeRates.convert(recurring.amount, source.currency, target.currency, rates)) else recurring
        tx = tx + stored
        s.saveTransactions(tx)
        if (stored.balanceApplied && stored.operationType == "transfer") {
            if (source != null && target != null) {
                val converted = stored.transferTargetAmount ?: ExchangeRates.convert(stored.amount, source.currency, target.currency, rates)
                accounts = accounts.map {
                    when (it.name) {
                        source.name -> it.copy(balance = it.balance - stored.amount)
                        target.name -> it.copy(balance = it.balance + converted)
                        else -> it
                    }
                }
                s.saveAccounts(accounts)
            }
        } else if (stored.balanceApplied && source != null) {
            val delta = if (stored.income) stored.amount else -stored.amount
            accounts = accounts.map { if (it.name == stored.accountName) it.copy(balance = it.balance + delta) else it }
            s.saveAccounts(accounts)
        }
    }

    fun remove(t: Transaction) {
        tx = tx.filterNot { it.id == t.id }
        s.saveTransactions(tx)
        val source = accounts.firstOrNull { it.name == t.accountName }
        if (t.balanceApplied && t.operationType == "transfer") {
            val target = accounts.firstOrNull { it.name == t.toAccountName }
            if (source != null && target != null) {
                val converted = t.transferTargetAmount ?: ExchangeRates.convert(t.amount, source.currency, target.currency, rates)
                accounts = accounts.map {
                    when (it.name) {
                        source.name -> it.copy(balance = it.balance + t.amount)
                        target.name -> it.copy(balance = it.balance - converted)
                        else -> it
                    }
                }
                s.saveAccounts(accounts)
            }
        } else if (t.balanceApplied && source != null) {
            val delta = if (t.income) -t.amount else t.amount
            accounts = accounts.map { if (it.name == t.accountName) it.copy(balance = it.balance + delta) else it }
            s.saveAccounts(accounts)
        }
    }

    fun replaceTransaction(old: Transaction, updated: Transaction) {
        remove(old)
        val seriesId = if (updated.repeat == "Не повторять") null else (old.recurringId ?: old.id)
        add(updated.copy(id = old.id, recurringId = seriesId))
    }

    fun postDueTransactions(): Boolean {
        val dueTransactions = tx.filter { transaction ->
            !transaction.balanceApplied && transaction.timestamp <= System.currentTimeMillis() &&
                accounts.any { it.name == transaction.accountName } &&
                (transaction.operationType != "transfer" || accounts.any { it.name == transaction.toAccountName })
        }
        if (dueTransactions.isEmpty()) return false
        val dueIds = dueTransactions.mapTo(mutableSetOf()) { it.id }
        tx = tx.map { if (it.id in dueIds) it.copy(balanceApplied = true) else it }
        s.saveTransactions(tx)
        dueTransactions.forEach { due ->
            val source = accounts.firstOrNull { it.name == due.accountName }
            if (due.operationType == "transfer") {
                val target = accounts.firstOrNull { it.name == due.toAccountName }
                if (source != null && target != null) {
                    val converted = due.transferTargetAmount ?: ExchangeRates.convert(due.amount, source.currency, target.currency, rates)
                    accounts = accounts.map { account ->
                        when (account.name) {
                            source.name -> account.copy(balance = account.balance - due.amount)
                            target.name -> account.copy(balance = account.balance + converted)
                            else -> account
                        }
                    }
                }
            } else if (source != null) {
                val delta = if (due.income) due.amount else -due.amount
                accounts = accounts.map { if (it.name == due.accountName) it.copy(balance = it.balance + delta) else it }
            }
        }
        s.saveAccounts(accounts)
        return true
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            postDueTransactions()
        }
    }

    LaunchedEffect(tx) {
        if (postDueTransactions()) return@LaunchedEffect
        val now = System.currentTimeMillis()
        val recurring = tx.filter { it.operationType != "transfer" && it.repeat != "Не повторять" }
        val legacy = recurring.filter { it.recurringId == null }
        if (legacy.isNotEmpty()) {
            val migrated = tx.map { item ->
                if (item.operationType != "transfer" && item.repeat != "Не повторять" && item.recurringId == null) item.copy(recurringId = item.id) else item
            }
            tx = migrated
            s.saveTransactions(migrated)
        } else {
            var updatedTransactions = tx
            var updatedAccounts = accounts
            var generatedAny = false
            var nextTransactionId = maxOf(now, (tx.maxOfOrNull { it.id } ?: 0L) + 1L)
            recurring.groupBy { it.recurringId!! }.forEach { (seriesId, entries) ->
                var latest = entries.maxByOrNull { it.timestamp } ?: return@forEach
                var next = nextRecurringTimestamp(latest.timestamp, latest.repeat)
                var count = 0
                while (next <= now && count < 12) {
                    while (updatedTransactions.any { it.id == nextTransactionId }) nextTransactionId++
                    val occurrence = latest.copy(id = nextTransactionId++, timestamp = next, recurringId = seriesId, balanceApplied = true)
                    updatedTransactions = updatedTransactions + occurrence
                    updatedAccounts = updatedAccounts.map { account ->
                        if (account.name == occurrence.accountName) account.copy(balance = account.balance + if (occurrence.income) occurrence.amount else -occurrence.amount) else account
                    }
                    latest = occurrence
                    next = nextRecurringTimestamp(latest.timestamp, latest.repeat)
                    count++
                    generatedAny = true
                }
            }
            if (generatedAny) {
                tx = updatedTransactions
                s.saveTransactions(updatedTransactions)
                accounts = updatedAccounts
                s.saveAccounts(updatedAccounts)
            }
        }
    }

    val visible = accounts.filter { !it.hidden }
    val total = visible.sumOf { conv(it.balance, it.currency, currency, auto, rates) }
    val fromMillis = parseDateStart(fromDate)
    val toMillis = parseDateEnd(toDate)
    val shown0 = filter?.let { name -> tx.filter { it.accountName == name } } ?: tx
    val shown = shown0.filter { t ->
        val textMatch = search.isBlank() || t.title.contains(search, true) || t.category.contains(search, true) || t.accountName.contains(search, true) || t.note.contains(search, true)
        val tagMatch = tagSearch.isBlank() || t.tags.split(",").map { it.trim() }.any { it.contains(tagSearch.trim(), true) }
        val typeMatch = when (typeFilter) {
            "Доход" -> t.income && t.operationType != "transfer"
            "Расход" -> !t.income && t.operationType != "transfer"
            "Перевод" -> t.operationType == "transfer"
            else -> true
        }
        val categoryMatch = categoryFilter == "Все" || t.category == categoryFilter
        val dateMatch = (fromMillis == null || t.timestamp >= fromMillis) && (toMillis == null || t.timestamp <= toMillis)
        textMatch && tagMatch && typeMatch && categoryMatch && dateMatch
    }
    val inc = shown.filter { it.timestamp <= System.currentTimeMillis() && it.income && it.operationType != "transfer" }.sumOf { conv(it.amount, it.currency, currency, auto, rates) }
    val exp = shown.filter { it.timestamp <= System.currentTimeMillis() && !it.income && it.operationType != "transfer" }.sumOf { conv(it.amount, it.currency, currency, auto, rates) }

    fun saveSettings(c: String, a: Boolean, t: String, st: String, bg: String, hide: Boolean, m: List<String>) {
        currency = c; auto = a; theme = t; style = st; bgStyle = bg; hideBalances = hide
        menu = m.filter { it in pages }.distinct()
        s.saveCurrency(c); s.saveAutoConversion(a); s.saveTheme(t); s.saveStyle(st)
        s.saveBackgroundStyle(bg); s.saveHideBalances(hide); s.saveMenu(menu)
    }

    VIPFinanceTheme(theme = theme, style = style) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = MaterialTheme.colorScheme.surface,
                    drawerContentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.secondary
                                        )
                                    )
                                )
                                .padding(horizontal = 22.dp, vertical = 24.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("PRIVATE WEALTH • V8", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.82f), fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                                Text("VIP Finance", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                Text("Ваши финансы под контролем", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.80f))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("НАВИГАЦИЯ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                        menu.forEach { item ->
                            NavigationDrawerItem(
                                icon = { Text(pageIcon(item), fontSize = 17.sp) },
                                label = { Text(item, fontWeight = if (page == item) FontWeight.ExtraBold else FontWeight.Medium) },
                                selected = page == item,
                                onClick = {
                                    page = item
                                    drawerScope.launch { drawerState.close() }
                                },
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurface
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                            )
                        }
                        HorizontalDivider(Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
                        NavigationDrawerItem(
                            icon = { Text("⚙", fontSize = 17.sp) },
                            label = { Text("Настройки и темы", fontWeight = FontWeight.SemiBold) },
                            selected = false,
                            onClick = {
                                dialog = "settings"
                                drawerScope.launch { drawerState.close() }
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                        )
                        NavigationDrawerItem(
                            icon = { Text("↻", fontSize = 17.sp) },
                            label = {
                                Column {
                                    Text("Обновить приложение", fontWeight = FontWeight.SemiBold)
                                    Text("Версия ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            },
                            selected = false,
                            onClick = {
                                drawerScope.launch { drawerState.close() }
                                activity?.let { AppUpdater.checkNow(it) }
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                        )
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        ) {
            VipAmbientBackground(backgroundStyle = bgStyle) {
                Scaffold(
                    containerColor = Color.Transparent,
                    topBar = {
                        TopAppBar(
                            title = {
                                Column {
                                    Text(page, fontWeight = FontWeight.ExtraBold)
                                    if (page == "Главная") {
                                        Text("Личный финансовый кабинет", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent,
                                titleContentColor = MaterialTheme.colorScheme.onBackground
                            ),
                            navigationIcon = {
                                Surface(
                                    modifier = Modifier.padding(start = 12.dp, end = 6.dp).size(44.dp),
                                    shape = RoundedCornerShape(15.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.20f))
                                ) {
                                    IconButton(
                                        onClick = { drawerScope.launch { if (drawerState.isClosed) drawerState.open() else drawerState.close() } },
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Text("☰", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            },
                            actions = {
                                Surface(
                                    modifier = Modifier.padding(end = 6.dp).size(42.dp).clip(CircleShape).clickable {
                                        hideBalances = !hideBalances
                                        s.saveHideBalances(hideBalances)
                                    },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(if (hideBalances) "🙈" else "👁", fontSize = 16.sp)
                                    }
                                }
                                Surface(
                                    modifier = Modifier.padding(end = 12.dp).size(42.dp).clip(CircleShape).clickable { dialog = "settings" },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("⚙", fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        )
                    },
                    bottomBar = {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            tonalElevation = 8.dp,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                        ) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).clickable { page = "Главная" },
                                    shape = RoundedCornerShape(15.dp),
                                    color = if (page == "Главная") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("⌂", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = if (page == "Главная") MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Button(
                                    onClick = { page = "Расходы" },
                                    modifier = Modifier.weight(1f).height(46.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                ) { Text("− Расход", fontWeight = FontWeight.ExtraBold) }
                                Button(
                                    onClick = { page = "Доходы" },
                                    modifier = Modifier.weight(1f).height(46.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                ) { Text("+ Доход", fontWeight = FontWeight.ExtraBold) }
                                Surface(
                                    modifier = Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).clickable { page = "Категории" },
                                    shape = RoundedCornerShape(15.dp),
                                    color = if (page == "Категории") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("◈", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = if (page == "Категории") MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                ) { pad ->
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(pad)
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        val usedCurrencies = (accounts.filter { !it.hidden }.map { it.currency } + tx.map { it.currency }).toSet()
                        val missingRates = usedCurrencies.filter { it != currency && it !in rates }
                        if (auto && missingRates.isNotEmpty()) {
                            Text(
                                "Нет актуального курса для ${missingRates.joinToString()}; суммы показаны без пересчёта.",
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else if (!auto && usedCurrencies.size > 1) {
                            Text(
                                "Автоконвертация выключена: итоги объединяют разные валюты.",
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        AnimatedContent(
                            targetState = page,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            transitionSpec = {
                                (fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 28 }) togetherWith fadeOut(tween(150))
                            },
                            label = "pageTransition"
                        ) { activePage ->
                            when (activePage) {
                                "Главная" -> Home(
                                    total, currency, accounts, auto, rates, selected, inc, exp,
                                    goals, debts, reminders, categories, budgets, tx,
                                    hideBalances,
                                    { hideBalances = !hideBalances; s.saveHideBalances(hideBalances) },
                                    ::add, { page = "Бюджеты" }, { dialog = "account" }, { page = it }
                                ) { selected = it }
                                "Расходы" -> FlowCenter(false, tx, accounts, categories, currency, auto, rates, { repeatSource = null; dialog = "expense" }, { add(it) }, { editingTransaction = it; dialog = "editTransaction" }, ::remove, { old, updated -> replaceTransaction(old, updated) })
                                "Доходы" -> FlowCenter(true, tx, accounts, categories, currency, auto, rates, { repeatSource = null; dialog = "income" }, { add(it) }, { editingTransaction = it; dialog = "editTransaction" }, ::remove, { old, updated -> replaceTransaction(old, updated) })
                                "Операции" -> Operations(shown, accounts, filter, { filter = it }, { dialog = "expense" }, ::remove, { editingTransaction = it; dialog = "editTransaction" }, currency, auto, rates, search, { search = it }, tagSearch, { tagSearch = it }, newest, { newest = it }, typeFilter, { typeFilter = it }, categoryFilter, { categoryFilter = it }, fromDate, { fromDate = it }, toDate, { toDate = it }, categories.map { it.name }, { original -> repeatSource = original; dialog = if (original.income) "income" else "expense" })
                                "Счета" -> Accounts(accounts, tx, currency, auto, rates, { editingAccount = null; dialog = "account" }, { editingAccount = it; dialog = "account" }, { deletingAccount = it }, { selected = it }, { n -> val updated = accounts.map { if (it.name == n) it.copy(hidden = !it.hidden) else it }; accounts = updated; s.saveAccounts(updated) }, { account -> repeatSource = Transaction(title = "Перевод между счетами", amount = 0.0, income = false, accountName = account.name, currency = account.currency, operationType = "transfer", toAccountName = accounts.firstOrNull { it.name != account.name }?.name.orEmpty()); dialog = "expense" })
                                "Категории" -> Categories(
                                    items = categories,
                                    transactions = tx,
                                    currency = currency,
                                    auto = auto,
                                    rates = rates,
                                    add = { kind -> newCategoryKind = kind; editingCategory = null; dialog = "category" },
                                    edit = { editingCategory = it; dialog = "category" },
                                    remove = { c0 -> categories = categories.filterNot { it.id == c0.id }; s.saveCategories(categories) },
                                    onQuickAdd = { c0 ->
                                        val defaultAcc = accounts.firstOrNull { !it.hidden } ?: accounts.firstOrNull()
                                        repeatSource = Transaction(
                                            title = c0.name,
                                            amount = 0.0,
                                            income = c0.kind == "income",
                                            accountName = defaultAcc?.name.orEmpty(),
                                            category = c0.name,
                                            currency = defaultAcc?.currency ?: currency,
                                            operationType = if (c0.kind == "income") "income" else "expense"
                                        )
                                        dialog = if (c0.kind == "income") "income" else "expense"
                                    }
                                )
                                "Бюджеты" -> Budgets(budgets, tx, currency, auto, rates, accounts, categories, { editingBudget = null; dialog = "budget" }, { editingBudget = it; dialog = "budget" }) { b0 -> budgets = budgets.filterNot { it.id == b0.id }; s.saveBudgets(budgets) }
                                "Аналитика" -> Analytics(tx, currency, auto, rates)
                                "Календарь" -> SmartCalendar(tx, reminders, goals, budgets, debts, accounts, currency, auto, rates, { dialog = "expense" }, { dialog = "income" }, { dialog = "reminder" })
                                "Конвертер" -> Converter(currency, rates, loading, rateTime)
                                "Долги" -> Debts(debts, { dialog = "debt" }, { d -> editingDebt = d; dialog = "debtProgress" }) { d -> debts = debts.filterNot { it.id == d.id }; s.saveDebts(debts) }
                                "Цели" -> Goals(goals, currency, auto, rates, { editingGoalDetails = null; dialog = "goal" }, { g -> editingGoal = g; dialog = "goalProgress" }, { g -> editingGoalDetails = g; dialog = "goal" }) { g -> goals = goals.filterNot { it.id == g.id }; s.saveGoals(goals) }
                                "Напоминания" -> Reminders(reminders, { dialog = "reminder" }, { r -> reminders = reminders.map { if (it.id == r.id) it.copy(done = !it.done) else it }; s.saveReminders(reminders) }, { r -> reminders = reminders.filterNot { it.id == r.id }; s.saveReminders(reminders) })
                                "Чеки" -> Receipt(receiptUri, receiptText, { u -> receiptUri = u; receiptText = "" }, { t -> receiptText = t }, accounts.firstOrNull { !it.hidden }, categories, { draft -> receiptDraft = draft; dialog = "receiptExpense" }) { imported -> statementImportDraft = imported }
                                "VIP Центр" -> SmartCenter(accounts, tx, debts, goals, budgets, categories, currency, auto, rates, { add(it) }, { imported -> imported.forEach { add(it) } }, { s.exportBackupJson() })
                            }
                        }
                    }
                }
            }
        }

        // DIALOGS
        when (dialog) {
            "account" -> AccountDialog(editingAccount, { dialog = ""; editingAccount = null }) { updatedAccount ->
                val original = editingAccount
                if (original == null) {
                    accounts = accounts + updatedAccount
                } else {
                    accounts = accounts.map { if (it.name == original.name) updatedAccount else it }
                    if (original.name != updatedAccount.name) {
                        tx = tx.map { item -> item.copy(accountName = if (item.accountName == original.name) updatedAccount.name else item.accountName, toAccountName = if (item.toAccountName == original.name) updatedAccount.name else item.toAccountName) }
                        budgets = budgets.map { if (it.accountName == original.name) it.copy(accountName = updatedAccount.name) else it }
                        s.saveTransactions(tx); s.saveBudgets(budgets)
                        if (selected == original.name) selected = updatedAccount.name
                    }
                }
                s.saveAccounts(accounts); dialog = ""; editingAccount = null
            }
            "category" -> CategoryDialog(editingCategory, newCategoryKind, { dialog = ""; editingCategory = null }) { category ->
                categories = if (categories.any { it.id == category.id }) categories.map { if (it.id == category.id) category else it } else categories + category
                s.saveCategories(categories); dialog = ""; editingCategory = null
            }
            "expense" -> TransactionDialog(accounts, categories, false, repeatSource, { dialog = ""; repeatSource = null }) { add(it); dialog = ""; repeatSource = null }
            "income" -> TransactionDialog(accounts, categories, true, repeatSource, { dialog = ""; repeatSource = null }) { add(it); dialog = ""; repeatSource = null }
            "editTransaction" -> editingTransaction?.let { original ->
                TransactionDialog(accounts, categories, original.income, original, { dialog = ""; editingTransaction = null }) { updated ->
                    replaceTransaction(original, updated)
                    dialog = ""
                    editingTransaction = null
                }
            }
            "debt" -> DebtDialog({ dialog = "" }) { debts = debts + it; s.saveDebts(debts); dialog = "" }
            "debtProgress" -> DebtProgressDialog(editingDebt, { dialog = ""; editingDebt = null }) { updated -> debts = debts.map { if (it.id == updated.id) updated else it }; s.saveDebts(debts); dialog = ""; editingDebt = null }
            "goal" -> GoalDialog(currency, editingGoalDetails, { dialog = ""; editingGoalDetails = null }) { value ->
                goals = if (editingGoalDetails == null) goals + value else goals.map { if (it.id == value.id) value else it }
                s.saveGoals(goals)
                dialog = ""
                editingGoalDetails = null
            }
            "goalProgress" -> GoalProgressDialog(editingGoal, accounts, rates, { dialog = ""; editingGoal = null }) { updated, sourceAccount, debit ->
                goals = goals.map { if (it.id == updated.id) updated else it }
                s.saveGoals(goals)
                add(Transaction(
                    title = "Пополнение цели: ${updated.name}",
                    amount = debit,
                    income = false,
                    accountName = sourceAccount.name,
                    category = "Цели",
                    timestamp = System.currentTimeMillis(),
                    currency = sourceAccount.currency,
                    operationType = "expense",
                    note = "Пополнение цели «${updated.name}»"
                ))
                dialog = ""
                editingGoal = null
            }
            "reminder" -> ReminderDialog({ dialog = "" }) { reminders = reminders + it; s.saveReminders(reminders); dialog = "" }
            "budget" -> BudgetDialog(accounts, categories, currency, editingBudget, { dialog = ""; editingBudget = null }) { value -> budgets = if (editingBudget == null) budgets + value else budgets.map { if (it.id == value.id) value else it }; s.saveBudgets(budgets); dialog = ""; editingBudget = null }
            "receiptExpense" -> TransactionDialog(accounts, categories, false, receiptDraft, { dialog = ""; receiptDraft = null }) { add(it); dialog = ""; receiptDraft = null }
            "settings" -> SettingsDialog(
                c = currency,
                auto = auto,
                theme = theme,
                style = style,
                bgStyle = bgStyle,
                hideBalances = hideBalances,
                menu = menu,
                time = rateTime,
                currentPin = "",
                save = { c0, a0, t0, st0, bg0, hide0, m0 -> saveSettings(c0, a0, t0, st0, bg0, hide0, m0) },
                savePin = { s.savePin(it) },
                backup = { s.exportBackupJson() },
                importBackup = { json -> s.importBackupJson(json) },
                resetData = { s.resetAllData(); dialog = ""; activity?.recreate() },
                close = { dialog = "" }
            )
        }
        statementImportDraft?.let { imported ->
            VipModalDialog(
                title = "Проверка выписки",
                subtitle = "Найдено операций: ${imported.size}",
                symbol = "🏦",
                onDismiss = { statementImportDraft = null },
                footer = {
                    TextButton(onClick = { statementImportDraft = null }, modifier = Modifier.weight(1f)) { Text("Отмена") }
                    Button(onClick = { imported.forEach { add(it) }; statementImportDraft = null }, modifier = Modifier.weight(1.4f), shape = RoundedCornerShape(16.dp)) {
                        Text("Импортировать", fontWeight = FontWeight.Bold)
                    }
                }
            ) {
                Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("До подтверждения баланс счетов не изменяется.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    imported.take(20).forEach { operation ->
                        Text("${SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(operation.timestamp))} • ${operation.title} • ${if (operation.income) "+" else "−"}${money(operation.amount, operation.currency)}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (imported.size > 20) Text("И ещё ${imported.size - 20} операций…", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        deletingAccount?.let { account ->
            VipModalDialog(
                title = "Удалить «${account.name}»?",
                subtitle = "Это действие нельзя отменить",
                symbol = "🗑",
                accentColor = MaterialTheme.colorScheme.error,
                onDismiss = { deletingAccount = null },
                footer = {
                    TextButton(onClick = { deletingAccount = null }, modifier = Modifier.weight(1f)) { Text("Отмена") }
                    Button(
                        onClick = {
                            accounts = accounts.filterNot { it.name == account.name }
                            s.saveAccounts(accounts)
                            if (selected == account.name) selected = null
                            deletingAccount = null
                        },
                        modifier = Modifier.weight(1.3f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) { Text("Удалить", fontWeight = FontWeight.Bold) }
                }
            ) {
                Text(
                    "Удалить можно только счёт без связанных операций. Если хотите временно убрать его из общего капитала, используйте кнопку «Скрыть».",
                    modifier = Modifier.padding(horizontal = 20.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// VIP Finance 8.0 Luxury Edition
