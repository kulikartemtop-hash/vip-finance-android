package com.example.vipfinance

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

internal enum class CashFlowKind { INCOME, EXPENSE, SURPLUS, SHORTFALL }

/** Values are integer hundredths of the displayed currency, not Float drawing coordinates.
 * The two sides of the diagram conserve exactly the same displayed monetary amount. */
internal data class CashFlowBand(
    val key: String,
    val label: String,
    val minor: BigDecimal,
    val kind: CashFlowKind,
    val operationIds: Set<Long>,
    val grouped: Boolean = false
)

internal data class CashFlowGraph(
    val currency: String,
    val incomeMinor: BigDecimal,
    val expenseMinor: BigDecimal,
    val left: List<CashFlowBand>,
    val right: List<CashFlowBand>
) {
    val totalMinor: BigDecimal get() = incomeMinor.max(expenseMinor)
    val netMinor: BigDecimal get() = incomeMinor.subtract(expenseMinor)
    val operationIds: Set<Long> get() = (left + right).flatMap { it.operationIds }.toSet()
}

internal data class CashFlowGraphs(val graphs: List<CashFlowGraph>, val nativeCurrencyMode: Boolean)

private data class FlowInput(val tx: Transaction, val amount: BigDecimal)
private data class FlowGroup(val key: String, val label: String, val rawMinor: BigDecimal, val ids: Set<Long>, val grouped: Boolean)

private fun validRate(rate: Double?): Boolean = rate != null && rate.isFinite() && rate > 0.0

/** Input is the selected analytics period and account scope. Only recorded facts enter the flow.
 * A missing rate or disabled conversion never results in adding unlike currencies.
 * In integrations with a strict converted period list this also reconciles with the analytics KPIs. */
internal fun calculateCashFlowGraphs(
    periodTransactions: List<Transaction>,
    currency: String,
    auto: Boolean,
    rates: Map<String, Double>,
    now: Long = System.currentTimeMillis()
): CashFlowGraphs {
    val actual = periodTransactions.filter { it.balanceApplied && it.operationType != "transfer" &&
        it.timestamp <= now && it.amount.isFinite() && it.amount > 0.0 }.distinctBy { it.id }
    if (actual.isEmpty()) return CashFlowGraphs(emptyList(), false)
    val foreign = actual.any { it.currency != currency }
    val canConvertAll = !foreign || (auto && actual.all { t ->
        t.currency == currency || (validRate(rates[t.currency]) && validRate(rates[currency]) &&
            conv(t.amount, t.currency, currency, true, rates).let { it.isFinite() && it > 0.0 })
    })
    val nativeMode = !canConvertAll
    val groups = if (nativeMode) actual.groupBy { it.currency }.entries.sortedWith(
        compareBy<Map.Entry<String, List<Transaction>>> { it.key != currency }.thenBy { it.key }
    ).map { it.key to it.value } else listOf(currency to actual)
    val graphs = groups.map { (unit, transactions) ->
        val values = transactions.map { t ->
            FlowInput(t, BigDecimal.valueOf(if (nativeMode || t.currency == unit) t.amount else conv(t.amount, t.currency, unit, true, rates)))
        }
        val incomes = values.filter { it.tx.income }
        val expenses = values.filterNot { it.tx.income }
        val left = makeBands(incomes, CashFlowKind.INCOME)
        val right = makeBands(expenses, CashFlowKind.EXPENSE)
        val inc = left.fold(BigDecimal.ZERO) { a, b -> a.add(b.minor) }
        val exp = right.fold(BigDecimal.ZERO) { a, b -> a.add(b.minor) }
        val allIds = transactions.map { it.id }.toSet()
        CashFlowGraph(unit, inc, exp,
            if (exp > inc) left + CashFlowBand("shortfall",
                uniqueSyntheticLabel("Дефицит периода", (left + right).map { it.label }.toSet(), "расчёт"),
                exp.subtract(inc), CashFlowKind.SHORTFALL, allIds) else left,
            if (inc > exp) right + CashFlowBand("surplus",
                uniqueSyntheticLabel("Остаток периода", (left + right).map { it.label }.toSet(), "расчёт"),
                inc.subtract(exp), CashFlowKind.SURPLUS, allIds) else right)
    }
    return CashFlowGraphs(graphs, nativeMode)
}

private fun uniqueSyntheticLabel(base: String, used: Set<String>, marker: String): String {
    var candidate = base
    while (candidate in used) candidate += " · $marker"
    return candidate
}

private fun makeBands(items: List<FlowInput>, kind: CashFlowKind): List<CashFlowBand> {
    val groups = items.groupBy { it.tx.category.ifBlank { "Без категории" } }
        .map { (name, values) ->
            FlowGroup("${kind.name}:category:$name", name,
                values.fold(BigDecimal.ZERO) { a, v -> a.add(v.amount.movePointRight(2)) },
                values.map { it.tx.id }.toSet(), false)
        }.sortedWith(compareByDescending<FlowGroup> { it.rawMinor }.thenBy { it.label })
    // Cap the number of branches, but preserve every operation in the grouped branch.
    // The group key uses a separate namespace and cannot collide with a real category name.
    val shown = if (groups.size <= 5) groups else {
        val rest = groups.drop(4)
        groups.take(4) + FlowGroup("${kind.name}:grouped",
            uniqueSyntheticLabel("Другие категории (${rest.size})", groups.map { it.label }.toSet(), "группа"),
            rest.fold(BigDecimal.ZERO) { a, v -> a.add(v.rawMinor) }, rest.flatMap { it.ids }.toSet(), true)
    }
    if (shown.isEmpty()) return emptyList()
    // Largest remainder rounding ensures visible category amounts add exactly to the rounded total.
    val amounts = shown.map { it.rawMinor.setScale(0, RoundingMode.FLOOR) }.toMutableList()
    val roundedTotal = shown.fold(BigDecimal.ZERO) { a, v -> a.add(v.rawMinor) }.setScale(0, RoundingMode.HALF_EVEN)
    val leftover = roundedTotal.subtract(amounts.fold(BigDecimal.ZERO) { a, b -> a.add(b) }).intValueExact()
    val remainderOrder = shown.indices.sortedWith(compareByDescending<Int> { shown[it].rawMinor.subtract(amounts[it]) }.thenBy { it })
    remainderOrder.take(leftover).forEach { i -> amounts[i] = amounts[i].add(BigDecimal.ONE) }
    return shown.mapIndexed { i, group -> CashFlowBand(group.key, group.label, amounts[i], kind, group.ids, group.grouped) }
}

internal fun cashFlowFraction(minor: BigDecimal, total: BigDecimal): Float =
    if (total.signum() <= 0) 0f else minor.divide(total, 12, RoundingMode.HALF_UP).toFloat().coerceIn(0f, 1f)

internal fun cashFlowMoney(minor: BigDecimal, currency: String): String {
    val format = DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale.getDefault()).apply {
        groupingSeparator = ' '
        decimalSeparator = ','
    })
    return (if (minor.signum() < 0) "−" else "") + sym(currency) + format.format(minor.abs().movePointLeft(2))
}

internal fun cashFlowDrilldownCaption(band: CashFlowBand): String = when (band.kind) {
    CashFlowKind.INCOME -> "Sankey • Доходы: ${band.label}"
    CashFlowKind.EXPENSE -> "Sankey • Расходы: ${band.label}"
    CashFlowKind.SURPLUS -> "Sankey • Расчёт остатка: доходы и расходы"
    CashFlowKind.SHORTFALL -> "Sankey • Расчёт дефицита: доходы и расходы"
}
