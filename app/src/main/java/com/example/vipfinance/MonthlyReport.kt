package com.example.vipfinance

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

internal data class MonthWindow(val start: Long, val endExclusive: Long, val days: Int, val label: String, val range: String)
internal data class MonthTotals(val income: Double, val expense: Double, val count: Int, val excluded: Int) {
    val net get() = income - expense
    val savingsRate: Double? get() = if (income > 0.0) net / income * 100.0 else null
}
internal data class MonthCategory(val name: String, val amount: Double, val previous: Double, val count: Int, val ids: Set<Long> = emptySet())
internal data class MonthWeek(val label: String, val income: Double, val expense: Double, val incomeIds: Set<Long> = emptySet(), val expenseIds: Set<Long> = emptySet()) {
    val operationIds: Set<Long> get() = incomeIds + expenseIds
}
internal data class MonthTip(val title: String, val detail: String, val scenario: Double? = null)
internal data class MonthlyReport(
    val window: MonthWindow, val previousWindow: MonthWindow, val totals: MonthTotals,
    val previous: MonthTotals, val categories: List<MonthCategory>, val weeks: List<MonthWeek>,
    val tips: List<MonthTip>, val partial: Boolean, val comparable: Boolean,
    val incomeIds: Set<Long> = emptySet(), val expenseIds: Set<Long> = emptySet()
)

private val monthLocale = Locale("ru", "RU")
private fun monthCalendar(at: Long) = Calendar.getInstance().apply { timeInMillis = at }
private fun monthFirst(at: Long, offset: Int): Calendar = startOfDay(monthCalendar(at)).apply {
    set(Calendar.DAY_OF_MONTH, 1)
    add(Calendar.MONTH, -offset)
}
private fun monthName(at: Long): String = SimpleDateFormat("LLLL yyyy", monthLocale).format(Date(at))
    .replaceFirstChar { it.titlecase(monthLocale) }
private fun monthRange(first: Calendar, end: Long): MonthWindow {
    val last = monthCalendar((end - 1L).coerceAtLeast(first.timeInMillis))
    val format = SimpleDateFormat("dd.MM", monthLocale)
    return MonthWindow(first.timeInMillis, end, last.get(Calendar.DAY_OF_MONTH),
        monthName(first.timeInMillis), "${format.format(first.time)} – ${format.format(last.time)}")
}
internal fun monthPercentChange(current: Double, previous: Double): Double? =
    if (previous > 0 && current.isFinite() && previous.isFinite()) ((current - previous) / previous * 100).takeIf { it.isFinite() } else null

/** Local read-only accounting. Current month compares elapsed time with the same part of last month;
 * a finished month compares full calendar months. Never includes scheduled or transfer entries. */
internal fun calculateMonthlyReport(
    transactions: List<Transaction>, accounts: List<Account>, currency: String, auto: Boolean,
    rates: Map<String, Double>, wantsCategories: Set<String>, monthOffset: Int = 0,
    now: Long = System.currentTimeMillis()
): MonthlyReport {
    val offset = monthOffset.coerceIn(0, 1200)
    val first = monthFirst(now, offset)
    val next = (first.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
    val prevFirst = monthFirst(now, offset + 1)
    val previousMonthEnd = first.timeInMillis
    val nowCal = monthCalendar(now)
    val end = if (offset == 0) minOf(now + 1, next.timeInMillis) else next.timeInMillis
    val prevEnd = if (offset == 0) {
        val d = nowCal.get(Calendar.DAY_OF_MONTH)
        val maxDay = prevFirst.getActualMaximum(Calendar.DAY_OF_MONTH)
        if (d > maxDay) previousMonthEnd else (prevFirst.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, d)
            set(Calendar.HOUR_OF_DAY, nowCal.get(Calendar.HOUR_OF_DAY))
            set(Calendar.MINUTE, nowCal.get(Calendar.MINUTE))
            set(Calendar.SECOND, nowCal.get(Calendar.SECOND))
            set(Calendar.MILLISECOND, nowCal.get(Calendar.MILLISECOND))
        }.timeInMillis + 1
    } else previousMonthEnd
    val currentWindow = monthRange(first, end)
    val prevWindow = monthRange(prevFirst, minOf(prevEnd, previousMonthEnd))
    val relevant = factualAnalyticsTransactions(transactions, accounts, now)
    fun collect(w: MonthWindow): Pair<MonthTotals, List<Pair<Transaction, Double>>> {
        val ts = relevant.filter { it.timestamp >= w.start && it.timestamp < w.endExclusive }
        val valid = ts.mapNotNull { t -> analyticsAmount(t, currency, auto, rates)?.let { t to it } }
        val inc = valid.filter { it.first.income }.sumOf { it.second }
        val exp = valid.filterNot { it.first.income }.sumOf { it.second }
        return MonthTotals(inc, exp, valid.size, ts.size - valid.size) to valid
    }
    val (totals, current) = collect(currentWindow)
    val (previous, old) = collect(prevWindow)
    val categories = current.filterNot { it.first.income }.groupBy { it.first.category.ifBlank { "Без категории" } }
        .map { (name, v) -> MonthCategory(name, v.sumOf { it.second }, old.filter { !it.first.income && it.first.category.ifBlank { "Без категории" } == name }.sumOf { it.second }, v.size, v.mapTo(linkedSetOf()) { it.first.id }) }
        .sortedByDescending { it.amount }
    val weeks = (1..currentWindow.days step 7).map { d ->
        val last = minOf(d + 6, currentWindow.days)
        val v = current.filter { monthCalendar(it.first.timestamp).get(Calendar.DAY_OF_MONTH) in d..last }
        val inc = v.filter { it.first.income }
        val exp = v.filterNot { it.first.income }
        MonthWeek(if (d == last) "$d" else "$d–$last", inc.sumOf { it.second }, exp.sumOf { it.second },
            inc.mapTo(linkedSetOf()) { it.first.id }, exp.mapTo(linkedSetOf()) { it.first.id })
    }
    val partial = totals.excluded > 0 || previous.excluded > 0
    val comparable = !partial && previous.count > 0 && totals.count > 0
    val tips = buildList {
        if (partial) {
            add(MonthTip("Нужны курсы валют", "Часть операций не вошла в расчёт. Обновите курсы или включите автоконвертацию, чтобы получить точные советы."))
        } else if (totals.count == 0) {
            add(MonthTip("Начните с учёта", "За выбранный период нет фактических операций. Добавьте доходы и расходы, чтобы появились персональные выводы."))
        } else {
            if (totals.income == 0.0) add(MonthTip("Проверьте доходы", "В этом периоде доходы не записаны. Добавьте их, чтобы корректно оценить долю накоплений."))
            else if (totals.net < 0) add(MonthTip("Расходы выше доходов", "Проверьте обязательные платежи и перенесите необязательные покупки, если это удобно. Разница: ${money(abs(totals.net), currency)}."))
            else if (totals.net > 0) add(MonthTip("Есть положительный остаток", "Доходы превысили расходы на ${money(totals.net, currency)}. После обязательных платежей можно направить часть остатка в резерв."))
            if (comparable && totals.expense < previous.expense) {
                add(MonthTip("Темп расходов ниже", "За сравнимый период потрачено на ${money(previous.expense - totals.expense, currency)} меньше. Проверьте, не отложены ли обязательные платежи."))
            }
            // Suggest only categories the user allocated to discretionary spending;
            // a 10% scenario is a hypothetical target, not predicted savings.
            val discretionary = categories.filter { it.name in wantsCategories && it.amount > 0 }
            if (discretionary.isNotEmpty()) {
                val target = discretionary.maxByOrNull { it.amount }!!
                add(MonthTip("Резерв в категории «${target.name}»", "Покупок: ${target.count}, затраты ${money(target.amount, currency)}. Если добровольно сократить необязательную часть трат на 10%, ориентир экономии:", target.amount * .10))
                if (comparable) {
                    val growing = discretionary.filter { it.previous > 0 && it.amount > it.previous }.maxByOrNull { it.amount - it.previous }
                    if (growing != null) add(MonthTip("Рост категории «${growing.name}»", "Расходы выросли на ${money(growing.amount - growing.previous, currency)}. Просмотрите повторяющиеся и необязательные платежи."))
                }
            }
            if (isEmpty()) add(MonthTip("Проверьте структуру трат", "Посмотрите крупные категории и выберите одну, для которой удобно установить лимит."))
        }
    }.take(3)
    return MonthlyReport(currentWindow, prevWindow, totals, previous, categories, weeks, tips, partial, comparable,
        current.filter { it.first.income }.mapTo(linkedSetOf()) { it.first.id }, current.filterNot { it.first.income }.mapTo(linkedSetOf()) { it.first.id })
}
