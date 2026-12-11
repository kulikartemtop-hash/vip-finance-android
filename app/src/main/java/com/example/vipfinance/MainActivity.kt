package com.example.vipfinance

import android.net.Uri
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.example.vipfinance.ui.theme.VIPFinanceTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

private val currencies=listOf("RUB","GBP","EUR","USD","CNY","JPY","CHF","CAD","AUD","PLN","BYN")
private val currencyCountries=mapOf(
    "RUB" to "Россия", "GBP" to "Великобритания", "EUR" to "Еврозона", "USD" to "США",
    "CNY" to "Китай", "JPY" to "Япония", "CHF" to "Швейцария", "CAD" to "Канада",
    "AUD" to "Австралия", "PLN" to "Польша", "BYN" to "Беларусь"
)
private fun currencyLabel(code:String)=code+" ("+(currencyCountries[code] ?: "—")+")"
private val pages=listOf("Главная","Операции","Расходы","Доходы","Счета","Категории","Бюджеты","Аналитика","Календарь","Конвертер","Долги","Цели","Напоминания","Чеки","VIP Центр")
private val incomeCategoryNames = setOf("Зарплата", "Премия", "Подработка", "Бизнес", "Инвестиции", "Проценты по вкладам", "Кэшбэк", "Подарки", "Пенсия и пособия", "Возврат средств", "Продажа вещей", "Прочие доходы")
private val defaultCategories=listOf(
    Category(name="Продукты",kind="expense",icon="shopping_cart",color="#43A047"),
    Category(name="Транспорт",kind="expense",icon="directions_car",color="#1E88E5"),
    Category(name="Жильё",kind="expense",icon="home",color="#8E24AA"),
    Category(name="Развлечения",kind="expense",icon="movie",color="#FB8C00"),
    Category(name="Здоровье",kind="expense",icon="favorite",color="#E53935"),
    Category(name="Покупки",kind="expense",icon="shopping_bag",color="#6D4C41"),
    Category(name="Связь",kind="expense",icon="phone",color="#3949AB"),
    Category(name="Подписки",kind="expense",icon="subscriptions",color="#5E35B1"),
    Category(name="Образование",kind="expense",icon="school",color="#039BE5"),
    Category(name="Путешествия",kind="expense",icon="flight",color="#00ACC1"),
    Category(name="Автомобиль",kind="expense",icon="directions_car",color="#1E88E5"),
    Category(name="Топливо",kind="expense",icon="directions_car",color="#FB8C00"),
    Category(name="Ремонт",kind="expense",icon="home",color="#8E24AA"),
    Category(name="Одежда и обувь",kind="expense",icon="shopping_bag",color="#6D4C41"),
    Category(name="Рестораны и кафе",kind="expense",icon="shopping_cart",color="#43A047"),
    Category(name="Спорт",kind="expense",icon="favorite",color="#00ACC1"),
    Category(name="Домашние животные",kind="expense",icon="favorite",color="#8E24AA"),
    Category(name="Налоги и комиссии",kind="expense",icon="payments",color="#757575"),
    Category(name="Кредиты",kind="expense",icon="account_balance",color="#3949AB"),
    Category(name="Другое",kind="expense",icon="category",color="#757575"),
    Category(name="Зарплата",kind="income",icon="payments",color="#00897B"),
    Category(name="Премия",kind="income",icon="payments",color="#00A7B5"),
    Category(name="Подработка",kind="income",icon="payments",color="#007A5A"),
    Category(name="Бизнес",kind="income",icon="account_balance",color="#5B35F5"),
    Category(name="Инвестиции",kind="income",icon="savings",color="#00A7B5"),
    Category(name="Проценты по вкладам",kind="income",icon="savings",color="#00897B"),
    Category(name="Кэшбэк",kind="income",icon="credit_card",color="#FB8C00"),
    Category(name="Подарки",kind="income",icon="payments",color="#D81B60"),
    Category(name="Пенсия и пособия",kind="income",icon="payments",color="#1E88E5"),
    Category(name="Возврат средств",kind="income",icon="credit_card",color="#039BE5"),
    Category(name="Продажа вещей",kind="income",icon="shopping_bag",color="#6D4C41"),
    Category(name="Прочие доходы",kind="income",icon="category",color="#757575")
)

private val categorySearchAliases = mapOf(
    "Продукты" to listOf("еда", "магазин", "супермаркет", "питание", "покупка еды"),
    "Транспорт" to listOf("проезд", "такси", "автобус", "метро", "общественный транспорт"),
    "Жильё" to listOf("аренда", "коммунальные", "квартира", "дом", "жкх"),
    "Здоровье" to listOf("врач", "аптека", "лекарства", "медицина", "больница"),
    "Покупки" to listOf("товары", "магазин", "заказы", "маркетплейс"),
    "Связь" to listOf("телефон", "интернет", "мобильная связь", "сим карта"),
    "Путешествия" to listOf("отпуск", "отель", "билеты", "поездка"),
    "Автомобиль" to listOf("авто", "машина", "автомобиль", "мойка", "страховка"),
    "Топливо" to listOf("бензин", "заправка", "дизель", "газ", "азс"),
    "Ремонт" to listOf("автосервис", "сто", "мастер", "починка", "запчасти"),
    "Одежда и обувь" to listOf("одежда", "обувь", "куртка", "кроссовки"),
    "Рестораны и кафе" to listOf("кафе", "ресторан", "доставка еды", "фастфуд", "обед"),
    "Домашние животные" to listOf("питомец", "кошка", "собака", "корм", "ветеринар"),
    "Налоги и комиссии" to listOf("налог", "комиссия", "штраф", "госпошлина"),
    "Кредиты" to listOf("кредит", "заём", "заем", "ипотека", "платёж по кредиту"),
    "Зарплата" to listOf("оклад", "работа", "аванс", "зарплатный перевод"),
    "Премия" to listOf("бонус", "премиальные"),
    "Подработка" to listOf("фриланс", "дополнительная работа", "халтура"),
    "Бизнес" to listOf("предпринимательство", "выручка", "прибыль"),
    "Инвестиции" to listOf("акции", "дивиденды", "инвестиционный доход"),
    "Проценты по вкладам" to listOf("вклад", "депозит", "проценты"),
    "Кэшбэк" to listOf("кешбек", "возврат банка", "cashback"),
    "Подарки" to listOf("подарок", "дарение"),
    "Пенсия и пособия" to listOf("пенсия", "пособие", "социальные выплаты"),
    "Возврат средств" to listOf("возврат", "вернули деньги", "рефанд"),
    "Продажа вещей" to listOf("продажа", "авито", "продал", "объявление"),
    "Прочие доходы" to listOf("другой доход", "прочее поступление")
)
private fun categoryMatchesQuery(category: Category, query: String): Boolean {
    val q = query.trim().lowercase(Locale.getDefault())
    if (q.isBlank()) return true
    return category.name.lowercase(Locale.getDefault()).contains(q) ||
        categorySearchAliases[category.name].orEmpty().any { it.lowercase(Locale.getDefault()).contains(q) || q.contains(it.lowercase(Locale.getDefault())) }
}

private fun normalizeCategoryIds(items: List<Category>): List<Category> {
    val used = mutableSetOf<Long>()
    var nextId = maxOf(System.currentTimeMillis(), (items.maxOfOrNull { it.id } ?: 0L) + 1L)
    return items.map { category ->
        if (used.add(category.id)) category
        else {
            while (nextId in used) nextId++
            val replacement = category.copy(id = nextId++)
            used.add(replacement.id)
            replacement
        }
    }
}

private fun normalizeTransactionIds(items: List<Transaction>): List<Transaction> {
    val used = mutableSetOf<Long>()
    var nextId = maxOf(System.currentTimeMillis(), (items.maxOfOrNull { it.id } ?: 0L) + 1L)
    return items.map { transaction ->
        if (used.add(transaction.id)) transaction
        else {
            while (nextId in used) nextId++
            transaction.copy(id = nextId++).also { used.add(it.id) }
        }
    }
}

private val iconChoices=listOf("account_balance","credit_card","wallet","savings","shopping_cart","home","directions_car","payments","favorite","phone","school","flight","movie","subscriptions","category")
private val colorChoices=listOf("#5B35F5","#00A7B5","#007A5A","#E53935","#FB8C00","#1E88E5","#8E24AA","#D81B60","#6D4C41","#757575")
private fun iconText(icon:String)=when(icon){"account_balance"->"▥";"credit_card"->"▣";"wallet"->"◫";"savings"->"◉";"shopping_cart"->"🛒";"home"->"⌂";"directions_car"->"🚗";"payments"->"₽";"favorite"->"♥";"phone"->"☎";"school"->"◆";"flight"->"✈";"movie"->"▶";"subscriptions"->"◉";"shopping_bag"->"▱";else->"•"}
private fun uiColor(hex:String)=runCatching{Color(android.graphics.Color.parseColor(hex))}.getOrDefault(Color(0xFF5B35F5))

private fun sym(c:String)=when(c){"GBP"->"£";"USD"->"$";"EUR"->"€";"RUB"->"₽";"CNY"->"¥";"JPY"->"¥";"CHF"->"Fr";"CAD"->"C$";"AUD"->"A$";"PLN"->"zł";"BYN"->"Br";else->c}
fun money(v:Double,c:String)=sym(c)+"%.2f".format(Locale.getDefault(),v)
fun conv(v:Double,from:String,to:String,auto:Boolean,r:Map<String,Double>)=if(auto)ExchangeRates.convert(v,from,to,r) else v

private fun nextRecurringTimestamp(timestamp: Long, repeat: String): Long {
    val calendar = Calendar.getInstance().apply { timeInMillis = timestamp }
    when (repeat) {
        "Ежедневно" -> calendar.add(Calendar.DAY_OF_YEAR, 1)
        "Еженедельно" -> calendar.add(Calendar.WEEK_OF_YEAR, 1)
        "Ежемесячно" -> calendar.add(Calendar.MONTH, 1)
        "Ежегодно" -> calendar.add(Calendar.YEAR, 1)
        else -> return Long.MAX_VALUE
    }
    return calendar.timeInMillis
}

class MainActivity:ComponentActivity(){
 override fun onCreate(b:Bundle?){super.onCreate(b);enableEdgeToEdge();val s=FinanceStore(this);setContent{VIPFinanceTheme(s.loadTheme(),s.loadStyle()){FinanceApp(s)}}; AppUpdater.checkAndOffer(this)}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceApp(s: FinanceStore) {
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
        PinLock { unlocked = s.verifyPin(it) }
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
    var theme by remember { mutableStateOf(s.loadTheme()) }
    var style by remember { mutableStateOf(s.loadStyle()) }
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
                accounts = accounts.map { when (it.name) {
                    source.name -> it.copy(balance = it.balance - stored.amount)
                    target.name -> it.copy(balance = it.balance + converted)
                    else -> it
                }}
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
                accounts = accounts.map { when (it.name) {
                    source.name -> it.copy(balance = it.balance + t.amount)
                    target.name -> it.copy(balance = it.balance - converted)
                    else -> it
                }}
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
                    accounts = accounts.map { account -> when (account.name) {
                        source.name -> account.copy(balance = account.balance - due.amount)
                        target.name -> account.copy(balance = account.balance + converted)
                        else -> account
                    } }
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

    fun exportCsvText(): String = buildString {
        appendLine("id,title,amount,type,account,category,date,currency")
        tx.forEach { t ->
            appendLine(listOf(t.id,t.title.replace(","," "),t.amount,if (t.income) "income" else "expense",t.accountName.replace(","," "),t.category.replace(","," "),t.timestamp,t.currency).joinToString(","))
        }
    }

    fun saveSettings(c: String, a: Boolean, t: String, st: String, m: List<String>) {
        currency = c; auto = a; theme = t; style = st
        menu = m.filter { it in pages }.distinct()
        s.saveCurrency(c); s.saveAutoConversion(a); s.saveTheme(t); s.saveStyle(st); s.saveMenu(menu)
    }

    VIPFinanceTheme(theme = theme, style = style) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = MaterialTheme.colorScheme.surface,
                    drawerContentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primaryContainer,
                                        MaterialTheme.colorScheme.secondaryContainer
                                    )
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column {
                            Text("PERSONAL FINANCE • PREMIUM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
                            Text("VIP Finance", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                            Text("Ваши финансы под контролем", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    HorizontalDivider()
                    Text("Разделы", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
                    menu.forEach { item ->
                        NavigationDrawerItem(
                            icon = {
                                Text(
                                    when (item) {
                                        "Главная" -> "⌂"
                                        "Операции" -> "↔"
                                        "Расходы" -> "↘"
                                        "Доходы" -> "↗"
                                        "Счета" -> "▣"
                                        "Категории" -> "◈"
                                        "Бюджеты" -> "▥"
                                        "Аналитика" -> "◔"
                                        "Календарь" -> "▦"
                                        "Конвертер" -> "⇄"
                                        "Долги" -> "↻"
                                        "Цели" -> "◎"
                                        "Напоминания" -> "◷"
                                        "Чеки" -> "▤"
                                        else -> "✦"
                                    },
                                    fontWeight = FontWeight.Bold,
                                    color = if (page == item) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            label = { Text(item, fontWeight = if (page == item) FontWeight.Bold else FontWeight.Medium) },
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
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    NavigationDrawerItem(label = { Text("Настройки") }, selected = false, onClick = {
                        dialog = "settings"
                        drawerScope.launch { drawerState.close() }
                    }, modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp))
                    NavigationDrawerItem(
                        label = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("↻ Обновить приложение")
                                Text(
                                    "Установлена версия ${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        selected = false,
                        onClick = {
                            drawerScope.launch { drawerState.close() }
                            activity?.let { AppUpdater.checkNow(it) }
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                    )
                }
            }
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val uiScale = minOf(
                    maxWidth.value / 390f,
                    maxHeight.value / 780f
                ).coerceIn(0.78f, 1f)
                Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = uiScale
                                scaleY = uiScale
                            }
                    ) {
                        Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(page, fontWeight = FontWeight.Bold)
                                if (page == "Главная") Text("Финансовый обзор", style = MaterialTheme.typography.bodySmall)
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        ),
                        navigationIcon = {
                            Surface(
                                modifier = Modifier.padding(start = 6.dp).size(52.dp),
                                shape = RoundedCornerShape(17.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                tonalElevation = 8.dp,
                                shadowElevation = 7.dp,
                                border = androidx.compose.foundation.BorderStroke(
                                    1.5.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.60f)
                                )
                            ) {
                                IconButton(
                                    onClick = {
                                        drawerScope.launch {
                                            drawerState.apply {
                                                if (isClosed) open() else close()
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Text(
                                        "☰",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(onClick = { dialog = "settings" }) {
                                Text("⚙", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    )
                },
                bottomBar = {
                    BottomAppBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = { page = "Расходы" },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(18.dp),
                                contentPadding = PaddingValues(vertical = 14.dp, horizontal = 12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            ) { Text("−  Расход", fontWeight = FontWeight.Bold) }
                            Button(
                                onClick = { page = "Доходы" },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(18.dp),
                                contentPadding = PaddingValues(vertical = 14.dp, horizontal = 12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            ) { Text("+  Доход", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            ) { pad ->
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(pad)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    val usedCurrencies = (accounts.filter { !it.hidden }.map { it.currency } + tx.map { it.currency }).toSet()
                    val missingRates = usedCurrencies.filter { it != currency && it !in rates }
                    if (auto && missingRates.isNotEmpty()) {
                        Text(
                            "Нет актуального курса для ${missingRates.joinToString()}; суммы в этих валютах пока показаны без пересчёта.",
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else if (!auto && usedCurrencies.size > 1) {
                        Text(
                            "Автоконвертация выключена: итоги могут объединять суммы в разных валютах.",
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    when (page) {
                        "Главная" -> Home(total, currency, accounts, auto, rates, selected, inc, exp, goals, debts, reminders, categories, budgets, tx, ::add, { page = "Бюджеты" }, { dialog = "account" }, { page = it }) { selected = it }
                        "Расходы" -> FlowCenter(false, tx, accounts, categories, currency, auto, rates, { repeatSource = null; dialog = "expense" }, { add(it) }, { editingTransaction = it; dialog = "editTransaction" }, ::remove, { old, updated -> replaceTransaction(old, updated) })
                        "Доходы" -> FlowCenter(true, tx, accounts, categories, currency, auto, rates, { repeatSource = null; dialog = "income" }, { add(it) }, { editingTransaction = it; dialog = "editTransaction" }, ::remove, { old, updated -> replaceTransaction(old, updated) })
                        "Операции" -> Operations(shown, accounts, filter, { filter = it }, { dialog = "expense" }, ::remove, { editingTransaction = it; dialog = "editTransaction" }, currency, auto, rates, search, { search = it }, tagSearch, { tagSearch = it }, newest, { newest = it }, typeFilter, { typeFilter = it }, categoryFilter, { categoryFilter = it }, fromDate, { fromDate = it }, toDate, { toDate = it }, categories.map { it.name }, { original -> repeatSource = original; dialog = if (original.income) "income" else "expense" })
                        "Счета" -> Accounts(accounts, tx, currency, auto, rates, { editingAccount = null; dialog = "account" }, { editingAccount = it; dialog = "account" }, { deletingAccount = it }, { selected = it }, { n -> val updated = accounts.map { if (it.name == n) it.copy(hidden = !it.hidden) else it }; accounts = updated; s.saveAccounts(updated) }, { account -> repeatSource = Transaction(title = "Перевод между счетами", amount = 0.0, income = false, accountName = account.name, currency = account.currency, operationType = "transfer", toAccountName = accounts.firstOrNull { it.name != account.name }?.name.orEmpty()); dialog = "expense" })
                        "Категории" -> Categories(categories, { kind -> newCategoryKind = kind; editingCategory = null; dialog = "category" }, { editingCategory = it; dialog = "category" }, { c0 -> categories = categories.filterNot { it.id == c0.id }; s.saveCategories(categories) })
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
        }
    }

    VIPFinanceTheme(theme = theme, style = style) {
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
            "settings" -> SettingsDialog(currency, auto, theme, style, menu, rateTime, "", { c: String, a: Boolean, t: String, st: String, m: List<String> -> saveSettings(c, a, t, st, m) }, { s.savePin(it) }, { s.exportBackupJson() }, { json -> s.importBackupJson(json) }, { s.resetAllData(); dialog = ""; activity?.recreate() }) { dialog = "" }
        }
        statementImportDraft?.let { imported ->
            AlertDialog(
                onDismissRequest = { statementImportDraft = null },
                title = { Text("Проверка выписки") },
                text = {
                    Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("Будет добавлено: ${imported.size}. До подтверждения баланс не меняется.")
                        imported.take(20).forEach { operation ->
                            Text("${SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(operation.timestamp))} • ${operation.title} • ${if (operation.income) "+" else "−"}${money(operation.amount, operation.currency)}")
                        }
                        if (imported.size > 20) Text("И ещё ${imported.size - 20} операций")
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        imported.forEach { add(it) }
                        statementImportDraft = null
                    }) { Text("Импортировать") }
                },
                dismissButton = { TextButton(onClick = { statementImportDraft = null }) { Text("Отмена") } }
            )
        }
        deletingAccount?.let { account ->
            AlertDialog(
                onDismissRequest = { deletingAccount = null },
                title = { Text("Удалить «${account.name}»?") },
                text = { Text("Удаление необратимо. Удалить можно только счёт без связанных операций. Если хотите временно убрать его из расчётов, используйте «Скрыть».") },
                confirmButton = {
                    TextButton(onClick = {
                        accounts = accounts.filterNot { it.name == account.name }
                        s.saveAccounts(accounts)
                        if (selected == account.name) selected = null
                        deletingAccount = null
                    }) { Text("Удалить") }
                },
                dismissButton = { TextButton(onClick = { deletingAccount = null }) { Text("Отмена") } }
            )
        }
    }
}

@Composable
private fun Home(
    total: Double, c: String, accounts: List<Account>, auto: Boolean, r: Map<String,Double>,
    selected: String?, income: Double, expense: Double, goals: List<Goal>, debts: List<Debt>, reminders: List<Reminder>, categories: List<Category>,
    budgets: List<Budget>, transactions: List<Transaction>,
    onVoiceTransaction: (Transaction) -> Unit, onOpenBudgets: () -> Unit, onAddAccount: () -> Unit, onNavigate: (String) -> Unit, pick: (String?) -> Unit
) {
    val visible = accounts.filter { !it.hidden }
    val selectedBalance = selected?.let { n -> visible.firstOrNull { it.name == n }?.let { conv(it.balance,it.currency,c,auto,r) } } ?: total
    val net = income - expense
    val spendRate = if (income > 0) (expense / income).coerceIn(0.0,1.0) else 0.0
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val flowColor = MaterialTheme.colorScheme.primary
    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Card(modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(28.dp),elevation=CardDefaults.cardElevation(10.dp),colors=CardDefaults.cardColors(containerColor=Color.Transparent)) {
                Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary,MaterialTheme.colorScheme.tertiary,MaterialTheme.colorScheme.secondary))).padding(22.dp)) {
                    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(Color.White.copy(.92f)))
                            Text("VIP FINANCE  •  ОБЗОР", color=Color.White.copy(.82f), style=MaterialTheme.typography.labelSmall, fontWeight=FontWeight.Bold, letterSpacing=1.2.sp)
                        }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(3.dp)) {
                                Text(if(selected==null)"ОБЩИЙ БАЛАНС" else "БАЛАНС • ${selected.uppercase(Locale.getDefault())}",color=Color.White.copy(.78f),style=MaterialTheme.typography.labelLarge, letterSpacing=0.6.sp)
                                Text(money(selectedBalance,c),color=Color.White,style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.ExtraBold, maxLines=1)
                            }
                            Box(Modifier.size(52.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(.16f)).border(1.dp, Color.White.copy(.22f), RoundedCornerShape(18.dp)),contentAlignment=Alignment.Center){Text(sym(c),color=Color.White,fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.titleLarge)}
                        }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Surface(shape=RoundedCornerShape(16.dp),color=Color.White.copy(.13f),modifier=Modifier.weight(1f)){Column(Modifier.padding(horizontal=10.dp, vertical=12.dp), verticalArrangement=Arrangement.spacedBy(4.dp)){Text("↑ ДОХОДЫ",color=Color.White.copy(.74f),style=MaterialTheme.typography.labelSmall, maxLines=1);Text(money(income,c),color=Color.White,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.bodyMedium,maxLines=1)}}
                            Surface(shape=RoundedCornerShape(16.dp),color=Color.White.copy(.13f),modifier=Modifier.weight(1f)){Column(Modifier.padding(horizontal=10.dp, vertical=12.dp), verticalArrangement=Arrangement.spacedBy(4.dp)){Text("↓ РАСХОДЫ",color=Color.White.copy(.74f),style=MaterialTheme.typography.labelSmall, maxLines=1);Text(money(expense,c),color=Color.White,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.bodyMedium,maxLines=1)}}
                            Surface(shape=RoundedCornerShape(16.dp),color=Color.White.copy(.13f),modifier=Modifier.weight(1f)){Column(Modifier.padding(horizontal=10.dp, vertical=12.dp), verticalArrangement=Arrangement.spacedBy(4.dp)){Text("↗ ОСТАТОК",color=Color.White.copy(.74f),style=MaterialTheme.typography.labelSmall, maxLines=1);Text(money(net,c),color=Color.White,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.bodyMedium,maxLines=1)}}
                        }
                    }
                }
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(3.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Быстрый доступ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                            Text(
                                SimpleDateFormat("LLLL yyyy", Locale.getDefault()).format(Date()).replaceFirstChar { it.uppercase(Locale.getDefault()) } + " • всё важное рядом",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                            Text("✦", modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp), color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Card(
                            modifier = Modifier.weight(1f).clickable { onNavigate("Операции") },
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.58f)),
                            elevation = CardDefaults.cardElevation(0.dp)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text("↔", color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text("Операции", color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                Text("История и поиск", color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Card(
                            modifier = Modifier.weight(1f).clickable { onNavigate("Аналитика") },
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.58f)),
                            elevation = CardDefaults.cardElevation(0.dp)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text("◔", color = MaterialTheme.colorScheme.onSecondaryContainer, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text("Аналитика", color = MaterialTheme.colorScheme.onSecondaryContainer, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                Text("Структура денег", color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Card(
                            modifier = Modifier.weight(1f).clickable { onNavigate("Бюджеты") },
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)),
                            elevation = CardDefaults.cardElevation(0.dp)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text("▥", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text("Бюджеты", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                Text("Лимиты и остатки", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Card(
                            modifier = Modifier.weight(1f).clickable { onNavigate("Цели") },
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)),
                            elevation = CardDefaults.cardElevation(0.dp)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text("◎", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text("Цели", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                Text("Прогресс накоплений", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(4.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    val expenseRate = if (income > 0) expense / income * 100.0 else 0.0
                    val status = when {
                        income <= 0.0 && expense > 0.0 -> "Расходы выше доступного дохода"
                        expenseRate <= 60.0 -> "Финансовый темп выглядит комфортно"
                        expenseRate <= 85.0 -> "Расходы стоит держать под контролем"
                        else -> "Высокая нагрузка расходов"
                    }
                    Text("Умная сводка", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(status, color = if (expenseRate <= 60.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricCard("Расходы", "%.0f%%".format(expenseRate), if (expenseRate <= 60.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, Modifier.weight(1f))
                        MetricCard("Целей", goals.count { it.saved < it.target }.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        MetricCard("Долгов", debts.count { it.paid < it.amount }.toString(), MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                    }
                    val next = reminders.filter { !it.done }.sortedBy { it.date }.firstOrNull()
                    if (next != null) Text("Ближайшее: " + next.title + " • " + next.date, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Card(shape=RoundedCornerShape(24.dp),elevation=CardDefaults.cardElevation(4.dp)) {
                Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                        Column { Text("Финансовый поток",fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium);Text("Доходы → расходы → остаток",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant) }
                        Text(money(net,c),fontWeight=FontWeight.Bold,color=if(net>=0)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                    }
                    Canvas(modifier=Modifier.fillMaxWidth().height(12.dp)) {
                        val w=size.width
                        drawRoundRect(color=trackColor,cornerRadius=androidx.compose.ui.geometry.CornerRadius(20f),size=androidx.compose.ui.geometry.Size(w,size.height))
                        if(income>0) drawRoundRect(color=flowColor,cornerRadius=androidx.compose.ui.geometry.CornerRadius(20f),size=androidx.compose.ui.geometry.Size(w*spendRate.toFloat(),size.height))
                    }
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Расходовано ${(spendRate*100).toInt()}%",style=MaterialTheme.typography.labelSmall);Text("Осталось ${((1-spendRate)*100).toInt()}%",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)}
                }
            }
        }
        item {
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                    Column {
                        Text("Счета",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                        Text("${visible.size} активных счетов",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(onClick=onAddAccount,shape=RoundedCornerShape(14.dp)) {
                        Text("+ Добавить счёт",fontWeight=FontWeight.Bold)
                    }
                }
                LazyRow(horizontalArrangement=Arrangement.spacedBy(10.dp)){item{FilterChip(selected==null,{pick(null)},label={Text("Все счета")})};items(visible){a->FilterChip(selected==a.name,{pick(a.name)},label={Text(a.name)})}}
            }
        }
        item {
            LazyRow(horizontalArrangement=Arrangement.spacedBy(12.dp)){
                items(visible){a->
                    Card(modifier=Modifier.width(210.dp),shape=RoundedCornerShape(22.dp),elevation=CardDefaults.cardElevation(6.dp),colors=CardDefaults.cardColors(containerColor=uiColor(a.iconColor).copy(alpha=.92f))){
                        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(Color.White.copy(.16f)),contentAlignment=Alignment.Center){Text(iconText(a.icon),color=Color.White,fontWeight=FontWeight.Bold)};Text(a.currency,color=Color.White.copy(.78f),style=MaterialTheme.typography.labelSmall)}
                            Text(a.name,color=Color.White.copy(.82f),style=MaterialTheme.typography.bodySmall)
                            Text(money(conv(a.balance,a.currency,c,auto,r),c),color=Color.White,fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.titleLarge)
                            Text(a.type,color=Color.White.copy(.68f),style=MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                item {
                    Card(
                        modifier=Modifier.width(210.dp).height(156.dp).clickable(onClick=onAddAccount),
                        shape=RoundedCornerShape(22.dp),
                        border=BorderStroke(1.dp,MaterialTheme.colorScheme.primary.copy(alpha=.45f)),
                        colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer.copy(alpha=.45f))
                    ) {
                        Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally) {
                            Box(Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),contentAlignment=Alignment.Center) {
                                Text("+",color=MaterialTheme.colorScheme.onPrimary,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
                            }
                            Spacer(Modifier.height(10.dp))
                            Text("Добавить счёт",fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onSurface)
                            Text("Новый счёт или карта",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(4.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Бюджеты", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text(if (budgets.isEmpty()) "Контроль расходов" else "${budgets.size} активных лимитов", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = onOpenBudgets) { Text("Все бюджеты") }
                    }
                    if (budgets.isEmpty()) {
                        Text("Пока нет бюджетов. Создайте лимит во вкладке «Бюджеты», и здесь появятся потраченная сумма и остаток.", style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(onClick = onOpenBudgets, modifier = Modifier.fillMaxWidth()) { Text("Создать бюджет") }
                    } else {
                        budgets.take(3).forEach { budget ->
                            val spent = budgetSpent(budget, transactions, auto, r)
                            val spentInDisplayCurrency = conv(spent, budget.currency, c, auto, r)
                            val remaining = budget.limit - spent
                            val ratio = if (budget.limit > 0.0) (spent / budget.limit).coerceAtLeast(0.0) else 0.0
                            val statusColor = when {
                                ratio >= 1.0 -> MaterialTheme.colorScheme.error
                                ratio >= 0.8 -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.primary
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(budget.name, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text("${(ratio * 100).toInt()}%", color = statusColor, style = MaterialTheme.typography.labelLarge)
                                }
                                LinearProgressIndicator(progress = { ratio.toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(7.dp), color = statusColor)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Потрачено ${money(spentInDisplayCurrency, c)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(if (remaining >= 0.0) "Остаток ${money(conv(remaining, budget.currency, c, auto, r), c)}" else "Превышение ${money(conv(-remaining, budget.currency, c, auto, r), c)}", style = MaterialTheme.typography.bodySmall, color = if (remaining < 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        if (budgets.size > 3) Text("И ещё ${budgets.size - 3}…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item { VoiceInputCard(accounts, categories, onVoiceTransaction) }
        item { Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){MetricCard("Доступно",money(selectedBalance,c),MaterialTheme.colorScheme.primary,Modifier.weight(1f));MetricCard("Чистый поток",money(net,c),if(net>=0)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,Modifier.weight(1f))} }
    }
}

@Composable
private fun PremiumEmptyState(
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    symbol: String = "✦"
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    symbol,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            if (actionLabel != null && onAction != null) {
                FilledTonalButton(onClick = onAction) { Text(actionLabel) }
            }
        }
    }
}

@Composable
private fun MetricCard(title: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(3.dp)) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, fontWeight = FontWeight.ExtraBold, color = accent, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }
    }
}

@Composable
private fun Operations(
    ts: List<Transaction>, accounts: List<Account>, filter: String?, setFilter: (String?) -> Unit,
    add: () -> Unit, remove: (Transaction) -> Unit, edit: (Transaction) -> Unit, c: String, auto: Boolean, r: Map<String, Double>,
    search: String, setSearch: (String) -> Unit, tagSearch: String, setTagSearch: (String) -> Unit,
    newest: Boolean, setNewest: (Boolean) -> Unit, typeFilter: String, setTypeFilter: (String) -> Unit,
    categoryFilter: String, setCategoryFilter: (String) -> Unit, fromDate: String, setFromDate: (String) -> Unit,
    toDate: String, setToDate: (String) -> Unit, categories: List<String>, repeat: (Transaction) -> Unit
) {
    var filtersOpen by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Card(shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(2.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricCard("Доходы", money(ts.filter { it.income && it.operationType != "transfer" }.sumOf { conv(it.amount, it.currency, c, auto, r) }, c), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                MetricCard("Расходы", money(ts.filter { !it.income && it.operationType != "transfer" }.sumOf { conv(it.amount, it.currency, c, auto, r) }, c), MaterialTheme.colorScheme.error, Modifier.weight(1f))
                MetricCard("Операций", ts.size.toString(), MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)),
            elevation = CardDefaults.cardElevation(1.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("VIP FINANCE  •  ACTIVITY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.0.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Операции", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text("${ts.size} операций в выборке", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(filtersOpen, { filtersOpen = !filtersOpen }, label = { Text(if (filtersOpen) "Скрыть" else "Фильтры") })
                        FilledTonalButton(onClick = add, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) { Text("+ Добавить") }
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            listOf("Все", "Доход", "Расход", "Перевод").forEach { kind ->
                FilterChip(
                    selected = typeFilter == kind,
                    onClick = { setTypeFilter(kind) },
                    label = { Text(kind) }
                )
            }
        }
        if (filtersOpen) {
            Card(Modifier.fillMaxWidth(), shape=RoundedCornerShape(20.dp), elevation=CardDefaults.cardElevation(2.dp)) {
                Column(
                    Modifier.fillMaxWidth().padding(12.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement=Arrangement.spacedBy(8.dp)
                ) {
        OutlinedTextField(search,setSearch,label={Text("Поиск операций")},singleLine=true,modifier=Modifier.fillMaxWidth())
        OutlinedTextField(tagSearch,setTagSearch,label={Text("Поиск по тегу")},placeholder={Text("например: Авто")},singleLine=true,modifier=Modifier.fillMaxWidth())
        Text("Счёт",fontWeight=FontWeight.SemiBold)
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){FilterChip(filter==null,{setFilter(null)},label={Text("Все")});accounts.forEach{a->FilterChip(filter==a.name,{setFilter(a.name)},label={Text(a.name)})}}
        Text("Категория",fontWeight=FontWeight.SemiBold)
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){FilterChip(categoryFilter=="Все",{setCategoryFilter("Все")},label={Text("Все")});categories.distinct().forEach{v->FilterChip(categoryFilter==v,{setCategoryFilter(v)},label={Text(v)})}}
        Text("Период",fontWeight=FontWeight.SemiBold)
        Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){OutlinedTextField(fromDate,setFromDate,label={Text("С даты")},placeholder={Text("дд.мм.гггг")},modifier=Modifier.weight(1f),singleLine=true);OutlinedTextField(toDate,setToDate,label={Text("По дату")},placeholder={Text("дд.мм.гггг")},modifier=Modifier.weight(1f),singleLine=true)}
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){
            val today=Calendar.getInstance()
            val fmt=SimpleDateFormat("dd.MM.yyyy",Locale.getDefault())
            FilterChip(fromDate==fmt.format(today.time)&&toDate==fmt.format(today.time),{val d=fmt.format(today.time);setFromDate(d);setToDate(d)},label={Text("Сегодня")})
            FilterChip(fromDate==fmt.format(Calendar.getInstance().apply{add(Calendar.DAY_OF_YEAR,-6)}.time),{val start=Calendar.getInstance().apply{add(Calendar.DAY_OF_YEAR,-6)};setFromDate(fmt.format(start.time));setToDate(fmt.format(today.time))},label={Text("7 дней")})
            FilterChip(fromDate==fmt.format(Calendar.getInstance().apply{set(Calendar.DAY_OF_MONTH,1)}.time),{val start=Calendar.getInstance().apply{set(Calendar.DAY_OF_MONTH,1)};setFromDate(fmt.format(start.time));setToDate(fmt.format(today.time))},label={Text("Месяц")})
            TextButton(onClick={setFromDate("");setToDate("");setTagSearch("");setTypeFilter("Все");setCategoryFilter("Все");setFilter(null)}){Text("Сбросить")}}
        Row(verticalAlignment=Alignment.CenterVertically){Text("Сначала новые",Modifier.weight(1f));Switch(newest,setNewest)}
                }
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("Последние операции", style=MaterialTheme.typography.titleMedium, fontWeight=FontWeight.Bold)
            Text(if (newest) "Новые сверху" else "Старые сверху", style=MaterialTheme.typography.labelSmall, color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            verticalArrangement=Arrangement.spacedBy(8.dp),
            contentPadding=PaddingValues(bottom=8.dp)
        ){
            val ordered=if(newest)ts.sortedByDescending{it.timestamp}else ts.sortedBy{it.timestamp}
            if (ordered.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                                Text(
                                    if (ts.isEmpty() && (search.isNotBlank() || tagSearch.isNotBlank() || typeFilter != "Все" || categoryFilter != "Все" || filter != null || fromDate.isNotBlank() || toDate.isNotBlank())) "⌕" else "↔",
                                    modifier = Modifier.padding(14.dp),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            val filteredOut = search.isNotBlank() || tagSearch.isNotBlank() || typeFilter != "Все" || categoryFilter != "Все" || filter != null || fromDate.isNotBlank() || toDate.isNotBlank()
                            Text(if (filteredOut) "Ничего не найдено" else "Операций пока нет", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                if (filteredOut) "Измените фильтры или сбросьте их, чтобы увидеть операции." else "Добавьте первую операцию — доход или расход.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            if (filteredOut) {
                                OutlinedButton(onClick = {
                                    setSearch("")
                                    setTagSearch("")
                                    setTypeFilter("Все")
                                    setCategoryFilter("Все")
                                    setFilter(null)
                                    setFromDate("")
                                    setToDate("")
                                }) { Text("Сбросить фильтры") }
                            } else {
                                Button(onClick = add) { Text("+ Добавить расход") }
                            }
                        }
                    }
                }
            }
            itemsIndexed(ordered){index,t->
                val day=SimpleDateFormat("dd MMMM yyyy",Locale.getDefault()).format(Date(t.timestamp))
                val previousDay=ordered.getOrNull(index-1)?.let{SimpleDateFormat("dd MMMM yyyy",Locale.getDefault()).format(Date(it.timestamp))}
                Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
                    if(index==0||day!=previousDay) Text(day.replaceFirstChar{it.uppercase()},style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary,modifier=Modifier.padding(top=4.dp))
                val transfer=t.operationType=="transfer"
                Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=if(transfer)MaterialTheme.colorScheme.secondaryContainer.copy(.45f)else if(t.income)MaterialTheme.colorScheme.primaryContainer.copy(.42f)else MaterialTheme.colorScheme.surface)){
                    Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically){
                        Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(if(transfer)MaterialTheme.colorScheme.secondaryContainer else if(t.income)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer),contentAlignment=Alignment.Center){Text(if(transfer)"⇄"else if(t.income)"↗"else"↘",color=if(transfer)MaterialTheme.colorScheme.secondary else if(t.income)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,fontWeight=FontWeight.Bold)}
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)){Text(t.title,fontWeight=FontWeight.SemiBold);Text(if(transfer)"${t.accountName} → ${t.toAccountName}" else "${t.category} • ${t.accountName}",style=MaterialTheme.typography.bodySmall);if(t.tags.isNotBlank())Text("🏷 ${t.tags}",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary);if(t.note.isNotBlank())Text(t.note,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant);Text(SimpleDateFormat("dd.MM.yyyy HH:mm",Locale.getDefault()).format(Date(t.timestamp)),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant);if(t.repeat!="Не повторять")Text("↻ ${t.repeat}",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.primary)}
                        Column(horizontalAlignment=Alignment.End){Text((if(transfer)"⇄"else if(t.income)"+"else"−")+" "+money(conv(t.amount,t.currency,c,auto,r),c),fontWeight=FontWeight.Bold,color=if(transfer)MaterialTheme.colorScheme.secondary else if(t.income)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error);Row{
                            if(!transfer) TextButton(onClick={edit(t)}){Text("Изменить")}
                            TextButton(onClick={repeat(t)}){Text("Повторить")}
                            TextButton(onClick={remove(t)}){Text("Удалить")}
                        }}
                    }
                }
            }
        }
    }
    }
}
@Composable
private fun Categories(
    items: List<Category>,
    add: (String) -> Unit,
    edit: (Category) -> Unit,
    remove: (Category) -> Unit
) {
    var selectedKind by remember { mutableStateOf("expense") }
    var query by remember { mutableStateOf("") }
    val allKindItems = items.filter { it.kind == selectedKind }
    val visibleItems = allKindItems.filter { categoryMatchesQuery(it, query) }
        .sortedBy { it.name.lowercase(Locale.getDefault()) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Категории", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Найдите нужную за пару секунд", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalButton(onClick = { add(selectedKind) }) { Text("+ Добавить") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = selectedKind == "expense", onClick = { selectedKind = "expense"; query = "" }, label = { Text("Расходы (" + items.count { it.kind == "expense" } + ")") }, modifier = Modifier.weight(1f))
            FilterChip(selected = selectedKind == "income", onClick = { selectedKind = "income"; query = "" }, label = { Text("Доходы (" + items.count { it.kind == "income" } + ")") }, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            label = { Text("Поиск категории") },
            placeholder = { Text("Например: бензин, еда, зарплата…") },
            leadingIcon = { Text("⌕", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary) },
            trailingIcon = { if (query.isNotBlank()) TextButton(onClick = { query = "" }) { Text("Очистить") } }
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (query.isBlank()) "Все категории" else "Результаты поиска", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text("${visibleItems.size} из ${allKindItems.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (visibleItems.isEmpty()) {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (allKindItems.isEmpty()) "Категорий пока нет" else "Ничего не найдено", fontWeight = FontWeight.SemiBold)
                    Text(if (allKindItems.isEmpty()) "Добавьте первую категорию." else "Попробуйте другое слово или часть названия.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (allKindItems.isEmpty()) Button(onClick = { add(selectedKind) }) { Text("Добавить категорию") }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                itemsIndexed(visibleItems, key = { _, c0 -> "${c0.kind}:${c0.id}" }) { _, c0 ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(19.dp)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(uiColor(c0.color)), contentAlignment = Alignment.Center) {
                                Text(iconText(c0.icon), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(c0.name, fontWeight = FontWeight.SemiBold)
                                Text(if (c0.kind == "income") "Источник дохода" else "Статья расхода", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { edit(c0) }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Изменить") }
                            TextButton(onClick = { remove(c0) }, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("Удалить") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Accounts(
    items: List<Account>, transactions: List<Transaction>, c: String, auto: Boolean, r: Map<String, Double>,
    add: () -> Unit, edit: (Account) -> Unit, remove: (Account) -> Unit, select: (String) -> Unit,
    toggle: (String) -> Unit, transfer: (Account) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("Все") }
    var sortBy by remember { mutableStateOf("Название") }
    val visible = items.filter { !it.hidden }
    val total = visible.sumOf { conv(it.balance, it.currency, c, auto, r) }
    val accountCount = visible.count { it.type != "Карта" }
    val cardCount = visible.count { it.type == "Карта" }
    val shown = items.filter { account ->
        val matchesQuery = query.isBlank() || account.name.contains(query, true) || account.type.contains(query, true) || account.currency.contains(query, true)
        val matchesType = when (typeFilter) {
            "Счета" -> account.type == "Счёт" && !account.hidden
            "Карты" -> account.type == "Карта" && !account.hidden
            "Наличные" -> account.type == "Наличные" && !account.hidden
            "Скрытые" -> account.hidden
            else -> !account.hidden
        }
        matchesQuery && matchesType
    }.let { list -> when (sortBy) {
        "Баланс ↓" -> list.sortedByDescending { conv(it.balance, it.currency, c, auto, r) }
        "Баланс ↑" -> list.sortedBy { conv(it.balance, it.currency, c, auto, r) }
        else -> list.sortedBy { it.name.lowercase(Locale.getDefault()) }
    } }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Счета и карты", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("${visible.size} активных • ${items.count { it.hidden }} скрытых", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FilledTonalButton(onClick = add) { Text("+ Добавить") }
            }
        }
        item {
            Card(shape = RoundedCornerShape(26.dp), elevation = CardDefaults.cardElevation(5.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Общий доступный баланс", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(money(total, c), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(Modifier.weight(1f), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Column(Modifier.padding(11.dp)) { Text("Счета", style = MaterialTheme.typography.labelMedium); Text(accountCount.toString(), fontWeight = FontWeight.Bold) }
                        }
                        Surface(Modifier.weight(1f), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Column(Modifier.padding(11.dp)) { Text("Карты", style = MaterialTheme.typography.labelMedium); Text(cardCount.toString(), fontWeight = FontWeight.Bold) }
                        }
                    }
                    Text("Скрытые объекты не входят в общий баланс. Нажмите «Изменить», чтобы поправить баланс, валюту или оформление.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Поиск счёта или карты") }, leadingIcon = { Text("⌕") }, trailingIcon = { if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text("Очистить") } })
        }
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Все", "Счета", "Карты", "Наличные", "Скрытые").forEach { type ->
                    FilterChip(selected = typeFilter == type, onClick = { typeFilter = type }, label = { Text(type) })
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("${shown.size} объектов", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Название", "Баланс ↓", "Баланс ↑").forEach { sort ->
                        if (sortBy == sort) {
                            Text(sort, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(6.dp))
                        } else {
                            TextButton(onClick = { sortBy = sort }, contentPadding = PaddingValues(horizontal = 5.dp, vertical = 0.dp)) { Text(sort, style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                }
            }
        }
        if (shown.isEmpty()) item {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (items.isEmpty()) "Счетов пока нет" else "Ничего не найдено", fontWeight = FontWeight.SemiBold)
                    Text(if (items.isEmpty()) "Добавьте счёт, банковскую карту или наличные." else "Измените поиск или фильтр.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (items.isEmpty()) Button(onClick = add) { Text("Добавить первый счёт") }
                }
            }
        }
        items(shown, key = { it.name }) { account ->
            val converted = conv(account.balance, account.currency, c, auto, r)
            val usedByTransactions = transactions.any { it.accountName == account.name || it.toAccountName == account.name }
            ElevatedCard(modifier = Modifier.fillMaxWidth(), elevation = CardDefaults.elevatedCardElevation(3.dp), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth().clickable { select(account.name) }, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(50.dp).clip(RoundedCornerShape(16.dp)).background(uiColor(account.iconColor)), contentAlignment = Alignment.Center) {
                                Text(iconText(account.icon), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(account.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text(account.type + " • " + account.currency + if (account.hidden) " • Скрыт" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(money(account.balance, account.currency), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if (account.balance >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                            if (account.currency != c && auto) Text("≈ " + money(converted, c), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { edit(account) }, contentPadding = PaddingValues(horizontal = 7.dp)) { Text("Изменить") }
                        TextButton(onClick = { transfer(account) }, enabled = items.count { it.name != account.name } > 0, contentPadding = PaddingValues(horizontal = 7.dp)) { Text("Перевод") }
                        TextButton(onClick = { toggle(account.name) }, contentPadding = PaddingValues(horizontal = 7.dp)) { Text(if (account.hidden) "Показать" else "Скрыть") }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { remove(account) }, enabled = !usedByTransactions, contentPadding = PaddingValues(horizontal = 7.dp)) { Text("Удалить") }
                    }
                    if (usedByTransactions) Text("Есть связанные операции — удалить нельзя, но можно скрыть.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            OutlinedButton(onClick = add, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Text("+ Создать ещё один счёт или карту")
            }
        }
    }
}
@Composable
private fun Analytics(tx: List<Transaction>, c: String, auto: Boolean, r: Map<String, Double>) {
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
private fun startOfDay(c: Calendar): Calendar = (c.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
private fun endOfDay(c: Calendar): Calendar = (c.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999) }
private fun daysAgoStart(days: Int): Calendar = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -days); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
private fun parseDateStart(s: String): Long? = runCatching { SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).apply { isLenient = false }.parse(s)?.let { startOfDay(Calendar.getInstance().apply { time = it }).timeInMillis } }.getOrNull()
private fun parseDateEnd(s: String): Long? = runCatching { SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).apply { isLenient = false }.parse(s)?.let { endOfDay(Calendar.getInstance().apply { time = it }).timeInMillis } }.getOrNull()
@Composable
private fun Converter(c:String,r:Map<String,Double>,loading:Boolean,rateTime:Long){
 var amount by remember{mutableStateOf("")};var from by remember{mutableStateOf(c)};var to by remember{mutableStateOf(if(c=="EUR")"GBP" else "EUR")};val v=amount.replace(',','.').toDoubleOrNull();val out=v?.let{ExchangeRates.convert(it,from,to,r)}
 Text("Конвертер",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
 Text("Рубль России и белорусский рубль участвуют в конвертации и получают ежедневные котировки ЦБ РФ.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
 Spacer(Modifier.height(6.dp))
 OutlinedTextField(amount,{amount=it},label={Text("Сумма")},modifier=Modifier.fillMaxWidth())
 Text("Из",fontWeight=FontWeight.SemiBold)
 Row(modifier=Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){currencies.forEach{x->FilterChip(from==x,{from=x},label={Text(currencyLabel(x))})}}
 Text("В",fontWeight=FontWeight.SemiBold)
 Row(modifier=Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){currencies.forEach{x->FilterChip(to==x,{to=x},label={Text(currencyLabel(x))})}}
 if(loading)Text("Обновляю курсы…")
 if(rateTime>0L&&!loading)Text("Курсы обновлены: "+SimpleDateFormat("dd.MM.yyyy HH:mm",Locale.getDefault()).format(Date(rateTime)),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
 if(out!=null)Text(money(out,to),style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
 Text("Источник: ЦБ РФ для RUB/BYN и поддерживаемых валют; ECB — резервный источник.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SmartCalendar(
    tx: List<Transaction>,
    reminders: List<Reminder>,
    goals: List<Goal>,
    budgets: List<Budget>,
    debts: List<Debt>,
    accounts: List<Account>,
    c: String,
    auto: Boolean,
    rates: Map<String, Double>,
    addExpense: () -> Unit,
    addIncome: () -> Unit,
    addReminder: () -> Unit
) {
    var monthOffset by remember { mutableStateOf(0) }
    var selectedDay by remember { mutableStateOf<Int?>(null) }
    var mode by remember { mutableStateOf("Месяц") }
    val month = Calendar.getInstance().apply { add(Calendar.MONTH, monthOffset); set(Calendar.DAY_OF_MONTH, 1) }
    val year = month.get(Calendar.YEAR)
    val monthIndex = month.get(Calendar.MONTH)
    val monthName = SimpleDateFormat("LLLL yyyy", Locale.getDefault()).format(month.time).replaceFirstChar { it.uppercase() }
    val firstWeekDay = (month.get(Calendar.DAY_OF_WEEK) + 5) % 7
    val daysInMonth = month.getActualMaximum(Calendar.DAY_OF_MONTH)
    val cells = ((firstWeekDay + daysInMonth + 6) / 7) * 7
    val start = startOfDay(month).timeInMillis
    val end = endOfDay(Calendar.getInstance().apply { set(Calendar.YEAR,year); set(Calendar.MONTH,monthIndex); set(Calendar.DAY_OF_MONTH,daysInMonth) }).timeInMillis
    val now = System.currentTimeMillis()
    val monthTx = tx.filter { it.operationType != "transfer" && it.timestamp in start..end }
    val actualMonthTx = monthTx.filter { it.timestamp <= now }
    val income = actualMonthTx.filter { it.income }.sumOf { conv(it.amount,it.currency,c,auto,rates) }
    val expense = actualMonthTx.filter { !it.income }.sumOf { conv(it.amount,it.currency,c,auto,rates) }
    val net = income - expense
    val dayTx = monthTx.groupBy { Calendar.getInstance().apply { timeInMillis=it.timestamp }.get(Calendar.DAY_OF_MONTH) }
    val goalDeadlines = goals.mapNotNull { g ->
        val date = runCatching { SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).parse(g.deadline) }.getOrNull() ?: return@mapNotNull null
        val x = Calendar.getInstance().apply { time = date }
        if (x.get(Calendar.YEAR) == year && x.get(Calendar.MONTH) == monthIndex) x.get(Calendar.DAY_OF_MONTH) to g else null
    }.groupBy({ it.first }, { it.second })
    val dayRem = reminders.groupBy {
        runCatching {
            SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).parse(it.date)?.let { d ->
                Calendar.getInstance().apply { time=d }.let { x -> if(x.get(Calendar.YEAR)==year && x.get(Calendar.MONTH)==monthIndex) x.get(Calendar.DAY_OF_MONTH) else -1 }
            } ?: -1
        }.getOrDefault(-1)
    }
    fun parseCalendarDate(value: String): Calendar? = runCatching { SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).apply { isLenient = false }.parse(value)?.let { parsed -> Calendar.getInstance().apply { time = parsed; set(Calendar.HOUR_OF_DAY,0); set(Calendar.MINUTE,0); set(Calendar.SECOND,0); set(Calendar.MILLISECOND,0) } } }.getOrNull()
    val debtDeadlines = debts.filter { it.dueDate.isNotBlank() && it.amount > it.paid }.mapNotNull { debt -> val date=parseCalendarDate(debt.dueDate) ?: return@mapNotNull null; if(date.get(Calendar.YEAR)==year && date.get(Calendar.MONTH)==monthIndex) date.get(Calendar.DAY_OF_MONTH) to debt else null }.groupBy({it.first},{it.second})
    val selected = selectedDay?.let { dayTx[it].orEmpty() }.orEmpty()
    val selectedReminders = selectedDay?.let { dayRem[it].orEmpty() }.orEmpty()
    val selectedGoals = selectedDay?.let { goalDeadlines[it].orEmpty() }.orEmpty()
    val selectedDebts = selectedDay?.let { debtDeadlines[it].orEmpty() }.orEmpty()
    val today = Calendar.getInstance()
    val elapsedDays = if(year==today.get(Calendar.YEAR)&&monthIndex==today.get(Calendar.MONTH)) today.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1) else if(start>now) 0 else daysInMonth
    val daysRemaining = if(elapsedDays==0) daysInMonth else (daysInMonth-elapsedDays).coerceAtLeast(0)
    val avgDailyExpense = if(elapsedDays>0) expense/elapsedDays.toDouble() else 0.0
    val avgDailyIncome = if(elapsedDays>0) income/elapsedDays.toDouble() else 0.0
    val forecast30 = (avgDailyIncome-avgDailyExpense)*30.0
    val forecastRemaining = (avgDailyIncome-avgDailyExpense)*daysRemaining
    val visibleBalance = accounts.filter{!it.hidden}.sumOf{conv(it.balance,it.currency,c,auto,rates)}
    val recurring = tx.filter { it.repeat.isNotBlank() && it.repeat != "Не повторять" }.sortedByDescending { it.timestamp }.take(12)
    val upcoming = reminders.filter { !it.done }.sortedBy { parseCalendarDate(it.date)?.timeInMillis ?: Long.MAX_VALUE }.take(12)
    val upcomingGoals = goals.filter { it.deadline.isNotBlank() && !((it.saved >= it.target) && it.target > 0) }.sortedBy { parseCalendarDate(it.deadline)?.timeInMillis ?: Long.MAX_VALUE }.take(12)
    val monthBudgetRows = budgets.filter { it.period == "Месяц" || it.period.isBlank() }.map { budget -> val spent=actualMonthTx.asSequence().filter{!it.income && it.timestamp>=start && it.timestamp<=now}.filter{budget.category.isBlank()||it.category==budget.category}.filter{budget.accountName.isBlank()||it.accountName==budget.accountName}.sumOf{conv(it.amount,it.currency,budget.currency,auto,rates)}; Triple(budget,spent,if(budget.limit>0)spent/budget.limit else 0.0) }
    val recurringForecast = recurring.sumOf { t -> var next=nextRecurringTimestamp(t.timestamp,t.repeat); var sum=0.0; var guard=0; while(next!=Long.MAX_VALUE && next<=end && guard++<120){if(next>now)sum+=(if(t.income)1 else -1)*conv(t.amount,t.currency,c,auto,rates);val newer=nextRecurringTimestamp(next,t.repeat);if(newer<=next)break;next=newer};sum }
    val reminderForecast = upcoming.mapNotNull { r0 -> val date=parseCalendarDate(r0.date)?.timeInMillis ?: return@mapNotNull null; if(date>now&&date<=end&&r0.amount>0)-r0.amount else null }.sum()
    val debtForecast = debts.mapNotNull { debt -> val date=parseCalendarDate(debt.dueDate)?.timeInMillis ?: return@mapNotNull null; if(date>now&&date<=end&&debt.outstanding()>0){(if(debt.mine)-1 else 1)*conv(debt.outstanding(),"RUB",c,auto,rates)}else null }.sum()
    val projectedEndBalance = visibleBalance + forecastRemaining + recurringForecast + reminderForecast + debtForecast
    fun dayLabel(day:Int):String = SimpleDateFormat("EEEE, d MMMM",Locale.getDefault()).format(Calendar.getInstance().apply{set(year,monthIndex,day)}.time).replaceFirstChar{it.uppercase()}
    LazyColumn(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(26.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer),elevation=CardDefaults.cardElevation(2.dp)) {
                Column(Modifier.fillMaxWidth().padding(horizontal=16.dp, vertical=14.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                            Text("ОТКРЫТЫЙ МЕСЯЦ",style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(monthName,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.ExtraBold,color=MaterialTheme.colorScheme.onPrimaryContainer,maxLines=1)
                            Text("Проведите по календарю влево или вправо",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha=0.78f))
                        }
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                            FilledTonalIconButton(onClick={monthOffset--;selectedDay=null},modifier=Modifier.size(44.dp)){Text("‹",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)}
                            FilledTonalIconButton(onClick={monthOffset++;selectedDay=null},modifier=Modifier.size(44.dp)){Text("›",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)}
                        }
                    }
                    if(monthOffset!=0) {
                        OutlinedButton(onClick={monthOffset=0;selectedDay=Calendar.getInstance().get(Calendar.DAY_OF_MONTH)},modifier=Modifier.fillMaxWidth()) {
                            Text("Вернуться к текущему месяцу")
                        }
                    } else {
                        Text("Сейчас открыт текущий месяц",style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){ listOf("Месяц","События","Прогноз").forEach{x->FilterChip(mode==x,{mode=x},label={Text(x,fontWeight=FontWeight.SemiBold)})} }
        }
        if(mode=="Месяц"){
            item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)){MetricCard("Доходы",money(income,c),MaterialTheme.colorScheme.primary,Modifier.weight(1f));MetricCard("Расходы",money(expense,c),MaterialTheme.colorScheme.error,Modifier.weight(1f));MetricCard("Итог",money(net,c),if(net>=0)MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,Modifier.weight(1f))}}
            item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс").forEach{Text(it,Modifier.weight(1f),textAlign=TextAlign.Center,style=MaterialTheme.typography.labelSmall)}}}
            item{
                Column(Modifier.fillMaxWidth().pointerInput(monthOffset){var dragTotal=0f;detectHorizontalDragGestures(onHorizontalDrag={_,amount->dragTotal+=amount},onDragEnd={if(dragTotal < -60f){monthOffset++;selectedDay=null}else if(dragTotal > 60f){monthOffset--;selectedDay=null};dragTotal=0f},onDragCancel={dragTotal=0f})},verticalArrangement=Arrangement.spacedBy(4.dp)){for(row in 0 until cells/7){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){for(col in 0 until 7){val index=row*7+col;val day=index-firstWeekDay+1;if(day in 1..daysInMonth){val items=dayTx[day].orEmpty();val di=items.filter{it.income}.sumOf{conv(it.amount,it.currency,c,auto,rates)};val de=items.filter{!it.income}.sumOf{conv(it.amount,it.currency,c,auto,rates)};val rc=dayRem[day]?.size?:0;val gc=goalDeadlines[day]?.size?:0;val dc=debtDeadlines[day]?.size?:0;Card(onClick={selectedDay=day},modifier=Modifier.weight(1f).height(82.dp),shape=RoundedCornerShape(12.dp),colors=CardDefaults.cardColors(containerColor=if(selectedDay==day)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)){Column(Modifier.fillMaxSize().padding(4.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(1.dp)){Text(day.toString(),fontWeight=FontWeight.Bold);Row(horizontalArrangement=Arrangement.spacedBy(3.dp),verticalAlignment=Alignment.CenterVertically){if(di>0)Box(Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary));if(de>0)Box(Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error));if(rc>0)Box(Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiary));if(gc>0)Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF8E24AA)));if(dc>0)Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFFB8C00)))};if(di>0)Text("+"+money(di,c),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary,maxLines=1);if(de>0)Text("-"+money(de,c),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.error,maxLines=1)}}}else Spacer(Modifier.weight(1f).height(78.dp))}}}}
            }
            if(selectedDay!=null)item{
                Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(24.dp),elevation=CardDefaults.cardElevation(4.dp)){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                    Text(dayLabel(selectedDay!!),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                    val di=selected.filter{it.income}.sumOf{conv(it.amount,it.currency,c,auto,rates)};val de=selected.filter{!it.income}.sumOf{conv(it.amount,it.currency,c,auto,rates)}
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){MetricCard("Доход",money(di,c),MaterialTheme.colorScheme.primary,Modifier.weight(1f));MetricCard("Расход",money(de,c),MaterialTheme.colorScheme.error,Modifier.weight(1f))}
                    Text("Итог дня: "+money(di-de,c),fontWeight=FontWeight.Bold)
                    selected.forEach{t->Row(Modifier.fillMaxWidth(),Arrangement.SpaceBetween){Column(Modifier.weight(1f)){Text(t.title,fontWeight=FontWeight.SemiBold);Text(t.category,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)};Text((if(t.income)"+" else "-")+money(conv(t.amount,t.currency,c,auto,rates),c),color=if(t.income)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,fontWeight=FontWeight.Bold)}}
                    selectedReminders.forEach{Text("⏰ "+it.title,color=MaterialTheme.colorScheme.tertiary,fontWeight=FontWeight.SemiBold)}
                    selectedGoals.forEach{Text("🎯 Цель: "+it.name+" • осталось "+money((it.target-it.saved).coerceAtLeast(0.0),it.currency),color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.SemiBold)}
                    selectedDebts.forEach{d0->Text("💳 "+(if(d0.mine)"Вернуть долг: " else "Ожидается возврат: ")+d0.person+" • "+money((d0.amount-d0.paid).coerceAtLeast(0.0),"RUB"),color=Color(0xFFFB8C00),fontWeight=FontWeight.SemiBold)}
                    if(selected.isEmpty()&&selectedReminders.isEmpty()&&selectedGoals.isEmpty()&&selectedDebts.isEmpty())Text("На этот день ничего не запланировано.",style=MaterialTheme.typography.bodySmall)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){OutlinedButton(addExpense,Modifier.weight(1f)){Text("− Расход")};OutlinedButton(addIncome,Modifier.weight(1f)){Text("+ Доход")};OutlinedButton(addReminder,Modifier.weight(1f)){Text("⏰")}}
                }}
            }
        }
        if(mode=="События"){
            item{Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(24.dp),elevation=CardDefaults.cardElevation(4.dp)){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){Text("Ближайшие события",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);if(upcoming.isEmpty())Text("Активных напоминаний нет.",style=MaterialTheme.typography.bodySmall);upcomingGoals.forEach{g0->Row(Modifier.fillMaxWidth(),Arrangement.SpaceBetween){Column(Modifier.weight(1f)){Text("🎯 "+g0.name,fontWeight=FontWeight.SemiBold);Text("Цель • "+money((g0.target-g0.saved).coerceAtLeast(0.0),g0.currency),style=MaterialTheme.typography.labelSmall)};Text(g0.deadline,style=MaterialTheme.typography.bodySmall)}};upcoming.forEach{r0->Row(Modifier.fillMaxWidth(),Arrangement.SpaceBetween){Column(Modifier.weight(1f)){Text(r0.title,fontWeight=FontWeight.SemiBold);Text(r0.repeat,style=MaterialTheme.typography.labelSmall)};Text(r0.date,style=MaterialTheme.typography.bodySmall)}};FilledTonalButton(addReminder,Modifier.fillMaxWidth()){Text("+ Добавить напоминание")}}}}
            item{Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(24.dp)){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){Text("Регулярные операции",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);if(recurring.isEmpty())Text("Повторяющихся операций пока нет.",style=MaterialTheme.typography.bodySmall);recurring.forEach{t->Row(Modifier.fillMaxWidth(),Arrangement.SpaceBetween){Column(Modifier.weight(1f)){Text(t.title,fontWeight=FontWeight.SemiBold);Text(t.repeat+" • "+t.category,style=MaterialTheme.typography.labelSmall)};Text((if(t.income)"+" else "-")+money(conv(t.amount,t.currency,c,auto,rates),c),fontWeight=FontWeight.Bold,color=if(t.income)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)}}}}}
        }
        if(mode=="Прогноз"){
            item{Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(24.dp),elevation=CardDefaults.cardElevation(4.dp)){Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){Text("Прогноз до конца месяца",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text("Расчёт учитывает текущий баланс, средний темп операций и запланированные регулярные события.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant);Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){MetricCard("Доход/день",money(avgDailyIncome,c),MaterialTheme.colorScheme.primary,Modifier.weight(1f));MetricCard("Расход/день",money(avgDailyExpense,c),MaterialTheme.colorScheme.error,Modifier.weight(1f))};Text("Изменение до конца месяца: "+money(forecastRemaining+recurringForecast+reminderForecast+debtForecast,c),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold,color=if(forecastRemaining+recurringForecast+reminderForecast+debtForecast>=0)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error);Text("Прогнозный остаток: "+money(projectedEndBalance,c),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold,color=if(projectedEndBalance>=0)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error);Text("Текущий баланс: "+money(visibleBalance,c)+" • дней осталось: "+daysRemaining,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant);if(recurring.isNotEmpty()){Text("Регулярные операции",fontWeight=FontWeight.SemiBold);recurring.take(6).forEach{Text("• "+it.title+" — "+it.repeat+" — "+money(conv(it.amount,it.currency,c,auto,rates),c),style=MaterialTheme.typography.bodySmall)}}}}}
            item{Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(22.dp)){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){Text("Финансовые предупреждения",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold);Text(if(projectedEndBalance<0)"⚠️ Прогнозный остаток отрицательный: проверьте платежи и даты долгов." else "✓ По прогнозу баланс останется положительным.",color=if(projectedEndBalance<0)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,fontWeight=FontWeight.SemiBold);if(expense>income&&income>0)Text("Расходы уже превышают доходы за этот месяц.",color=MaterialTheme.colorScheme.error);if(upcoming.isNotEmpty())Text("Впереди "+upcoming.size+" активных напоминаний.",color=MaterialTheme.colorScheme.tertiary);if(debts.any{it.dueDate.isNotBlank()&&it.amount>it.paid})Text("Учтены долги с указанными датами возврата.",style=MaterialTheme.typography.bodySmall)}}}
        }
        if(monthBudgetRows.isNotEmpty()) item { Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(22.dp),elevation=CardDefaults.cardElevation(2.dp)){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){Text("Связь с бюджетом",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);monthBudgetRows.forEach{(budget,spent,ratio)->Column(verticalArrangement=Arrangement.spacedBy(5.dp)){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(budget.name,Modifier.weight(1f),fontWeight=FontWeight.SemiBold);Text(money(spent,budget.currency)+" / "+money(budget.limit,budget.currency),style=MaterialTheme.typography.labelMedium)};LinearProgressIndicator(progress={ratio.toFloat().coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth().height(6.dp),color=if(ratio>=1)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary);Text(if(ratio>=1)"Лимит превышен" else if(ratio>=0.8)"Внимание: использовано "+(ratio*100).toInt()+"% бюджета" else "Использовано "+(ratio*100).toInt()+"% бюджета",style=MaterialTheme.typography.labelSmall,color=if(ratio>=0.8)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)}}}}}
    }
}
private data class BudgetPeriodBounds(val start: Long, val end: Long)

private fun budgetPeriodBounds(period: String, now: Long = System.currentTimeMillis()): BudgetPeriodBounds {
    val start = Calendar.getInstance().apply { timeInMillis = now }
    start.set(Calendar.HOUR_OF_DAY, 0); start.set(Calendar.MINUTE, 0); start.set(Calendar.SECOND, 0); start.set(Calendar.MILLISECOND, 0)
    when (period) {
        "Неделя" -> start.add(Calendar.DAY_OF_MONTH, -6)
        "3 месяца" -> { start.set(Calendar.DAY_OF_MONTH, 1); start.add(Calendar.MONTH, -2) }
        "6 месяцев" -> { start.set(Calendar.DAY_OF_MONTH, 1); start.add(Calendar.MONTH, -5) }
        "Год" -> { start.set(Calendar.DAY_OF_YEAR, 1) }
        else -> start.set(Calendar.DAY_OF_MONTH, 1)
    }
    val end = Calendar.getInstance().apply { timeInMillis = start.timeInMillis }
    when (period) {
        "Неделя" -> end.add(Calendar.DAY_OF_MONTH, 7)
        "3 месяца" -> end.add(Calendar.MONTH, 3)
        "6 месяцев" -> end.add(Calendar.MONTH, 6)
        "Год" -> end.add(Calendar.YEAR, 1)
        else -> end.add(Calendar.MONTH, 1)
    }
    return BudgetPeriodBounds(start.timeInMillis, end.timeInMillis)
}

private fun budgetSpent(budget: Budget, transactions: List<Transaction>, auto: Boolean, rates: Map<String, Double>, now: Long = System.currentTimeMillis()): Double {
    val bounds = budgetPeriodBounds(budget.period, now)
    return transactions.asSequence()
        .filter { !it.income && it.operationType != "transfer" }
        .filter { it.timestamp <= now }
        .filter { it.timestamp >= bounds.start && it.timestamp < bounds.end }
        .filter { budget.category.isBlank() || it.category == budget.category }
        .filter { budget.accountName.isBlank() || it.accountName == budget.accountName }
        .sumOf { conv(it.amount, it.currency, budget.currency, auto, rates) }
}

private fun budgetHistoricalAverage(budget: Budget, transactions: List<Transaction>, auto: Boolean, rates: Map<String, Double>, now: Long = System.currentTimeMillis()): Double {
    val current = budgetPeriodBounds(budget.period, now)
    val historyStart = Calendar.getInstance().apply { timeInMillis = current.start }
    val periods = when (budget.period) { "Неделя" -> 12; "Месяц" -> 3; "3 месяца" -> 3; "6 месяцев" -> 2; "Год" -> 3; else -> 3 }
    when (budget.period) {
        "Неделя" -> historyStart.add(Calendar.DAY_OF_MONTH, -7 * periods)
        "Месяц" -> historyStart.add(Calendar.MONTH, -periods)
        "3 месяца" -> historyStart.add(Calendar.MONTH, -3 * periods)
        "6 месяцев" -> historyStart.add(Calendar.MONTH, -6 * periods)
        "Год" -> historyStart.add(Calendar.YEAR, -periods)
        else -> historyStart.add(Calendar.MONTH, -periods)
    }
    val total = transactions.asSequence()
        .filter { !it.income && it.operationType != "transfer" }
        .filter { it.timestamp <= now }
        .filter { it.timestamp >= historyStart.timeInMillis && it.timestamp < current.start }
        .filter { budget.category.isBlank() || it.category == budget.category }
        .filter { budget.accountName.isBlank() || it.accountName == budget.accountName }
        .sumOf { conv(it.amount, it.currency, budget.currency, auto, rates) }
    return total / periods
}

@Composable
private fun BudgetAiCard(budgets: List<Budget>, transactions: List<Transaction>, c: String, auto: Boolean, rates: Map<String, Double>, edit: (Budget) -> Unit, collapsed: Boolean, toggle: () -> Unit) {
    val now = System.currentTimeMillis()
    val insights = budgets.mapNotNull { budget ->
        val bounds = budgetPeriodBounds(budget.period, now)
        val spent = budgetSpent(budget, transactions, auto, rates, now)
        val avg = budgetHistoricalAverage(budget, transactions, auto, rates, now)
        val elapsed = ((now - bounds.start).toDouble() / (bounds.end - bounds.start).toDouble()).coerceIn(0.05, 1.0)
        val forecast = spent / elapsed
        val limit = budget.limit
        val forecastRatio = if (limit > 0) forecast / limit else 0.0
        val text = when {
            spent <= 0.0 && avg <= 0.0 -> "Пока нет расходов для точного прогноза. После первых операций AI сможет оценить лимит."
            forecastRatio >= 1.0 -> "При текущем темпе лимит будет превышен примерно на " + money(forecast - limit, budget.currency) + "."
            forecastRatio >= 0.85 -> "Темп высокий: прогноз " + money(forecast, budget.currency) + " при лимите " + money(limit, budget.currency) + "."
            avg > limit * 1.15 -> "Исторический расход выше лимита. Стоит увеличить лимит или найти категорию для сокращения."
            avg < limit * 0.55 && spent < limit * 0.55 -> "Лимит заметно выше обычных расходов. Можно снизить его примерно до " + money(avg * 1.10, budget.currency) + "."
            else -> "Лимит выглядит сбалансированным. Продолжайте контролировать темп расходов."
        }
        val severity = when {
            forecastRatio >= 1.0 -> 3
            forecastRatio >= 0.85 -> 2
            avg > limit * 1.15 -> 2
            avg < limit * 0.55 && spent < limit * 0.55 -> 1
            else -> 0
        }
        Triple(budget, text, severity)
    }.sortedByDescending { it.third }
    val over = insights.count { it.third >= 3 }
    val warning = insights.count { it.third == 2 }
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(5.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f))) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("🤖 AI-помощник бюджета", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    Text("Локальный анализ расходов без отправки финансовых данных в облако.", style = MaterialTheme.typography.bodySmall)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)) {
                        Text(insights.size.toString() + " бюджетов", Modifier.padding(horizontal = 10.dp, vertical = 7.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = toggle, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                        Text(if (collapsed) "Развернуть ↓" else "Свернуть ↑", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if (collapsed) {
                val urgent = insights.count { it.third >= 3 }
                val warnings = insights.count { it.third == 2 }
                Text(
                    if (budgets.isEmpty()) "Создайте бюджет, чтобы получить прогноз расходов."
                    else "Кратко: " + urgent + " превышений прогноза • " + warnings + " предупреждений. Нажмите «Развернуть», чтобы увидеть советы.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (budgets.isEmpty()) {
                Text("Создайте бюджет — AI начнёт сравнивать фактические расходы, историю и прогноз.")
            } else if (!collapsed) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricCard("В риске", over.toString(), MaterialTheme.colorScheme.error, Modifier.weight(1f))
                    MetricCard("Внимание", warning.toString(), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                }
                insights.take(4).forEach { item ->
                    val budget = item.first; val message = item.second; val severity = item.third
                    Surface(shape = RoundedCornerShape(17.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(budget.name, fontWeight = FontWeight.Bold)
                            Text((if (severity >= 3) "🔴 " else if (severity == 2) "🟠 " else if (severity == 1) "🔵 " else "🟢 ") + message, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { edit(budget) }) { Text("Изменить бюджет") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Budgets(budgets: List<Budget>, transactions: List<Transaction>, c: String, auto: Boolean, rates: Map<String, Double>, accounts: List<Account>, categories: List<Category>, add: () -> Unit, edit: (Budget) -> Unit, remove: (Budget) -> Unit) {
    val now = System.currentTimeMillis()
    val current = budgets.map { it to budgetSpent(it, transactions, auto, rates, now) }
    val totalLimit = current.sumOf { conv(it.first.limit, it.first.currency, c, auto, rates) }
    val totalSpent = current.sumOf { conv(it.second, it.first.currency, c, auto, rates) }
    val totalRemaining = totalLimit - totalSpent
    val totalPercent = if (totalLimit > 0) (totalSpent / totalLimit * 100).coerceAtLeast(0.0) else 0.0
    val active = current.count { it.first.limit > 0 && it.second < it.first.limit }
    val exceeded = current.count { it.first.limit > 0 && it.second >= it.first.limit }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Бюджеты", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Лимиты, прогнозы и умный контроль расходов", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalButton(onClick = add) { Text("+ Бюджет") }
        }
        if (budgets.isNotEmpty()) {
            Card(shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(4.dp)) {
                Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("Обзор бюджета", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        MetricCard("Лимит", money(totalLimit, c), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        MetricCard("Потрачено", money(totalSpent, c), MaterialTheme.colorScheme.error, Modifier.weight(1f))
                        MetricCard("Активны", active.toString(), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Text("Остаток", fontWeight = FontWeight.SemiBold)
                        Text(money(totalRemaining, c), fontWeight = FontWeight.Bold, color = if (totalRemaining >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                    }
                    LinearProgressIndicator(progress = { (totalPercent / 100.0).toFloat().coerceIn(0f, 1f) }, Modifier.fillMaxWidth().height(8.dp))
                    Text(totalPercent.toInt().toString() + "% лимитов использовано • превышено: " + exceeded, style = MaterialTheme.typography.labelMedium, color = if (exceeded > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        var aiCollapsed by remember { mutableStateOf(false) }
        if (budgets.isEmpty()) {
            PremiumEmptyState(
                title = "Бюджетов пока нет",
                description = "Создайте первый лимит — затем его можно будет в любой момент изменить.",
                actionLabel = "Создать бюджет",
                onAction = add,
                symbol = "▥"
            )
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
            items(current, key = { it.first.id }) { pair ->
                val x = pair.first; val spent = pair.second
                val ratio = if (x.limit > 0) spent / x.limit else 0.0
                val progress = ratio.coerceIn(0.0, 1.0).toFloat()
                val remaining = x.limit - spent
                val status = when { spent >= x.limit -> "Лимит превышен"; spent >= x.limit * .9 -> "Осталось меньше 10%"; spent >= x.limit * .75 -> "Использовано больше 75%"; else -> "В норме" }
                val statusColor = when { spent >= x.limit -> MaterialTheme.colorScheme.error; spent >= x.limit * .75 -> MaterialTheme.colorScheme.tertiary; else -> MaterialTheme.colorScheme.primary }
                ElevatedCard(Modifier.fillMaxWidth(), elevation = CardDefaults.elevatedCardElevation(5.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Text(x.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text(listOf(x.period, x.category.ifBlank { "Все категории" }, x.accountName.ifBlank { "Все счета" }).joinToString(" • "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Лимит: " + money(x.limit, x.currency), style = MaterialTheme.typography.labelMedium)
                            }
                            Row {
                                TextButton(onClick = { edit(x) }) { Text("Изменить") }
                                TextButton(onClick = { remove(x) }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
                            }
                        }
                        LinearProgressIndicator(progress = { progress }, Modifier.fillMaxWidth().height(8.dp), color = statusColor)
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Column { Text("Потрачено", style = MaterialTheme.typography.labelSmall); Text(money(spent, x.currency), fontWeight = FontWeight.Bold) }
                            Column(horizontalAlignment = Alignment.End) { Text("Осталось", style = MaterialTheme.typography.labelSmall); Text(money(remaining, x.currency), fontWeight = FontWeight.Bold, color = if (remaining >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error) }
                        }
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Text((ratio * 100).toInt().toString() + "% использовано", style = MaterialTheme.typography.labelMedium, color = statusColor)
                            Text(status, style = MaterialTheme.typography.labelMedium, color = statusColor, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            item {
                BudgetAiCard(
                    budgets = budgets,
                    transactions = transactions,
                    c = c,
                    auto = auto,
                    rates = rates,
                    edit = edit,
                    collapsed = aiCollapsed,
                    toggle = { aiCollapsed = !aiCollapsed }
                )
            }
        }
    }
}

@Composable
private fun BudgetDialog(accounts: List<Account>, categories: List<Category>, c: String, editing: Budget?, close: () -> Unit, save: (Budget) -> Unit) {
    var n by remember(editing?.id) { mutableStateOf(editing?.name ?: "") }
    var lim by remember(editing?.id) { mutableStateOf(editing?.limit?.toString() ?: "") }
    val expenseCategories = categories.filter { it.kind == "expense" }
    var cat by remember(editing?.id, expenseCategories) {
        mutableStateOf(
            editing?.category?.takeIf { saved -> expenseCategories.any { it.name == saved } }
                ?: if (editing == null) expenseCategories.firstOrNull()?.name.orEmpty() else ""
        )
    }
    var acc by remember(editing?.id) { mutableStateOf(editing?.accountName ?: "") }
    var per by remember(editing?.id) { mutableStateOf(editing?.period ?: "Месяц") }
    var budgetCurrency by remember(editing?.id) { mutableStateOf(editing?.currency ?: c) }
    val parsedLimit = lim.replace(" ", "").replace(",", ".").toDoubleOrNull() ?: 0.0
    val title = if (editing == null) "Новый бюджет" else "Редактирование бюджета"
    AlertDialog(
        onDismissRequest = close,
        title = { Column(verticalArrangement = Arrangement.spacedBy(3.dp)) { Text(title); if (editing != null) Text("Изменения сохраняются в существующий бюджет.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
        text = {
            Column(Modifier.heightIn(max = 620.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(n, { n = it }, label = { Text("Название") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(lim, { lim = it }, label = { Text("Лимит " + budgetCurrency) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Text("Валюта бюджета", fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { items(currencies) { code -> FilterChip(budgetCurrency == code, { budgetCurrency = code }, label = { Text(code) }) } }
                Text("Период", fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { items(listOf("Неделя", "Месяц", "3 месяца", "6 месяцев", "Год")) { value -> FilterChip(per == value, { per = value }, label = { Text(value) }) } }
                Text("Категория расхода", fontWeight = FontWeight.Bold)
                Text(
                    "Бюджет создаётся для одной из существующих категорий расходов. Категория «Все» не используется.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (expenseCategories.isEmpty()) {
                    Text(
                        "Пока нет категорий расходов. Сначала добавьте категорию в меню «Категории».",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(expenseCategories) { z ->
                            FilterChip(cat == z.name, { cat = z.name }, label = { Text(iconText(z.icon) + " " + z.name) })
                        }
                    }
                }
                if (editing != null && cat.isBlank()) {
                    Text(
                        "У этого бюджета нет действующей категории. Выберите существующую категорию, чтобы сохранить изменения.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text("Счёт / карта", fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    item { FilterChip(acc.isBlank(), { acc = "" }, label = { Text("Все") }) }
                    items(accounts) { z -> FilterChip(acc == z.name, { acc = z.name }, label = { Text(iconText(z.icon) + " " + z.name) }) }
                }
                if (parsedLimit > 0 && n.isNotBlank()) {
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Предпросмотр", fontWeight = FontWeight.Bold)
                            Text(n + " • " + per + " • " + cat.ifBlank { "категория не выбрана" } + " • " + acc.ifBlank { "все счета" })
                            Text("Лимит: " + money(parsedLimit, budgetCurrency))
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { save(Budget(id = editing?.id ?: System.currentTimeMillis(), name = n.trim(), category = cat, accountName = acc, limit = parsedLimit, currency = budgetCurrency, period = per)) }, enabled = n.isNotBlank() && parsedLimit > 0 && expenseCategories.any { it.name == cat }) { Text(if (editing == null) "Создать" else "Сохранить изменения") } },
        dismissButton = { TextButton(close) { Text("Отмена") } }
    )
}
@Composable private fun Debts(items: List<Debt>, add: () -> Unit, progress: (Debt) -> Unit, remove: (Debt) -> Unit) {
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
private fun Goals(items: List<Goal>, currency: String, auto: Boolean, rates: Map<String, Double>, add: () -> Unit, progress: (Goal) -> Unit, edit: (Goal) -> Unit, remove: (Goal) -> Unit) {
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
@Composable private fun Reminders(items: List<Reminder>, add: () -> Unit, toggle: (Reminder) -> Unit, remove: (Reminder) -> Unit) {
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

private fun normalizeReceiptAmount(raw: String): Double? {
    val cleaned = raw.replace(" ", "")
    val comma = cleaned.lastIndexOf(',')
    val dot = cleaned.lastIndexOf('.')
    val normalized = when {
        comma >= 0 && dot >= 0 -> {
            val decimal = maxOf(comma, dot)
            cleaned.mapIndexed { index, ch -> if (index == decimal && ch == cleaned[decimal]) '.' else if (ch.isDigit()) ch else '\u0000' }.filter { it != '\u0000' }.joinToString("")
        }
        comma >= 0 -> cleaned.replace(".", "").replace(',', '.')
        dot >= 0 && cleaned.length - dot - 1 == 2 -> cleaned
        else -> cleaned.replace(".", "")
    }
    return normalized.toDoubleOrNull()
}

private fun parseReceiptDraft(text: String, account: Account?, categories: List<Category>): Transaction? {
    if (account == null) return null
    val amountRegex = Regex("""(?i)(итого|к\s*оплате|сумма|total|amount)[^0-9]{0,20}([0-9]{1,8}(?:[ .][0-9]{3})*(?:[.,][0-9]{2})?)""")
    val fallbackRegex = Regex("""[0-9]{1,8}(?:[ .][0-9]{3})*(?:[.,][0-9]{2})?""")
    val raw = amountRegex.findAll(text).lastOrNull()?.groupValues?.getOrNull(2) ?: fallbackRegex.findAll(text).lastOrNull()?.value ?: return null
    val amount = normalizeReceiptAmount(raw) ?: return null
    val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
    val title = lines.firstOrNull { it.length >= 2 && it.any(Char::isLetter) }?.take(60)?.ifBlank { "Покупка" } ?: "Покупка"
    val dateMatch = Regex("""([0-3][0-9])[./-]([0-1][0-9])[./-]([0-9]{4})""").find(text)
    val timestamp = dateMatch?.let { runCatching { SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).parse(it.value.replace('/', '.').replace('-', '.'))?.time }.getOrNull() } ?: System.currentTimeMillis()
    val lower = text.lowercase(Locale.getDefault())
    val categoryName = when {
        listOf("продукт", "супермаркет", "молоко", "хлеб", "еда").any { it in lower } -> "Продукты"
        listOf("такси", "бензин", "заправ", "метро", "автобус").any { it in lower } -> "Транспорт"
        listOf("аптек", "лекар", "медицин", "врач").any { it in lower } -> "Здоровье"
        listOf("кино", "игр", "театр", "развлеч").any { it in lower } -> "Развлечения"
        else -> "Покупки"
    }
    val category = categories.firstOrNull { it.name.equals(categoryName, true) }?.name ?: categories.firstOrNull()?.name ?: "Без категории"
    return Transaction(title = title, amount = amount, income = false, accountName = account.name, category = category, timestamp = timestamp, currency = account.currency, operationType = "expense")
}

@Composable
private fun Receipt(
    uri: Uri?,
    text: String,
    setUri: (Uri?) -> Unit,
    setText: (String) -> Unit,
    account: Account?,
    categories: List<Category>,
    prepare: (Transaction) -> Unit,
    onImportTransactions: (List<Transaction>) -> Unit
) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        if (u != null) {
            setUri(u)
            runCatching { InputImage.fromFilePath(context, u) }.onSuccess { image ->
                TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(image)
                    .addOnSuccessListener { result -> setText(result.text.ifBlank { "Текст не найден." }) }
                    .addOnFailureListener { setText("Не удалось распознать текст.") }
            }
        }
    }
    var pendingStatementImport by remember { mutableStateOf<List<Transaction>>(emptyList()) }
    var importMessage by remember { mutableStateOf("") }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                BankStatementParser.parse(raw, account)
            }.onSuccess { result ->
                pendingStatementImport = result.transactions
                importMessage = result.message
            }.onFailure {
                pendingStatementImport = emptyList()
                importMessage = "Не удалось прочитать файл. Проверьте формат и попробуйте ещё раз."
            }
        }
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Чеки", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Умные чеки, OCR и выписки из банка в одном разделе.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Card(shape = RoundedCornerShape(22.dp), elevation = CardDefaults.cardElevation(4.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("🧾 Умные чеки", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "Распознавание покупки по фото с автоматическим определением суммы и категории.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(onClick = { launcher.launch("image/*") }) { Text("Выбрать фото чека") }
                    if (uri != null) Text("Фото выбрано: " + uri.lastPathSegment)
                    if (text.isNotBlank()) {
                        Card(Modifier.fillMaxWidth()) {
                            Text(text, Modifier.padding(12.dp))
                        }
                        val draft = parseReceiptDraft(text, account, categories)
                        if (draft != null) {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text("Найдена операция", fontWeight = FontWeight.Bold)
                                    Text(draft.title)
                                    Text(
                                        money(draft.amount, draft.currency),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text("Дата: " + SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(draft.timestamp)))
                                    Button(onClick = { prepare(draft) }) { Text("Проверить и добавить") }
                                }
                            }
                        } else {
                            Text(
                                "Сумма в чеке не найдена. Проверьте распознанный текст.",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    } else {
                        Text(
                            "После выбора фото здесь появится распознанный текст.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(22.dp), elevation = CardDefaults.cardElevation(4.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("🏦 Выписки из банка", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "Импортируйте CSV или TXT из банковского приложения — найденные операции добавятся в историю.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(onClick = { importLauncher.launch("text/*") }) { Text("Выбрать выписку") }
                    if (importMessage.isNotBlank()) Text(importMessage, style = MaterialTheme.typography.bodySmall, color = if (pendingStatementImport.isEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                    if (pendingStatementImport.isNotEmpty()) {
                        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Предварительный просмотр", fontWeight = FontWeight.Bold)
                                pendingStatementImport.take(5).forEach { row ->
                                    Text("${SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(row.timestamp))} • ${row.title} • ${if (row.income) "+" else "−"}${money(row.amount, row.currency)}")
                                }
                                if (pendingStatementImport.size > 5) Text("И ещё ${pendingStatementImport.size - 5} операций", style = MaterialTheme.typography.bodySmall)
                                Button(onClick = {
                                    onImportTransactions(pendingStatementImport)
                                    pendingStatementImport = emptyList()
                                    importMessage = "Операции добавлены."
                                }) { Text("Проверить все и импортировать") }
                                TextButton(onClick = { pendingStatementImport = emptyList(); importMessage = "Импорт отменён." }) { Text("Отмена") }
                            }
                        }
                    }
                    Text(
                        "Импортируются только строки с распознанными колонками даты и суммы. Проверьте предварительный просмотр перед подтверждением.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun More(
    c: String,
    auto: Boolean,
    theme: String,
    style: String,
    menu: Set<String>,
    time: Long,
    transactions: List<Transaction>,
    save: (String, Boolean, String, String, Set<String>) -> Unit
) {
    Text(
        "Ещё",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold
    )
    Spacer(Modifier.height(8.dp))

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Text("Основная валюта")
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                currencies.forEach { code ->
                    FilterChip(
                        selected = c == code,
                        onClick = { save(code, auto, theme, style, menu) },
                        label = { Text(currencyLabel(code)) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Автоконвертация")
                Switch(
                    checked = auto,
                    onCheckedChange = { value ->
                        save(c, value, theme, style, menu)
                    }
                )
            }

            Text("Тема")
            Row {
                listOf("system", "light", "dark").forEach { value ->
                    FilterChip(
                        selected = theme == value,
                        onClick = { save(c, auto, value, style, menu) },
                        label = { Text(value) }
                    )
                }
            }

            Text("Стиль")
            Row {
                listOf("midnight", "platinum", "emerald").forEach { value ->
                    FilterChip(
                        selected = style == value,
                        onClick = { save(c, auto, theme, value, menu) },
                        label = { Text(value) }
                    )
                }
            }

            if (time > 0) {
                Text(
                    "Курсы: " +
                        SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
                            .format(Date(time))
                )
            }
        }
    }

    val context = LocalContext.current

    Button(
        onClick = {
            val csv = buildString {
                append("date,title,amount,currency,type,account,category\n")
                transactions.forEach { transaction ->
                    append(
                        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                            .format(Date(transaction.timestamp))
                    )
                    append(",")
                    append(transaction.title.replace(",", " "))
                    append(",")
                    append(transaction.amount)
                    append(",")
                    append(transaction.currency)
                    append(",")
                    append(if (transaction.income) "income" else "expense")
                    append(",")
                    append(transaction.accountName.replace(",", " "))
                    append(",")
                    append(transaction.category.replace(",", " "))
                    append("\n")
                }
            }

            context.startActivity(
                Intent.createChooser(
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, csv)
                    },
                    "Экспорт операций"
                )
            )
        }
    ) {
        Text("Экспорт операций CSV")
    }

    Button(
        onClick = {
            val backup = buildString {
                append("VIP Finance backup\n")
                append("Transactions: ")
                append(transactions.size)
                append("\nAccounts: ")
                append(transactions.map { it.accountName }.distinct().joinToString())
                append("\nItems: ")
                append(transactions.size)
                append("\nDebts/Goals/Reminders: exported in app storage")
            }

            context.startActivity(
                Intent.createChooser(
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, backup)
                    },
                    "Резервная копия"
                )
            )
        }
    ) {
        Text("Резервная копия")
    }

    Text("Показывать в меню")

    pages
        .filter { it != "Ещё" }
        .forEach { pageName ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(pageName)
                Switch(
                    checked = pageName in menu,
                    onCheckedChange = { enabled ->
                        val updated = menu.toMutableSet()
                        if (enabled) {
                            updated.add(pageName)
                        } else {
                            updated.remove(pageName)
                        }
                        save(c, auto, theme, style, updated)
                    }
                )
            }
        }
}

@Composable
private fun SettingsDialog(
    c: String,
    auto: Boolean,
    theme: String,
    style: String,
    menu: List<String>,
    time: Long,
    currentPin: String,
    save: (String, Boolean, String, String, List<String>) -> Unit,
    savePin: (String) -> Unit,
    backup: () -> String,
    importBackup: (String) -> Boolean,
    resetData: () -> Unit,
    close: () -> Unit
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var pinText by remember { mutableStateOf(currentPin) }
    var pinVisible by remember { mutableStateOf(false) }
    var smsImportEnabled by remember { mutableStateOf(context.getSharedPreferences("vip_finance", android.content.Context.MODE_PRIVATE).getBoolean("sms_import_enabled", false)) }
    val smsPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        smsImportEnabled = granted
        context.getSharedPreferences("vip_finance", android.content.Context.MODE_PRIVATE).edit().putBoolean("sms_import_enabled", granted).apply()
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { uri0 ->
            runCatching { context.contentResolver.openInputStream(uri0)?.bufferedReader()?.use { it.readText() } }
                .getOrNull()?.let { json -> if (importBackup(json)) (context as? Activity)?.recreate() }
        }
    }

    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 760.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 12.dp
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.95f),
                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.82f)
                                    )
                                )
                            )
                            .padding(horizontal = 22.dp, vertical = 22.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Настройки",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Персонализируйте VIP Finance под себя",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                            )
                        }
                    }
                }

                item {
                    SettingsSection(
                        "Основная валюта",
                        "Нажмите, чтобы выбрать валюту баланса и аналитики"
                    ) {
                        SettingsChoiceDropdown(
                            label = "Валюта",
                            value = c,
                            options = currencies.map { it to it },
                            onSelected = { save(it, auto, theme, style, menu) }
                        )
                    }
                }

                item {
                    SettingsToggleRow(
                        title = "Автоконвертация",
                        subtitle = "Автоматически пересчитывать суммы между валютами",
                        checked = auto,
                        onCheckedChange = { save(c, it, theme, style, menu) }
                    )
                }

                item {
                    SettingsToggleRow(
                        title = "Импорт банковских SMS",
                        subtitle = "Добавлять операцию только при однозначной сумме и одном подходящем счёте",
                        checked = smsImportEnabled,
                        onCheckedChange = { enabled ->
                            if (!enabled) {
                                smsImportEnabled = false
                                context.getSharedPreferences("vip_finance", android.content.Context.MODE_PRIVATE).edit().putBoolean("sms_import_enabled", false).apply()
                            } else {
                                smsPermissionLauncher.launch(android.Manifest.permission.RECEIVE_SMS)
                            }
                        }
                    )
                }

                item {
                    SettingsSection(
                        "Внешний вид",
                        "Варианты появляются только после нажатия"
                    ) {
                        SettingsChoiceDropdown(
                            label = "Тема",
                            value = when (theme) {
                                "light" -> "Светлая"
                                "dark" -> "Тёмная"
                                else -> "Системная"
                            },
                            options = listOf(
                                "system" to "Системная",
                                "light" to "Светлая",
                                "dark" to "Тёмная"
                            ),
                            onSelected = { save(c, auto, it, style, menu) }
                        )

                        SettingsChoiceDropdown(
                            label = "Стиль",
                            value = when (style) {
                                "midnight" -> "Midnight"
                                "platinum" -> "Platinum"
                                "emerald" -> "Emerald"
                                "royal" -> "Royal"
                                "rose" -> "Rose"
                                else -> style.replaceFirstChar { it.uppercase() }
                            },
                            options = listOf(
                                "midnight" to "Midnight",
                                "platinum" to "Platinum",
                                "emerald" to "Emerald",
                                "royal" to "Royal",
                                "rose" to "Rose"
                            ),
                            onSelected = { save(c, auto, theme, it, menu) }
                        )
                    }
                }

                item {
                    SettingsSection(
                        "Резервная копия",
                        "Сохраните данные перед переносом или переустановкой"
                    ) {
                        Button(
                            onClick = {
                                context.startActivity(
                                    Intent.createChooser(
                                        Intent(Intent.ACTION_SEND).apply {
                                            type = "application/json"
                                            putExtra(Intent.EXTRA_TEXT, backup())
                                        },
                                        "Сохранить резервную копию"
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text("Экспортировать JSON", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                item {
                    SettingsSection(
                        "Безопасность",
                        "Защитите приложение PIN-кодом"
                    ) {
                        var pinTextLocal by remember { mutableStateOf(currentPin) }
                        var pinVisible by remember { mutableStateOf(false) }
                        OutlinedTextField(
                            pinTextLocal,
                            { pinTextLocal = it.filter(Char::isDigit).take(6) },
                            label = { Text("PIN-код (4–6 цифр)") },
                            visualTransformation = if (pinVisible) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(Modifier.fillMaxWidth(), Arrangement.End) {
                            TextButton(onClick = { pinTextLocal = ""; savePin("") }) { Text("Отключить") }
                            Button(onClick = { savePin(pinTextLocal) }, enabled = pinTextLocal.length >= 4) { Text("Сохранить PIN") }
                        }
                    }
                }

                item {
                    SettingsSection(
                        "Импорт резервной копии",
                        "Восстановление данных из JSON"
                    ) {
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        ) { Text("Импортировать JSON") }
                    }
                }

                item {
                    SettingsSection(
                        "Сброс данных",
                        "Удалит финансовые записи и настройки приложения без возможности отмены"
                    ) {
                        OutlinedButton(
                            onClick = { confirmReset = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("Сбросить все данные", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                item {
                    SettingsSection(
                        "Функции в меню",
                        if (menuExpanded) "Нажмите ещё раз, чтобы свернуть список"
                        else "Нажмите, чтобы показать разделы"
                    ) {
                        OutlinedButton(
                            onClick = { menuExpanded = !menuExpanded },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(if (menuExpanded) "Скрыть разделы" else "Показать разделы")
                        }

                        if (menuExpanded) {
                            (menu + pages.filter { it !in menu }).forEach { pageName ->
                                val visibleInMenu = pageName in menu
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(pageName, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            if (visibleInMenu) "Пункт меню • позиция ${menu.indexOf(pageName) + 1} • удерживайте и перетащите"
                                            else "Скрыт из меню",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (visibleInMenu) {
                                        var dragDistance by remember(pageName) { mutableFloatStateOf(0f) }
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .pointerInput(pageName, menu) {
                                                    detectDragGesturesAfterLongPress(
                                                        onDragEnd = {
                                                            val step = 48.dp.toPx()
                                                            val moves = (dragDistance / step).toInt()
                                                            if (moves != 0) {
                                                                val updated = menu.toMutableList()
                                                                val from = updated.indexOf(pageName)
                                                                if (from >= 0) {
                                                                    val to = (from + moves).coerceIn(0, updated.lastIndex)
                                                                    if (from != to) {
                                                                        val moving = updated.removeAt(from)
                                                                        updated.add(to, moving)
                                                                        save(c, auto, theme, style, updated)
                                                                    }
                                                                }
                                                            }
                                                            dragDistance = 0f
                                                        },
                                                        onDragCancel = { dragDistance = 0f }
                                                    ) { change, dragAmount ->
                                                        change.consume()
                                                        dragDistance += dragAmount.y
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("☷", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(
                                            enabled = menu.indexOf(pageName) > 0,
                                            onClick = {
                                                val updated = menu.toMutableList()
                                                val i = updated.indexOf(pageName)
                                                if (i > 0) {
                                                    val previous = updated[i - 1]
                                                    updated[i - 1] = updated[i]
                                                    updated[i] = previous
                                                    save(c, auto, theme, style, updated)
                                                }
                                            }
                                        ) { Text("↑", fontWeight = FontWeight.Bold) }
                                        IconButton(
                                            enabled = menu.indexOf(pageName) < menu.lastIndex,
                                            onClick = {
                                                val updated = menu.toMutableList()
                                                val i = updated.indexOf(pageName)
                                                if (i >= 0 && i < updated.lastIndex) {
                                                    val next = updated[i + 1]
                                                    updated[i + 1] = updated[i]
                                                    updated[i] = next
                                                    save(c, auto, theme, style, updated)
                                                }
                                            }
                                        ) { Text("↓", fontWeight = FontWeight.Bold) }
                                    }
                                    Switch(
                                        checked = visibleInMenu,
                                        onCheckedChange = { enabled ->
                                            val updated = menu.toMutableList()
                                            if (enabled && pageName !in updated) {
                                                val defaultIndex = pages.indexOf(pageName)
                                                val insertAt = (defaultIndex.coerceAtMost(updated.size))
                                                updated.add(insertAt, pageName)
                                            }
                                            if (!enabled) updated.remove(pageName)
                                            save(c, auto, theme, style, updated)
                                        }
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                            }
                        }
                    }
                }

                if (time > 0) {
                    item {
                        Text(
                            "Курсы обновлены: " +
                                SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(time)),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 22.dp)
                        )
                    }
                }

                item {
                    TextButton(
                        onClick = close,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Закрыть", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Сбросить все данные?") },
            text = {
                Text("Будут удалены счета, операции, категории, бюджеты, долги, цели, напоминания, PIN-код и настройки. Это действие нельзя отменить. Перед сбросом сохраните резервную копию, если данные нужны.")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    resetData()
                }) { Text("Сбросить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("Отмена") }
            }
        )
    }
}

@Composable
private fun SettingsChoiceDropdown(
    label: String,
    value: String,
    options: List<Pair<String, String>>,
    onSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)

        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(value, fontWeight = FontWeight.SemiBold)
                    Text(if (expanded) "⌃" else "⌄")
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.fillMaxWidth(0.82f)
            ) {
                options.forEach { (key, title) ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                title,
                                fontWeight = if (title == value) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            onSelected(key)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun AccountDialog(
    existing: Account? = null,
    close: () -> Unit,
    save: (Account) -> Unit
) {
    var n by remember(existing?.name) { mutableStateOf(existing?.name ?: "") }
    var b by remember(existing?.balance) { mutableStateOf(existing?.balance?.toString() ?: "") }
    var t by remember(existing?.type) { mutableStateOf(existing?.type ?: "Счёт") }
    var c by remember(existing?.currency) { mutableStateOf(existing?.currency ?: "RUB") }
    var icon by remember(existing?.icon) { mutableStateOf(existing?.icon ?: if (t == "Карта") "credit_card" else "account_balance") }
    var iconColor by remember(existing?.iconColor) { mutableStateOf(existing?.iconColor ?: colorChoices.first()) }
    val balance = b.replace(',', '.').toDoubleOrNull()
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (existing != null) "Настроить счёт" else if (t == "Карта") "Новая карта" else "Новый счёт") },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(n, { n = it }, label = { Text("Название") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(b, { b = it }, label = { Text(if (existing == null) "Начальный баланс $c" else "Текущий баланс $c") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Text("Тип", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(t == "Счёт", { t = "Счёт"; if (icon == "credit_card") icon = "account_balance" }, label = { Text("Счёт") })
                    FilterChip(t == "Карта", { t = "Карта"; if (icon == "account_balance") icon = "credit_card" }, label = { Text("Карта") })
                    FilterChip(t == "Наличные", { t = "Наличные"; if (icon == "account_balance") icon = "wallet" }, label = { Text("Наличные") })
                    FilterChip(t == "Накопления", { t = "Накопления"; icon = "savings" }, label = { Text("Накопления") })
                }
                Text("Валюта", fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) { items(currencies) { x -> FilterChip(c == x, { c = x }, label = { Text(x) }) } }
                Text("Значок", fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(iconChoices) { x -> FilterChip(icon == x, { icon = x }, label = { Text(iconText(x)) }) } }
                Text("Цвет значка", fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(colorChoices) { x -> FilterChip(iconColor == x, { iconColor = x }, label = { Box(Modifier.size(18.dp).clip(RoundedCornerShape(6.dp)).background(uiColor(x))) }) } }
            }
        },
        confirmButton = {
            Button(onClick = { save(Account(n.trim(), balance ?: 0.0, existing?.hidden ?: false, t, c, icon, iconColor)) }, enabled = n.isNotBlank() && balance != null) { Text("Сохранить") }
        },
        dismissButton = { TextButton(close) { Text("Отмена") } }
    )
}
@Composable
private fun TransactionDialog(
    accounts: List<Account>,
    categories: List<Category>,
    defaultIncome: Boolean,
    source: Transaction?,
    close: () -> Unit,
    save: (Transaction) -> Unit
) {
    var n by remember { mutableStateOf(source?.title ?: "") }
    var a by remember { mutableStateOf(source?.amount?.toString() ?: "") }
    var type by remember { mutableStateOf(source?.operationType ?: if (defaultIncome) "income" else "expense") }
    var cat by remember { mutableStateOf(source?.category ?: categories.firstOrNull { it.kind == if (defaultIncome) "income" else "expense" }?.name.orEmpty()) }
    var acc by remember { mutableStateOf(source?.accountName ?: accounts.firstOrNull()?.name.orEmpty()) }
    var toAcc by remember { mutableStateOf(source?.toAccountName ?: accounts.firstOrNull { it.name != acc }?.name.orEmpty()) }
    var note by remember { mutableStateOf(source?.note ?: "") }
    var rep by remember { mutableStateOf(source?.repeat ?: "Не повторять") }
    var tags by remember { mutableStateOf(source?.tags ?: "") }
    var categoryPickerOpen by remember { mutableStateOf(false) }
    var dateText by remember {
        mutableStateOf(
            source?.timestamp?.let { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(it)) }
                ?: SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date())
        )
    }
    val cc = accounts.firstOrNull { it.name == acc }?.currency ?: "RUB"
    val v = a.replace(',', '.').toDoubleOrNull()
    val parsedDate = runCatching { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).apply { isLenient = false }.parse(dateText)?.time }.getOrNull()
    val parsed = parsedDate ?: System.currentTimeMillis()
    val other = accounts.filter { it.name != acc }
    val availableCategories = categories.filter { it.kind == if (type == "income") "income" else "expense" }
    val title = if (type == "transfer") "Новый перевод" else if (type == "income") "Новый доход" else "Новый расход"
    val amountPreview = v?.let { money(it, cc) } ?: "0,00 $cc"

    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).heightIn(max = 790.dp),
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 14.dp
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                item {
                    Box(
                        Modifier.fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        if (type == "income") Color(0xFF00897B) else if (type == "transfer") MaterialTheme.colorScheme.primary else Color(0xFF8E24AA),
                                        MaterialTheme.colorScheme.primary
                                    )
                                ),
                                RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
                            )
                            .padding(horizontal = 22.dp, vertical = 20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text(
                                if (type == "income") "Добавьте поступление и оно сразу попадёт в баланс"
                                else if (type == "transfer") "Перемещение средств между счетами"
                                else "Зафиксируйте расход и сохраните его в истории",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                            )
                            Spacer(Modifier.height(5.dp))
                            Text(
                                amountPreview,
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
                item {
                    DialogField(
                        label = "Описание",
                        supporting = "Например: продукты, бензин, зарплата",
                        value = n,
                        onValueChange = { n = it }
                    )
                }
                item {
                    DialogField(
                        label = "Сумма $cc",
                        supporting = "Введите сумму операции",
                        value = a,
                        onValueChange = { a = it }
                    )
                }
                item {
                    DialogGroup("Тип операции") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf("expense" to "Расход", "income" to "Доход", "transfer" to "Перевод").forEach { (vType, label) ->
                                FilterChip(
                                    selected = type == vType,
                                    onClick = {
                                        type = vType
                                        if (vType != "transfer" && categories.none { it.name == cat && it.kind == vType }) {
                                            cat = categories.firstOrNull { it.kind == vType }?.name.orEmpty()
                                        }
                                    },
                                    label = { Text(label, fontWeight = FontWeight.SemiBold) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                item {
                    DialogGroup("Счёт / карта") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 2.dp)) {
                            items(accounts) { x ->
                                FilterChip(
                                    selected = acc == x.name,
                                    onClick = { acc = x.name },
                                    label = { Text(iconText(x.icon) + "  " + x.name) }
                                )
                            }
                        }
                    }
                }
                if (type == "transfer") {
                    item {
                        DialogGroup("Куда перевести") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 2.dp)) {
                                items(other) { x ->
                                    FilterChip(
                                        selected = toAcc == x.name,
                                        onClick = { toAcc = x.name },
                                        label = { Text(iconText(x.icon) + "  " + x.name) }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    item {
                        DialogGroup("Категория") {
                            val selectedCategory = availableCategories.firstOrNull { it.name == cat }
                            if (selectedCategory != null) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = uiColor(selectedCategory.color).copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, uiColor(selectedCategory.color).copy(alpha = 0.45f))
                                ) {
                                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(uiColor(selectedCategory.color)), contentAlignment = Alignment.Center) {
                                            Text(iconText(selectedCategory.icon), color = Color.White, fontWeight = FontWeight.Bold)
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text("Выбрано", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(selectedCategory.name, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            } else {
                                Text("Своя категория: $cat", style = MaterialTheme.typography.bodyMedium)
                            }
                            Button(onClick = { categoryPickerOpen = true }, modifier = Modifier.fillMaxWidth()) {
                                Text("⌕  Найти категорию из списка (${availableCategories.size})")
                            }
                            DialogField(
                                label = "Название категории",
                                supporting = "Можно также ввести своё название",
                                value = cat,
                                onValueChange = { cat = it }
                            )
                        }
                    }
                }
                item {
                    DialogGroup("Дополнительно") {
                        DialogField(
                            label = "Комментарий / заметка",
                            supporting = "Необязательно",
                            value = note,
                            onValueChange = { note = it },
                            minLines = 2
                        )
                        DialogField(
                            label = "Теги",
                            supporting = "Через запятую: Авто, Дом, Работа",
                            value = tags,
                            onValueChange = { tags = it }
                        )
                        DialogField(
                            label = "Дата и время",
                            supporting = "Формат: дд.мм.гггг чч:мм",
                            value = dateText,
                            onValueChange = { dateText = it }
                        )
                        if (parsedDate == null) Text("Введите дату и время в формате дд.мм.гггг чч:мм.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
                item {
                    DialogGroup("Повтор операции") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 2.dp)) {
                            items(listOf("Не повторять", "Ежедневно", "Еженедельно", "Ежемесячно", "Ежегодно")) { x ->
                                FilterChip(selected = rep == x, onClick = { rep = x }, label = { Text(x) })
                            }
                        }
                    }
                }
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = close, modifier = Modifier.weight(1f), shape = RoundedCornerShape(16.dp)) {
                            Text("Отмена", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                save(
                                    Transaction(
                                        id = source?.id ?: System.currentTimeMillis(),
                                        title = n.trim(),
                                        amount = v ?: 0.0,
                                        income = type == "income",
                                        accountName = acc,
                                        category = if (type == "transfer") "Перевод" else cat.ifBlank { "Без категории" },
                                        timestamp = parsed,
                                        currency = cc,
                                        operationType = type,
                                        toAccountName = if (type == "transfer") toAcc else "",
                                        note = note.trim(),
                                        repeat = rep,
                                        tags = tags.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct().joinToString(", "),
                                        transferTargetAmount = if (source?.operationType == "transfer" && type == "transfer" && source.amount == (v ?: 0.0) && source.accountName == acc && source.toAccountName == toAcc) source.transferTargetAmount else null
                                    )
                                )
                            },
                            enabled = n.isNotBlank() && v != null && v > 0 && acc.isNotBlank() && parsedDate != null && (type != "transfer" || toAcc.isNotBlank()),
                            modifier = Modifier.weight(1.35f),
                            shape = RoundedCornerShape(16.dp)
                        ) { Text("Сохранить", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
    if (categoryPickerOpen && type != "transfer") {
        CategoryPickerDialog(
            categories = availableCategories,
            selectedName = cat,
            onClose = { categoryPickerOpen = false },
            onSelect = { selected -> cat = selected.name; categoryPickerOpen = false }
        )
    }
}

@Composable
private fun CategoryPickerDialog(
    categories: List<Category>,
    selectedName: String,
    onClose: () -> Unit,
    onSelect: (Category) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = categories.filter { categoryMatchesQuery(it, query) }
        .sortedBy { it.name.lowercase(Locale.getDefault()) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.92f).heightIn(max = 680.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 12.dp
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Выбрать категорию", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Поиск работает по названию и знакомым словам: например, «бензин» найдёт «Топливо».", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    label = { Text("Поиск категории") },
                    placeholder = { Text("Еда, бензин, машина, зарплата…") },
                    leadingIcon = { Text("⌕", style = MaterialTheme.typography.headlineSmall) },
                    trailingIcon = { if (query.isNotBlank()) TextButton(onClick = { query = "" }) { Text("Очистить") } }
                )
                Text("${filtered.size} категорий", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text("Ничего не найдено. Попробуйте другое слово.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(filtered, key = { "${it.kind}:${it.id}" }) { item ->
                            val isSelected = item.name == selectedName
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { onSelect(item) },
                                shape = RoundedCornerShape(15.dp),
                                color = if (isSelected) uiColor(item.color).copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                border = if (isSelected) BorderStroke(1.dp, uiColor(item.color)) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            ) {
                                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(uiColor(item.color)), contentAlignment = Alignment.Center) {
                                        Text(iconText(item.icon), color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(item.name, fontWeight = FontWeight.SemiBold)
                                        Text(if (isSelected) "Выбрана" else "Нажмите, чтобы выбрать", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (isSelected) Text("✓", color = uiColor(item.color), fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }
                TextButton(onClick = onClose, modifier = Modifier.align(Alignment.End)) { Text("Закрыть") }
            }
        }
    }
}

@Composable
private fun DialogGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(21.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.30f),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.10f))
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        }
    }
}

@Composable
private fun DialogField(
    label: String,
    supporting: String,
    value: String,
    onValueChange: (String) -> Unit,
    minLines: Int = 1
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            supportingText = { Text(supporting) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = minLines == 1,
            minLines = minLines,
            maxLines = if (minLines == 1) 1 else 3,
            shape = RoundedCornerShape(17.dp)
        )
    }
}

@Composable
private fun CategoryDialog(existing: Category?, initialKind: String, close: () -> Unit, save: (Category) -> Unit) {
    var name by remember(existing?.id) { mutableStateOf(existing?.name ?: "") }
    var kind by remember(existing?.id) { mutableStateOf(existing?.kind ?: initialKind) }
    var icon by remember(existing?.id) { mutableStateOf(existing?.icon ?: "category") }
    var color by remember(existing?.id) { mutableStateOf(existing?.color ?: colorChoices.first()) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (existing == null) "Новая категория" else "Изменить категорию") },
        text = {
            Column(
                Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(name, { name = it }, label = { Text("Название категории") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Text("Тип категории", fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = kind == "expense", onClick = { kind = "expense" }, label = { Text("Расход") }, modifier = Modifier.weight(1f))
                    FilterChip(selected = kind == "income", onClick = { kind = "income" }, label = { Text("Доход") }, modifier = Modifier.weight(1f))
                }
                Text("Значок", fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(iconChoices) { x -> FilterChip(icon == x, { icon = x }, label = { Text(iconText(x)) }) }
                }
                Text("Цвет", fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(colorChoices) { x ->
                        FilterChip(color == x, { color = x }, label = {
                            Box(Modifier.size(20.dp).clip(RoundedCornerShape(7.dp)).background(uiColor(x)))
                        })
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = uiColor(color).copy(alpha = 0.16f))) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(uiColor(color)), contentAlignment = Alignment.Center) {
                            Text(iconText(icon), color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(if (name.isBlank()) "Предпросмотр" else name, fontWeight = FontWeight.SemiBold)
                            Text(if (kind == "income") "Категория дохода" else "Категория расхода", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { save(Category(id = existing?.id ?: System.currentTimeMillis(), name = name.trim(), kind = kind, icon = icon, color = color)) }, enabled = name.isNotBlank()) { Text("Сохранить") }
        },
        dismissButton = { TextButton(close) { Text("Отмена") } }
    )
}

@Composable
private fun DebtDialog(close: () -> Unit, save: (Debt) -> Unit) {
    var p by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var mine by remember { mutableStateOf(false) }
    var interest by remember { mutableStateOf(false) }
    var rate by remember { mutableStateOf("") }
    var due by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val amount = amountText.replace(',', '.').toDoubleOrNull()
    val rateValue = rate.replace(',', '.').toDoubleOrNull() ?: 0.0
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Новый долг") },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(p, { p = it }, label = { Text("Человек") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(amountText, { amountText = it }, label = { Text("Сумма RUB") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { FilterChip(mine, { mine = true }, label = { Text("Я должен") }); FilterChip(!mine, { mine = false }, label = { Text("Мне должны") }) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text("Начислять проценты", Modifier.weight(1f)); Switch(interest, { interest = it }) }
                if (interest) OutlinedTextField(rate, { rate = it }, label = { Text("Разовая надбавка, % от суммы") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(due, { due = it }, label = { Text("Срок погашения") }, placeholder = { Text("дд.мм.гггг") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(note, { note = it }, label = { Text("Заметка") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { Button(onClick = { save(Debt(person = p, amount = amount ?: 0.0, mine = mine, interest = interest, interestRate = rateValue, dueDate = due.trim(), note = note.trim())) }, enabled = p.isNotBlank() && amount != null && amount > 0 && (!interest || rateValue >= 0)) { Text("Сохранить") } },
        dismissButton = { TextButton(close) { Text("Отмена") } }
    )
}
private fun normalizeGoalDeadline(raw:String):String{
    if(raw.matches(Regex("""\d{1,2}\.\d{1,2}\.\d{4}"""))) return raw
    if(raw.isBlank()) return ""
    return goalDeadlineFromPreset(raw)
}
private fun goalDeadlineFromPreset(key:String):String{
    if(key.isBlank() || key=="Без срока") return ""
    val cal=Calendar.getInstance()
    when(key){
        "+7","1 неделя" -> cal.add(Calendar.DAY_OF_YEAR,7)
        "+1m","1 месяц" -> cal.add(Calendar.MONTH,1)
        "+3m","3 месяца" -> cal.add(Calendar.MONTH,3)
        "+6m","6 месяцев" -> cal.add(Calendar.MONTH,6)
        "+1y","1 год" -> cal.add(Calendar.YEAR,1)
        else -> return key
    }
    return SimpleDateFormat("dd.MM.yyyy",Locale.getDefault()).format(cal.time)
}
@Composable
private fun GoalDialog(c:String, initial:Goal?, close:()->Unit, save:(Goal)->Unit){
    var n by remember(initial?.id){mutableStateOf(initial?.name ?: "")}
    var t by remember(initial?.id){mutableStateOf(initial?.target?.toString() ?: "")}
    var d by remember(initial?.id){mutableStateOf(normalizeGoalDeadline(initial?.deadline ?: ""))}
    var showPicker by remember { mutableStateOf(false) }
    val value=t.replace(',','.').toDoubleOrNull()?:0.0
    val parsedDate=runCatching{SimpleDateFormat("dd.MM.yyyy",Locale.getDefault()).parse(d)?.time}.getOrNull()
    AlertDialog(onDismissRequest=close,title={Text(if(initial==null) "Новая цель" else "Изменить цель")},text={Column(Modifier.heightIn(max=560.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
        OutlinedTextField(n,{n=it},label={Text("Название")},modifier=Modifier.fillMaxWidth(),singleLine=true)
        OutlinedTextField(t,{t=it},label={Text("Целевая сумма "+c)},modifier=Modifier.fillMaxWidth(),singleLine=true)
        Text("Срок цели",fontWeight=FontWeight.Bold)
        LazyRow(horizontalArrangement=Arrangement.spacedBy(7.dp)){items(listOf("Без срока" to "", "1 неделя" to "+7", "1 месяц" to "+1m", "3 месяца" to "+3m", "6 месяцев" to "+6m", "1 год" to "+1y")){(label,key)->FilterChip(d==goalDeadlineFromPreset(key),{d=goalDeadlineFromPreset(key)},label={Text(label)})}}
        OutlinedButton(onClick={showPicker=true},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(16.dp)){Text(if(d.isBlank()) "Выбрать конкретную дату" else "Дата: $d")}
        if(d.isNotBlank())TextButton(onClick={d=""}){Text("Сбросить срок")}
        if(initial!=null) Text("Уже накоплено: "+money(initial.saved,initial.currency),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }},confirmButton={Button(onClick={save((initial ?: Goal(name=n,target=0.0,currency=c)).copy(name=n.trim(),target=value,deadline=d.trim()))},enabled=n.isNotBlank()&&value>0){Text(if(initial==null) "Создать" else "Сохранить")}},dismissButton={TextButton(onClick=close){Text("Отмена")}})
    if(showPicker){
        val state=rememberDatePickerState(initialSelectedDateMillis=parsedDate)
        DatePickerDialog(onDismissRequest={showPicker=false},confirmButton={TextButton(onClick={state.selectedDateMillis?.let{d=SimpleDateFormat("dd.MM.yyyy",Locale.getDefault()).format(Date(it));showPicker=false}}){Text("Выбрать")}},dismissButton={TextButton(onClick={showPicker=false}){Text("Отмена")}}){DatePicker(state=state)}
    }
}
@Composable
private fun GoalProgressDialog(goal:Goal?,accounts:List<Account>,rates:Map<String,Double>,close:()->Unit,save:(Goal,Account,Double)->Unit){
    if(goal==null){close();return}
    var amount by remember{mutableStateOf("")}
    var accountName by remember{mutableStateOf(accounts.firstOrNull{!it.hidden}?.name.orEmpty())}
    val source=accounts.firstOrNull{it.name==accountName && !it.hidden}
    val value=amount.replace(',','.').toDoubleOrNull()?:0.0
    val remaining=(goal.target-goal.saved).coerceAtLeast(0.0)
    val debit=source?.let{ExchangeRates.convert(value,goal.currency,it.currency,rates)}?:Double.POSITIVE_INFINITY
    val enough=source!=null&&debit<=source.balance+0.000001
    val newSaved=goal.saved+value
    AlertDialog(onDismissRequest=close,title={Text("Пополнить цель")},text={Column(Modifier.heightIn(max=560.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Text(goal.name,fontWeight=FontWeight.Bold)
        Text("Сейчас: "+money(goal.saved,goal.currency))
        Text("Осталось: "+money(remaining,goal.currency),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Списать со счёта",fontWeight=FontWeight.Bold)
        LazyRow(horizontalArrangement=Arrangement.spacedBy(7.dp)){items(accounts.filter{!it.hidden}){a->FilterChip(accountName==a.name,{accountName=a.name},label={Text(iconText(a.icon)+" "+a.name)})}}
        source?.let{Text("Доступно: "+money(it.balance,it.currency),style=MaterialTheme.typography.bodySmall)}
        OutlinedTextField(amount,{amount=it},label={Text("Сколько добавить, "+goal.currency)},modifier=Modifier.fillMaxWidth(),singleLine=true)
        if(value>0)Text("После пополнения: "+money(newSaved,goal.currency)+" • списание: "+money(debit,source?.currency?:goal.currency),color=if(enough&&value<=remaining)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
        if(value>remaining&&value>0)Text("Сумма больше остатка цели.",color=MaterialTheme.colorScheme.error)
        if(!enough&&value>0)Text("На выбранном счёте недостаточно средств.",color=MaterialTheme.colorScheme.error)
    }},confirmButton={Button(onClick={source?.let{save(goal.copy(saved=newSaved),it,debit)}},enabled=source!=null&&value>0&&value<=remaining&&enough){Text("Пополнить")}},dismissButton={TextButton(onClick=close){Text("Отмена")}})
}
@Composable private fun ReminderDialog(close:()->Unit,save:(Reminder)->Unit){
 var n by remember{mutableStateOf("")};var d by remember{mutableStateOf("")};var rep by remember{mutableStateOf("Один раз")}
 AlertDialog(onDismissRequest=close,title={Text("Напоминание")},text={
  Column(Modifier.heightIn(max=520.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
   OutlinedTextField(n,{n=it},label={Text("Что напомнить")},modifier=Modifier.fillMaxWidth())
   OutlinedTextField(d,{d=it},label={Text("Дата")},modifier=Modifier.fillMaxWidth())
   Text("Повтор",fontWeight=FontWeight.Bold)
   LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){items(listOf("Один раз","Еженедельно","Ежемесячно")){x->FilterChip(rep==x,{rep=x},label={Text(x)})}}
  }
 },confirmButton={Button({save(Reminder(title=n,date=d,repeat=rep))},enabled=n.isNotBlank()&&d.isNotBlank()){Text("Сохранить")}},dismissButton={TextButton(close){Text("Отмена")}})
}

@Composable
private fun DebtProgressDialog(debt: Debt?, close: () -> Unit, save: (Debt) -> Unit) {
    if (debt == null) { close(); return }
    var amount by remember { mutableStateOf("") }
    val value = amount.replace(',','.').toDoubleOrNull() ?: 0.0
    val total = debt.totalDue()
    val newPaid = (debt.paid + value).coerceAtMost(total)
    AlertDialog(onDismissRequest = close, title = { Text("Погашение долга") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(debt.person, fontWeight = FontWeight.Bold)
            Text("Осталось: " + money((total - debt.paid).coerceAtLeast(0.0), "RUB"))
            OutlinedTextField(amount, { amount = it }, label = { Text("Сумма погашения") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            if (value > 0) Text("После операции: " + money((total - newPaid).coerceAtLeast(0.0), "RUB"), color = MaterialTheme.colorScheme.primary)
        }
    }, confirmButton = { Button(onClick = { save(debt.copy(paid = newPaid)) }, enabled = value > 0) { Text("Погасить") } }, dismissButton = { TextButton(close) { Text("Отмена") } })
}
@Composable
private fun PinLock(result: (String) -> Unit) {
    var value by remember { mutableStateOf("") }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("VIP Finance", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Приложение защищено PIN-кодом", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(18.dp))
            OutlinedTextField(value, { value = it.filter(Char::isDigit).take(6) }, label = { Text("PIN") }, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), singleLine = true)
            Spacer(Modifier.height(10.dp))
            Button(onClick = { result(value) }, enabled = value.length >= 4) { Text("Войти") }
        }
    }
}


// VIP Finance 4.1 build verification checkpoint
