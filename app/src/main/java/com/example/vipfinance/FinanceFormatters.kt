package com.example.vipfinance

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

internal fun normalizeCategoryIds(items: List<Category>): List<Category> {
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

internal fun normalizeTransactionIds(items: List<Transaction>): List<Transaction> {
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

internal fun sym(c:String)=when(c){"GBP"->"£";"USD"->"$";"EUR"->"€";"RUB"->"₽";"CNY"->"¥";"JPY"->"¥";"CHF"->"Fr";"CAD"->"C$";"AUD"->"A$";"PLN"->"zł";"BYN"->"Br";else->c}
// DecimalFormat is mutable and not thread-safe. Each thread owns a formatter,
// refreshed if Android's locale changes; no per-row pattern/parser allocation.
private val moneyFormatters = ThreadLocal<Pair<Locale, DecimalFormat>>()
private fun moneyFormatter(): DecimalFormat {
    val locale = Locale.getDefault()
    moneyFormatters.get()?.let { (cachedLocale, formatter) -> if (cachedLocale == locale) return formatter }
    val symbols = DecimalFormatSymbols(locale).apply {
        groupingSeparator = ' '
        decimalSeparator = ','
    }
    val formatter = DecimalFormat("#,##0.00", symbols)
    moneyFormatters.set(locale to formatter)
    return formatter
}
fun money(v: Double, c: String): String {
    val df = moneyFormatter()
    val absVal = kotlin.math.abs(v)
    val prefix = if (v < -0.0001) "−" else ""
    return prefix + sym(c) + df.format(absVal)
}
fun conv(v:Double,from:String,to:String,auto:Boolean,r:Map<String,Double>)=if(auto)ExchangeRates.convert(v,from,to,r) else v

internal fun nextRecurringTimestamp(timestamp: Long, repeat: String): Long {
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

internal fun startOfDay(c: Calendar): Calendar = (c.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
internal fun endOfDay(c: Calendar): Calendar = (c.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999) }
internal fun daysAgoStart(days: Int): Calendar = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -days); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
internal fun parseDateStart(s: String): Long? = runCatching { SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).apply { isLenient = false }.parse(s)?.let { startOfDay(Calendar.getInstance().apply { time = it }).timeInMillis } }.getOrNull()
internal fun parseDateEnd(s: String): Long? = runCatching { SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).apply { isLenient = false }.parse(s)?.let { endOfDay(Calendar.getInstance().apply { time = it }).timeInMillis } }.getOrNull()

internal data class BudgetPeriodBounds(val start: Long, val end: Long)

internal fun budgetPeriodBounds(period: String, now: Long = System.currentTimeMillis()): BudgetPeriodBounds {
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

/** Budget amounts require like currency units; unavailable FX yields an unknown limit usage. */
internal fun budgetCurrencyAmount(amount: Double, from: String, to: String, auto: Boolean, rates: Map<String, Double>): Double {
    if (!amount.isFinite()) return Double.NaN
    if (from == to) return amount
    if (!auto) return Double.NaN
    return rateFactor(from, to, rates)?.let { factor -> (amount * factor).takeIf { it.isFinite() } } ?: Double.NaN
}

internal fun budgetSpent(budget: Budget, transactions: List<Transaction>, auto: Boolean, rates: Map<String, Double>, now: Long = System.currentTimeMillis()): Double =
    budgetMatchingTransactions(budget, transactions, now)
        .sumOf { budgetCurrencyAmount(it.amount, it.currency, budget.currency, auto, rates) }

internal fun budgetHistoricalAverage(budget: Budget, transactions: List<Transaction>, auto: Boolean, rates: Map<String, Double>, now: Long = System.currentTimeMillis()): Double {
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
    val total = budgetTransactionsInRange(budget, transactions, historyStart.timeInMillis, current.start, now)
        .sumOf { budgetCurrencyAmount(it.amount, it.currency, budget.currency, auto, rates) }
    return total / periods
}

internal fun normalizeReceiptAmount(raw: String): Double? {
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

internal fun parseReceiptDraft(text: String, account: Account?, categories: List<Category>): Transaction? {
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

internal fun normalizeGoalDeadline(raw:String):String{
    if(raw.matches(Regex("""\d{1,2}\.\d{1,2}\.\d{4}"""))) return raw
    if(raw.isBlank()) return ""
    return goalDeadlineFromPreset(raw)
}
internal fun goalDeadlineFromPreset(key:String):String{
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

