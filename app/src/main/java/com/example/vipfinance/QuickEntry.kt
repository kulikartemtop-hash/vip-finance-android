package com.example.vipfinance

import java.util.Calendar

/** Only an unambiguous and visible account may be preselected on a new operation.
 * Hidden accounts remain available for intentional manual selection. */
internal fun preferredQuickAccount(accounts: List<Account>, remembered: String?): String =
    accounts.singleOrNull { !it.hidden && it.name == remembered && accounts.count { a -> a.name == it.name } == 1 }?.name
        ?: accounts.firstOrNull { !it.hidden && accounts.count { a -> a.name == it.name } == 1 }?.name.orEmpty()

/** Use recorded history, not attempted/cancelled entries. Income/expense never share suggestions. */
internal fun frequentQuickCategories(
    categories: List<Category>,
    transactions: List<Transaction>,
    kind: String,
    now: Long = System.currentTimeMillis()
): List<Category> {
    if (kind !in setOf("income", "expense")) return emptyList()
    val eligible = categories.filter { it.kind == kind }.distinctBy { it.name }
    val start = Calendar.getInstance().apply { timeInMillis = now; add(Calendar.DAY_OF_YEAR, -90) }.timeInMillis
    val usage = transactions.asSequence()
        .filter { it.operationType == kind && it.income == (kind == "income") && it.balanceApplied &&
            it.timestamp in start..now && it.amount.isFinite() && it.amount > 0.0 }
        .distinctBy { it.id }
        .groupBy { it.category }
    return eligible.filter { it.name in usage }
        .sortedWith(compareByDescending<Category> { usage.getValue(it.name).size }
            .thenByDescending { usage.getValue(it.name).maxOf { tx -> tx.timestamp } }
            .thenBy { it.name })
        .take(4)
}

internal fun quickEntryTitle(description: String, category: String, kind: String): String =
    description.trim().ifBlank { category.trim().ifBlank { if (kind == "income") "Доход" else "Расход" } }

internal enum class ExpensePreviewStatus { READY, HIDDEN_ACCOUNT, OTHER_DATE, UNAVAILABLE }

internal data class DailyExpensePreview(
    val status: ExpensePreviewStatus,
    val currency: String,
    val before: Double? = null,
    val after: Double? = null
)

/** Read-only counterfactual, using exactly the financial pulse's existing budget calculation.
 * Simulate the real account debit, today's new transaction and any automatic savings debit.
 * Cannot mutate a list, preferences, goals or transactions. */
internal fun previewDailyExpense(
    draft: Transaction,
    accounts: List<Account>,
    transactions: List<Transaction>,
    budgets: List<Budget>,
    reminders: List<Reminder>,
    debts: List<Debt>,
    subscriptions: List<Subscription>,
    currency: String,
    autoConversion: Boolean,
    rates: Map<String, Double>,
    roundUpStep: Int = 0,
    roundUpGoal: Goal? = null,
    now: Long = System.currentTimeMillis()
): DailyExpensePreview {
    fun unavailable(status: ExpensePreviewStatus = ExpensePreviewStatus.UNAVAILABLE) = DailyExpensePreview(status, currency)
    if (draft.income || draft.operationType != "expense" || transactionValidationError(draft, accounts, rates) != null)
        return unavailable()
    val account = accounts.single { it.name == draft.accountName }
    if (account.hidden) return unavailable(ExpensePreviewStatus.HIDDEN_ACCOUNT)
    val today = startOfDay(Calendar.getInstance().apply { timeInMillis = now }).timeInMillis
    if (draft.timestamp !in today..now) return unavailable(ExpensePreviewStatus.OTHER_DATE)
    if (draft.currency != account.currency) return unavailable()
    // New operation only. A reserved synthetic ID prevents collisions with any existing transaction.
    var syntheticId = Long.MIN_VALUE
    val knownIds = transactions.mapTo(hashSetOf()) { it.id }
    while (syntheticId in knownIds) syntheticId++
    val candidate = draft.copy(id = syntheticId, balanceApplied = true,
        recurringId = if (draft.repeat != "Не повторять") (draft.recurringId ?: syntheticId) else null,
        roundUpGoalId = null, roundUpDebit = null, roundUpCredit = null)
    val afterExpense = account.balance - candidate.amount
    val savingsDebit = if (candidate.category != "Цели" && roundUpGoal != null)
        calculateRoundUp(candidate.amount, roundUpStep, afterExpense, account.currency, roundUpGoal, rates)?.debit ?: 0.0
        else 0.0
    val newBalance = afterExpense - savingsDebit
    if (!newBalance.isFinite()) return unavailable()
    val simulatedAccounts = accounts.map { if (it.name == account.name) it.copy(balance = newBalance) else it }
    val before = calculateFinancialPulse(accounts, transactions, budgets, reminders, debts,
        subscriptions, currency, autoConversion, rates, now).availableToday
    val after = calculateFinancialPulse(simulatedAccounts, transactions + candidate, budgets,
        reminders, debts, subscriptions, currency, autoConversion, rates, now).availableToday
    if (before == null || after == null || !before.isFinite() || !after.isFinite()) return unavailable()
    return DailyExpensePreview(ExpensePreviewStatus.READY, currency, before, after)
}
