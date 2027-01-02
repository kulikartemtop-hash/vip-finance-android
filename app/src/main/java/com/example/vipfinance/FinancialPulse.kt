package com.example.vipfinance

import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Read-only estimate. Never creates transactions or assumes unrecorded income. */
internal data class PulseBudgetRisk(
    val name: String, val usedRatio: Double, val expectedRatio: Double, val limitKnown: Boolean
)

internal data class FinancialPulse(
    val currency: String,
    val days: Int,
    val horizon: Long,
    val incomeTitle: String?,
    val balance: Double?,
    val reserved: Double?,
    val spentToday: Double?,
    val variableToday: Double?,
    val todayAllowance: Double?,
    val availableToday: Double?,
    val projectedBalance: Double?,
    val averageDailyExpense: Double?,
    val budgetRisk: PulseBudgetRisk?,
    val budgetCount: Int,
    val incomplete: Boolean
)

private data class PulseEvent(val timestamp: Long, val title: String, val amount: Double, val currency: String,
                              val income: Boolean, val account: String, val category: String = "")

private fun pulseCalendar(time: Long) = Calendar.getInstance().apply { timeInMillis = time }
private fun pulseDay(time: Long) = startOfDay(pulseCalendar(time)).timeInMillis
private fun pulseAddDays(time: Long, days: Int) = pulseCalendar(time).apply { add(Calendar.DAY_OF_YEAR, days) }.timeInMillis
private fun pulseDays(start: Long, endExclusive: Long): Int {
    val c = pulseCalendar(pulseDay(start))
    var count = 0
    while (c.timeInMillis < endExclusive && count < 400) {
        c.add(Calendar.DAY_OF_YEAR, 1); count++
    }
    return count
}
private fun pulseName(s: String) = s.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
private fun pulseConversion(amount: Double, from: String, to: String, auto: Boolean, rates: Map<String, Double>): Double? {
    if (!amount.isFinite()) return null
    if (from == to) return amount
    if (!auto) return null
    val a = rates[from]?.takeIf { it.isFinite() && it > 0 } ?: return null
    val b = rates[to]?.takeIf { it.isFinite() && it > 0 } ?: return null
    return (amount / a * b).takeIf { it.isFinite() }
}

internal fun calculateFinancialPulse(
    accounts: List<Account>, transactions: List<Transaction>, budgets: List<Budget>,
    reminders: List<Reminder>, debts: List<Debt>, subscriptions: List<Subscription>,
    currency: String, autoConversion: Boolean, rates: Map<String, Double>,
    now: Long = System.currentTimeMillis()
): FinancialPulse {
    val visible = accounts.filterNot { it.hidden }
    val names = visible.mapTo(hashSetOf()) { it.name }
    val today = pulseDay(now)
    val tomorrow = pulseAddDays(today, 1)
    val monthEnd = endOfDay(pulseCalendar(now).apply { set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH)) }).timeInMillis
    val maxHorizon = endOfDay(pulseCalendar(pulseAddDays(today, 45))).timeInMillis
    var incomplete = false
    fun inBase(amount: Double, from: String): Double? = pulseConversion(amount, from, currency, autoConversion, rates).also {
        if (it == null) incomplete = true
    }
    fun sumBase(items: List<Pair<Double, String>>): Double {
        val sum = items.sumOf { (amount, from) -> inBase(amount, from) ?: 0.0 }
        if (!sum.isFinite()) { incomplete = true; return 0.0 }
        return sum
    }
    val balance = sumBase(visible.map { it.balance to it.currency })
    val relevant = transactions.filter { it.accountName in names && it.operationType != "transfer" && it.amount.isFinite() && it.amount > 0.0 }.distinctBy { it.id }
    val actual = relevant.filter { it.balanceApplied && it.timestamp <= now }
    val events = mutableListOf<PulseEvent>()
    fun event(t: Transaction, at: Long) = PulseEvent(at, t.title, t.amount, t.currency, t.income, t.accountName, t.category)
    // Explicit future entries already exist in the ledger but have not affected balances.
    relevant.filter { !it.balanceApplied && it.timestamp <= maxHorizon }.forEach { events.add(event(it, it.timestamp)) }
    // One latest seed per recurring series. Do not forecast each historical occurrence again.
    activeRecurringSeeds(transactions).filter { it.accountName in names && it.amount.isFinite() && it.amount > 0.0 }.forEach { latest ->
            var next = nextRecurringTimestamp(latest.timestamp, latest.repeat)
            var count = 0
            while (next <= maxHorizon && count++ < 180) {
                if (next > now) events.add(event(latest, next))
                val following = nextRecurringTimestamp(next, latest.repeat)
                if (following <= next) break
                next = following
            }
        }
    val nextIncome = events.filter { it.income && it.timestamp > now && pulseConversion(it.amount, it.currency, currency, autoConversion, rates) != null }
        .minByOrNull { it.timestamp }
    // Budget the full arrival day conservatively, without counting the incoming money.
    val horizon = nextIncome?.let { endOfDay(pulseCalendar(it.timestamp)).timeInMillis } ?: monthEnd
    val days = pulseDays(today, horizon + 1).coerceAtLeast(1)
    val planned = events.filter { !it.income && it.timestamp <= horizon }.toMutableList()
    fun samePayment(a: PulseEvent, b: PulseEvent): Boolean =
        pulseDay(a.timestamp) == pulseDay(b.timestamp) && pulseName(a.title) == pulseName(b.title) &&
            a.currency == b.currency && abs(a.amount - b.amount) < 0.005 &&
            (a.account.isBlank() || b.account.isBlank() || a.account == b.account)
    val settled = actual.filterNot { it.income }.map { event(it, it.timestamp) }
    // Only deduplicate exact known representations of the same dated payment; identical
    // independent scheduled transactions remain separate.
    fun addObligation(e: PulseEvent) {
        if (e.amount.isFinite() && e.amount > 0 && e.timestamp <= horizon &&
            planned.none { samePayment(it, e) } && settled.none { samePayment(it, e) }) planned.add(e)
    }
    fun dateSeries(at: Long, repeat: String, emit: (Long) -> Unit) {
        var date = at
        var count = 0
        // Include an overdue next payment once, not an invented backlog of recurring charges.
        if (date < today) {
            emit(date)
            while (date < today && count++ < 400) {
                val next = nextRecurringTimestamp(date, repeat)
                if (next <= date || next == Long.MAX_VALUE) return
                date = next
            }
        }
        count = 0
        while (date in today..horizon && count++ < 180) {
            emit(date)
            val next = nextRecurringTimestamp(date, repeat)
            if (next <= date) break
            date = next
        }
    }
    reminders.filter { !it.done && it.amount > 0.0 }.forEach { rem ->
        parseDateEnd(rem.date)?.let { date -> dateSeries(date, rem.repeat) {
            addObligation(PulseEvent(it, rem.title, rem.amount, "RUB", false, ""))
        } }
    }
    debts.filter { it.mine && it.outstanding() > 0.0 }.forEach { debt ->
        parseDateEnd(debt.dueDate)?.let {
            addObligation(PulseEvent(it, debt.person, debt.outstanding(), debt.currency, false, ""))
        }
    }
    // A real/explicit planned operation can represent one subscription payment only.
    // Two independent identical subscriptions must still reserve two payments.
    val matchedPlanned = mutableSetOf<Int>()
    val matchedSettled = mutableSetOf<Int>()
    subscriptions.filter { it.active && (it.accountName.isBlank() || it.accountName in names) }.forEach { sub ->
        fun addSubscription(date: Long) {
            val event = PulseEvent(date, sub.name, sub.amount, sub.currency, false, sub.accountName, sub.category)
            if (!event.amount.isFinite() || event.amount <= 0.0 || event.timestamp > horizon) return
            val actualIndex = settled.indices.firstOrNull { it !in matchedSettled && samePayment(settled[it], event) }
            if (actualIndex != null) { matchedSettled += actualIndex; return }
            val plannedIndex = planned.indices.firstOrNull { it !in matchedPlanned && samePayment(planned[it], event) }
            if (plannedIndex != null) { matchedPlanned += plannedIndex; return }
            matchedPlanned += planned.size
            planned.add(event)
        }
        subscriptionDate(sub.nextDate)?.takeIf { it < today }?.let(::addSubscription)
        subscriptionDates(sub, today, horizon).forEach(::addSubscription)
    }
    val reserved = sumBase(planned.map { it.amount to it.currency })
    val allToday = actual.filter { !it.income && it.timestamp >= today && it.timestamp < tomorrow }
    val spentToday = sumBase(allToday.map { it.amount to it.currency })
    // Estimate normal spending using completed days, excluding recurring payments and known
    // subscription charges so reserved fixed payments are not counted twice.
    fun discretionary(t: Transaction): Boolean =
        !t.income && t.repeat == "Не повторять" && t.recurringId == null &&
            subscriptions.none { sub -> pulseName(sub.name) == pulseName(t.title) &&
                sub.currency == t.currency && abs(sub.amount - t.amount) < 0.005 }
    val historyStart = pulseAddDays(today, -30)
    val evidence = actual.filter { it.timestamp in historyStart until today }
    val observedDays = evidence.minOfOrNull { pulseDay(it.timestamp) }?.let { pulseDays(it, today) } ?: 0
    val average = if (observedDays >= 7) sumBase(evidence.filter(::discretionary).map { it.amount to it.currency }) / observedDays else null
    val variableToday = sumBase(allToday.filter(::discretionary).map { it.amount to it.currency })
    val free = balance - reserved
    val startingFree = max(0.0, free + variableToday)
    val allowance = startingFree / days
    // Today’s expenses are already reflected in current balances; add them back once to
    // recover the starting-day envelope before subtracting them from today's share.
    val todayAvailable = min(max(0.0, free), max(0.0, allowance - variableToday))
    val forecast = free - (average?.let { max(0.0, it - variableToday) + it * (days - 1) } ?: 0.0)
    val budgetRisks = budgets.mapNotNull { b ->
        val effectiveLimit = budgetEffectiveLimit(b, transactions, autoConversion, rates, now)
        if (!effectiveLimit.isFinite()) return@mapNotNull PulseBudgetRisk(b.name, 0.0, 0.0, false)
        if (effectiveLimit <= 0.0) return@mapNotNull if (b.limit > 0.0) PulseBudgetRisk(b.name, 0.0, 0.0, false) else null
        val matching = budgetMatchingTransactions(b, transactions, now)
        val converted = matching.map { pulseConversion(it.amount, it.currency, b.currency, autoConversion, rates) }
        if (converted.any { it == null }) return@mapNotNull PulseBudgetRisk(b.name, 0.0, 0.0, false)
        val spent = converted.filterNotNull().sum()
        val bounds = budgetPeriodBounds(b.period, now)
        val periodDays = pulseDays(bounds.start, bounds.end).coerceAtLeast(1)
        val elapsed = pulseDays(bounds.start, min(tomorrow, bounds.end)).coerceIn(1, periodDays)
        val pending = planned.filter { !it.income && it.timestamp in max(now, bounds.start) until bounds.end }
            .filter { e -> e.category.isNotBlank() && matchesBudgetTransaction(b, Transaction(title = e.title, amount = e.amount, income = false, accountName = e.account, category = e.category, timestamp = e.timestamp, currency = e.currency)) }
        val future = pending.map { pulseConversion(it.amount, it.currency, b.currency, autoConversion, rates) }
        if (future.any { it == null }) return@mapNotNull PulseBudgetRisk(b.name, 0.0, 0.0, false)
        val used = spent / effectiveLimit
        val expected = max(used * periodDays / elapsed, (spent + future.filterNotNull().sum()) / effectiveLimit)
        PulseBudgetRisk(b.name, used, expected, true)
    }
    val risk = budgetRisks.filter { it.limitKnown }.maxWithOrNull(compareBy<PulseBudgetRisk> { if (it.usedRatio >= 1.0) 1 else 0 }.thenBy { max(it.usedRatio, it.expectedRatio) })
        ?: budgetRisks.firstOrNull()
    val usable = visible.isNotEmpty() && !incomplete
    return FinancialPulse(currency, days, horizon, nextIncome?.title, balance.takeIf { usable }, reserved.takeIf { usable },
        spentToday.takeIf { usable }, variableToday.takeIf { usable }, allowance.takeIf { usable }, todayAvailable.takeIf { usable },
        forecast.takeIf { usable }, average.takeIf { usable }, risk, budgets.size, incomplete || budgetRisks.any { !it.limitKnown })
}
