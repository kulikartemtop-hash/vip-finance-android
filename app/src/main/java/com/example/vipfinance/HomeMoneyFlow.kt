package com.example.vipfinance

import java.util.Calendar

internal data class MonthMoney(val income: Double, val expense: Double, val dailyNet: List<Double>, val categoryExpenses: List<Pair<String, Double>>,
    val incomeIds: Set<Long> = emptySet(), val expenseIds: Set<Long> = emptySet(), val categoryIds: Map<String, Set<Long>> = emptyMap(), val omitted: Int = 0
) { val operationIds: Set<Long> get() = incomeIds + expenseIds }

internal fun monthMoney(transactions: List<Transaction>, account: String?, currency: String, auto: Boolean, rates: Map<String, Double>, now: Long = System.currentTimeMillis()): MonthMoney {
    val today = Calendar.getInstance().apply { timeInMillis = now }
    val start = (today.clone() as Calendar).apply {
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val days = today.get(Calendar.DAY_OF_MONTH)
    val daily = DoubleArray(days)
    val categories = linkedMapOf<String, Double>()
    val incomeIds = linkedSetOf<Long>()
    val expenseIds = linkedSetOf<Long>()
    val categoryIds = linkedMapOf<String, MutableSet<Long>>()
    var omitted = 0
    var income = 0.0
    var expense = 0.0
    val dayCal = Calendar.getInstance()
    transactions.filter { it.timestamp in start..now && it.balanceApplied && it.operationType != "transfer" && it.amount.isFinite() && it.amount > 0.0 && (account == null || it.accountName == account) }.forEach { t ->
        val value = analyticsAmount(t, currency, auto, rates)
        if (value == null) { omitted++; return@forEach }
        dayCal.timeInMillis = t.timestamp
        val index = dayCal.get(Calendar.DAY_OF_MONTH) - 1
        if (index !in daily.indices) return@forEach
        if (t.income) { income += value; daily[index] += value; incomeIds.add(t.id) }
        else { val label = t.category.ifBlank { "Без категории" }; expense += value; daily[index] -= value; categories[label] = (categories[label] ?: 0.0) + value; expenseIds.add(t.id); categoryIds.getOrPut(label) { linkedSetOf() }.add(t.id) }
    }
    var running = 0.0
    val netByDay = listOf(0.0) + daily.map { running += it; running }
    return MonthMoney(income, expense, netByDay, categories.entries.sortedByDescending { it.value }.map { it.key to it.value }, incomeIds, expenseIds, categoryIds.mapValues { it.value.toSet() }, omitted)
}

