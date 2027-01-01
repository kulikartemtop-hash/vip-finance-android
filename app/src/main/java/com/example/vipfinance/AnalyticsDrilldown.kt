package com.example.vipfinance

/** Immutable chart membership; IDs are carried from the same rows that were summed. */
internal data class OperationDrilldown(val caption: String, val ids: Set<Long>, val sourcePage: String)
internal data class ChartCategory(val label: String, val amount: Double, val ids: Set<Long>)
internal data class ChartDay(val label: String, val income: Double, val expense: Double, val incomeIds: Set<Long>, val expenseIds: Set<Long>) {
    val operationIds: Set<Long> get() = incomeIds + expenseIds
}

/** Actual, non-transfer activity only; hidden account transactions never enter private charts. */
internal fun factualAnalyticsTransactions(transactions: List<Transaction>, accounts: List<Account>, now: Long): List<Transaction> {
    val hidden = accounts.filter { it.hidden }.mapTo(hashSetOf()) { it.name }
    return transactions.filter {
        it.balanceApplied && it.operationType != "transfer" && it.accountName !in hidden &&
            it.timestamp <= now && it.amount.isFinite() && it.amount > 0.0
    }.distinctBy { it.id }
}

/** No raw fallback for a missing foreign-currency rate. The chart and drilldown totals agree. */
internal fun analyticsAmount(t: Transaction, currency: String, auto: Boolean, rates: Map<String, Double>): Double? {
    if (!t.amount.isFinite() || t.amount <= 0.0) return null
    if (t.currency == currency) return t.amount
    if (!auto) return null
    val from = rates[t.currency]?.takeIf { it.isFinite() && it > 0.0 } ?: return null
    val to = rates[currency]?.takeIf { it.isFinite() && it > 0.0 } ?: return null
    return (t.amount / from * to).takeIf { it.isFinite() && it > 0.0 }
}

internal fun chartCategories(transactions: List<Transaction>, currency: String, auto: Boolean, rates: Map<String, Double>): List<ChartCategory> =
    transactions.filterNot { it.income }.mapNotNull { t -> analyticsAmount(t, currency, auto, rates)?.let { t to it } }
        .groupBy { it.first.category.ifBlank { "Без категории" } }.map { (label, rows) ->
            ChartCategory(label, rows.sumOf { it.second }, rows.mapTo(linkedSetOf()) { it.first.id })
        }.sortedByDescending { it.amount }

internal fun groupedChartLabel(existing: Collection<String>, preferred: String): String {
    if (preferred !in existing) return preferred
    var i = 2
    while ("$preferred ($i)" in existing) i++
    return "$preferred ($i)"
}

/** The grouped tail is a union of actual categories, never a literal category-name filter. */
internal fun groupChartTail(categories: List<ChartCategory>, top: Int = 6, preferred: String = "Прочее"): List<ChartCategory> {
    val head = categories.take(top)
    val tail = categories.drop(top)
    return if (tail.isEmpty()) head else head + ChartCategory(
        groupedChartLabel(categories.map { it.label }, preferred), tail.sumOf { it.amount },
        tail.flatMapTo(linkedSetOf()) { it.ids }
    )
}

internal fun chartDay(label: String, rows: List<Transaction>, currency: String, auto: Boolean, rates: Map<String, Double>): ChartDay {
    val valid = rows.mapNotNull { t -> analyticsAmount(t, currency, auto, rates)?.let { t to it } }
    val income = valid.filter { it.first.income }
    val expense = valid.filterNot { it.first.income }
    return ChartDay(label, income.sumOf { it.second }, expense.sumOf { it.second },
        income.mapTo(linkedSetOf()) { it.first.id }, expense.mapTo(linkedSetOf()) { it.first.id })
}
