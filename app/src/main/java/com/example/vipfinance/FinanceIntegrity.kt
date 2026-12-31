package com.example.vipfinance

import kotlin.math.min

/** Account names are the legacy account identity. Keep every balance, never merge duplicates. */
internal fun uniqueAccountNames(accounts: List<Account>): List<Account> {
    val reserved = accounts.mapTo(mutableSetOf()) { it.name }
    val seen = mutableSetOf<String>()
    return accounts.map { account ->
        if (seen.add(account.name)) account
        else {
            var suffix = 2
            var candidate: String
            do {
                candidate = "${account.name} (${suffix++})"
            } while (reserved.any { it.equals(candidate, ignoreCase = true) })
            reserved.add(candidate)
            seen.add(candidate)
            account.copy(name = candidate)
        }
    }
}

internal fun isDuplicateAccountName(name: String, otherNames: List<String>): Boolean =
    otherNames.any { it.trim().equals(name.trim(), ignoreCase = true) }

internal fun rateFactor(from: String, to: String, rates: Map<String, Double>): Double? {
    if (from == to) return 1.0
    val fromRate = rates[from]?.takeIf { it.isFinite() && it > 0.0 } ?: return null
    val toRate = rates[to]?.takeIf { it.isFinite() && it > 0.0 } ?: return null
    return (toRate / fromRate).takeIf { it.isFinite() && it > 0.0 }
}

internal fun transactionValidationError(transaction: Transaction, accounts: List<Account>, rates: Map<String, Double>): String? {
    if (!transaction.amount.isFinite() || transaction.amount <= 0.0) return "Введите корректную сумму"
    val source = accounts.singleOrNull { it.name == transaction.accountName } ?: return "Выберите корректный счёт"
    if (transaction.operationType != "transfer") return null
    if (transaction.toAccountName == source.name) return "Счета отправления и получения должны отличаться"
    val target = accounts.singleOrNull { it.name == transaction.toAccountName } ?: return "Выберите другой счёт для перевода"
    val converted = transaction.transferTargetAmount ?: rateFactor(source.currency, target.currency, rates)?.let { transaction.amount * it }
    if (converted == null || !converted.isFinite() || converted <= 0.0) return "Нет актуального курса для перевода между валютами"
    return null
}

internal data class RoundUpAllocation(val goalId: Long, val debit: Double, val credit: Double)

/** Limit the debit to the exact remaining goal contribution, even between currencies. */
internal fun calculateRoundUp(amount: Double, step: Int, available: Double, sourceCurrency: String, goal: Goal, rates: Map<String, Double>): RoundUpAllocation? {
    if (step <= 0 || !amount.isFinite() || amount <= 0.0 || !available.isFinite()) return null
    val remaining = goal.target - goal.saved
    if (!remaining.isFinite() || remaining <= 0.0) return null
    val remainder = amount % step.toDouble()
    if (remainder <= 0.001) return null
    val factor = rateFactor(sourceCurrency, goal.currency, rates) ?: return null
    val debit = min(step.toDouble() - remainder, remaining / factor)
    if (!debit.isFinite() || debit <= 0.001 || available + 0.000001 < debit) return null
    val credit = min(remaining, debit * factor)
    if (!credit.isFinite() || credit <= 0.0) return null
    return RoundUpAllocation(goal.id, debit, credit)
}

/** Account names are references in multiple persisted features; deleting a linked account would orphan them. */
internal fun accountHasLinks(
    name: String,
    transactions: List<Transaction>,
    budgets: List<Budget> = emptyList(),
    templates: List<QuickTemplate> = emptyList(),
    subscriptions: List<Subscription> = emptyList(),
    cashbackRules: List<CashbackRule> = emptyList()
): Boolean = transactions.any { it.accountName == name || it.toAccountName == name } ||
    budgets.any { it.accountName == name } || templates.any { it.accountName == name } ||
    subscriptions.any { it.accountName == name } || cashbackRules.any { it.accountName == name }
