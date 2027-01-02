package com.example.vipfinance

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar

// Month ordinal is independent of month length. All allocation changes use integer kopecks.
internal fun allocationMonth(now: Long): Int = Calendar.getInstance().apply { timeInMillis = now }.let {
    it.get(Calendar.YEAR) * 12 + it.get(Calendar.MONTH)
}
private fun allocationStart(month: Int): Long = Calendar.getInstance().apply {
    clear(); set(month / 12, month % 12, 1, 0, 0, 0)
}.timeInMillis

internal fun allocationMinor(amount: Double): Long? = if (!amount.isFinite()) null else runCatching {
    BigDecimal.valueOf(amount).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
}.getOrNull()?.takeIf { it in -100_000_000_000_000L..100_000_000_000_000L }

internal fun allocationEntries(value: String): Map<Int, Long> = value.split(';').mapNotNull { entry ->
    val parts = entry.split(':')
    val month = parts.getOrNull(0)?.toIntOrNull()
    val minor = parts.getOrNull(1)?.toLongOrNull()
    if (parts.size == 2 && month != null && month in 12000..120000 && minor != null && minor in -100_000_000_000_000L..100_000_000_000_000L) month to minor else null
}.toMap()
private fun allocationEncode(entries: Map<Int, Long>): String = entries.toSortedMap().entries.joinToString(";") { "${it.key}:${it.value}" }
internal fun isMonthlyBudget(budget: Budget): Boolean = budget.period == "Месяц" || budget.period.isBlank()
internal fun allocationAdjustment(budget: Budget, now: Long): Double =
    if (isMonthlyBudget(budget)) (allocationEntries(budget.monthlyAllocationChanges)[allocationMonth(now)] ?: 0L) / 100.0 else 0.0

/** An edit preserves the already committed allocation movement for the selected month.
 *  New rollover begins this month, never in the unrecorded past. Changing matching
 *  criteria restarts carryover, since prior expenses cannot be reclassified safely. */
internal fun configureBudgetAllocation(old: Budget?, draft: Budget, rollover: Boolean, now: Long = System.currentTimeMillis()): Budget {
    if (!isMonthlyBudget(draft)) return draft.copy(rolloverStartMonth = 0, rolloverLimits = "", monthlyAllocationChanges = "")
    val month = allocationMonth(now)
    val existing = old?.takeIf { isMonthlyBudget(it) && it.currency == draft.currency }
    val sameCriteria = existing != null && existing.category == draft.category && existing.accountName == draft.accountName &&
        (existing.matchingMode == draft.matchingMode || (existing.matchingMode == BUDGET_MATCH_LEGACY && draft.matchingMode == BUDGET_MATCH_CATEGORY)) &&
        (draft.matchingMode != BUDGET_MATCH_SMART || existing.name == draft.name)
    val origin = if (!rollover) 0 else if (sameCriteria && existing!!.rolloverStartMonth in 1..month) existing.rolloverStartMonth else month
    val history = if (origin != 0 && sameCriteria && existing!!.rolloverStartMonth == origin) allocationEntries(existing.rolloverLimits).toMutableMap() else mutableMapOf()
    if (origin != 0) allocationMinor(draft.limit)?.let { history[month] = it }
    return draft.copy(rolloverStartMonth = origin, rolloverLimits = allocationEncode(history),
        monthlyAllocationChanges = existing?.monthlyAllocationChanges.orEmpty())
}

private fun allocationExpenseMinor(t: Transaction, budget: Budget, auto: Boolean, rates: Map<String, Double>): Long? {
    if (t.currency == budget.currency) return allocationMinor(t.amount)
    if (!auto) return null
    val from = rates[t.currency]?.takeIf { it.isFinite() && it > 0 } ?: return null
    val to = rates[budget.currency]?.takeIf { it.isFinite() && it > 0 } ?: return null
    return allocationMinor(t.amount / from * to)
}

internal data class MonthlyAllocation(val base: Double, val carry: Double, val adjustment: Double, val effective: Double, val known: Boolean = true)

/** Carry is derived from completed calendar months, so opening the app multiple
 *  times never awards it twice and late edits to recorded expenses are reflected.
 *  Overspending never produces a positive rollover. Missing exchange rates make
 *  the allocation unknown, rather than inventing a balance. */
internal fun budgetAllocation(budget: Budget, transactions: List<Transaction>, auto: Boolean, rates: Map<String, Double>,
                              now: Long = System.currentTimeMillis()): MonthlyAllocation {
    if (!isMonthlyBudget(budget)) return MonthlyAllocation(budget.limit, 0.0, 0.0, budget.limit)
    val month = allocationMonth(now)
    val adjustments = allocationEntries(budget.monthlyAllocationChanges)
    val history = allocationEntries(budget.rolloverLimits).toSortedMap()
    if (budget.rolloverStartMonth == 0 && adjustments.isEmpty()) return MonthlyAllocation(budget.limit, 0.0, 0.0, budget.limit)
    val base = allocationMinor(budget.limit) ?: return MonthlyAllocation(budget.limit, 0.0, 0.0, Double.NaN, false)
    fun baseAt(m: Int): Long = history.entries.lastOrNull { it.key <= m }?.value ?: base
    var carry = 0L
    val origin = budget.rolloverStartMonth
    val delta = adjustments[month] ?: 0L
    if (origin in 1..month && month - origin > 1200) return MonthlyAllocation(base / 100.0, 0.0, delta / 100.0, Double.NaN, false)
    if (origin in 1..month) {
        val spent = transactions.asSequence().filter { it.timestamp >= allocationStart(origin) && it.timestamp < allocationStart(month) && matchesBudgetTransaction(budget, it) }.distinctBy { it.id }.groupBy { allocationMonth(it.timestamp) }
        for (m in origin until month) {
            val sums = spent[m].orEmpty().map { allocationExpenseMinor(it, budget, auto, rates) }
            if (sums.any { it == null }) return MonthlyAllocation(baseAt(month) / 100.0, 0.0, delta / 100.0, Double.NaN, false)
            carry = (carry + baseAt(m) + (adjustments[m] ?: 0L) - sums.filterNotNull().sum()).coerceAtLeast(0)
        }
    }
    val effectiveBase = if (origin in 1..month) baseAt(month) else base
    val effective = effectiveBase + carry + delta
    return MonthlyAllocation(effectiveBase / 100.0, carry / 100.0, delta / 100.0, effective / 100.0)
}

internal fun budgetEffectiveLimit(budget: Budget, transactions: List<Transaction>, auto: Boolean, rates: Map<String, Double>, now: Long = System.currentTimeMillis()): Double =
    budgetAllocation(budget, transactions, auto, rates, now).effective

/** This changes only two allocation records, leaving account balances, operations
 *  and regular base limits untouched. Reject cross-currency or spent money. */
internal fun redistributeBudget(budgets: List<Budget>, sourceId: Long, targetId: Long, amount: Double,
                               transactions: List<Transaction>, auto: Boolean, rates: Map<String, Double>,
                               now: Long = System.currentTimeMillis()): List<Budget>? {
    if (sourceId == targetId) return null
    val from = budgets.singleOrNull { it.id == sourceId } ?: return null
    val to = budgets.singleOrNull { it.id == targetId } ?: return null
    if (!isMonthlyBudget(from) || !isMonthlyBudget(to) || from.currency != to.currency) return null
    val minor = allocationMinor(amount)?.takeIf { it > 0 && kotlin.math.abs(amount - it / 100.0) < .0000001 } ?: return null
    val fromLimit = allocationMinor(budgetEffectiveLimit(from, transactions, auto, rates, now)) ?: return null
    if (allocationMinor(budgetEffectiveLimit(to, transactions, auto, rates, now)) == null || to.limit <= 0.0) return null
    val spent = budgetMatchingTransactions(from, transactions, now).map { allocationExpenseMinor(it, from, auto, rates) }
    if (spent.any { it == null } || fromLimit - spent.filterNotNull().sum() < minor || fromLimit - minor < 0) return null
    val month = allocationMonth(now)
    fun change(b: Budget, d: Long): Budget? {
        val entries = allocationEntries(b.monthlyAllocationChanges).toMutableMap()
        val value = (entries[month] ?: 0L) + d
        if (value !in -100_000_000_000_000L..100_000_000_000_000L) return null
        entries[month] = value
        return b.copy(monthlyAllocationChanges = allocationEncode(entries))
    }
    val changedSource = change(from, -minor) ?: return null
    val changedTarget = change(to, minor) ?: return null
    return budgets.map { if (it.id == sourceId) changedSource else if (it.id == targetId) changedTarget else it }
}

/** A deliberate zero or late-adjustment shortfall is different from an invalid
 * imported base limit. No ratio is invented when the denominator is nonpositive. */
internal fun allocationUsage(budget: Budget, spent: Double, effective: Double): BudgetUsage {
    if (budget.limit > 0 && budget.limit.isFinite() && spent.isFinite() && spent >= 0.0 && effective.isFinite() && effective <= 0.0 &&
        (budget.rolloverStartMonth > 0 || budget.monthlyAllocationChanges.isNotBlank())) {
        return if (spent == 0.0 && effective == 0.0) BudgetUsage(BudgetLevel.EXHAUSTED, "Лимит исчерпан", "—", 1f)
        else BudgetUsage(BudgetLevel.EXCEEDED, "Лимит превышен", "—", 1f)
    }
    return budgetUsage(spent,effective)
}
