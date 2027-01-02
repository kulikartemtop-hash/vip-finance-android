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
    if (source.currency != transaction.currency) return "Валюта операции не совпадает с валютой счёта"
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

/** Owner ledger mutations are prepared in memory and committed atomically, never half-applied. */
internal data class CoreLedger(val accounts: List<Account>, val transactions: List<Transaction>, val goals: List<Goal>)

internal fun reverseCoreTransaction(ledger: CoreLedger, id: Long, rates: Map<String, Double>): CoreLedger? {
    val t = ledger.transactions.singleOrNull { it.id == id } ?: return null
    if (t.splitTotal != null || t.reimbursementDebtId != null) return null
    if (!t.balanceApplied) return ledger.copy(transactions = ledger.transactions.filterNot { it.id == id })
    val source = ledger.accounts.singleOrNull { it.name == t.accountName && it.currency == t.currency } ?: return null
    var goals = ledger.goals
    val accounts = if (t.operationType == "transfer") {
        val target = ledger.accounts.singleOrNull { it.name == t.toAccountName && it.name != source.name } ?: return null
        // New transfers always store their exact credited amount. For old legacy rows use
        // the available rate rather than silently treating different currencies as equal.
        val credited = t.transferTargetAmount ?: rateFactor(source.currency, target.currency, rates)?.let { t.amount * it } ?: return null
        if (!credited.isFinite() || credited <= 0.0) return null
        ledger.accounts.map {
            when (it.name) {
                source.name -> it.copy(balance = it.balance + t.amount)
                target.name -> it.copy(balance = it.balance - credited)
                else -> it
            }
        }
    } else {
        val goalId = t.roundUpGoalId
        val debit = t.roundUpDebit
        val credit = t.roundUpCredit
        val linkedGoal = !t.income && goalId != null && debit != null && debit.isFinite() && debit >= 0.0 &&
            credit != null && credit.isFinite() && credit > 0.0
        if (linkedGoal) {
            val current = goals.firstOrNull { it.id == goalId }
            // Avoid manufacturing a cash refund if the same linked contribution is no longer
            // present (e.g. user manually reset a goal). Do not reconstruct legacy metadata.
            if (current != null && current.saved + 0.000001 < credit!!) return null
            goals = goals.map { if (it.id == goalId) it.copy(saved = (it.saved - credit!!).coerceAtLeast(0.0)) else it }
        }
        val delta = if (t.income) -t.amount else t.amount
        ledger.accounts.map { if (it.name == source.name) it.copy(balance = it.balance + delta + if (linkedGoal) debit!! else 0.0) else it }
    }
    if (accounts.any { !it.balance.isFinite() } || goals.any { !it.saved.isFinite() }) return null
    return CoreLedger(accounts, ledger.transactions.filterNot { it.id == id }, goals)
}

/** A scheduled transfer posts with its fixed credited amount; legacy rows freeze the rate on posting.
 *  Merely reading history never posts split/reimbursement rows for the second time. */
internal fun postDueCoreTransactions(ledger: CoreLedger, rates: Map<String, Double>, now: Long): CoreLedger? {
    var accounts = ledger.accounts
    val posted = mutableSetOf<Long>()
    val transactions = ledger.transactions.map { t ->
        if (t.balanceApplied || t.timestamp > now || t.splitTotal != null || t.reimbursementDebtId != null ||
            transactionValidationError(t, accounts, rates) != null) return@map t
        val source = accounts.single { it.name == t.accountName }
        val target = if (t.operationType == "transfer") accounts.single { it.name == t.toAccountName } else null
        val credit = target?.let { t.transferTargetAmount ?: rateFactor(source.currency, it.currency, rates)?.let { f -> t.amount * f } }
        if (target != null && (credit == null || !credit.isFinite() || credit <= 0.0)) return@map t
        val next = accounts.map {
            when {
                target != null && it.name == source.name -> it.copy(balance = it.balance - t.amount)
                target != null && it.name == target.name -> it.copy(balance = it.balance + credit!!)
                it.name == source.name -> it.copy(balance = it.balance + if (t.income) t.amount else -t.amount)
                else -> it
            }
        }
        if (next.any { !it.balance.isFinite() }) return@map t
        accounts = next
        posted += t.id
        t.copy(balanceApplied = true, transferTargetAmount = credit ?: t.transferTargetAmount)
    }
    return if (posted.isEmpty()) null else ledger.copy(accounts = accounts, transactions = transactions)
}

/** One live seed per series; a latest edited occurrence with repeat disabled stops the series. */
internal fun activeRecurringSeeds(transactions: List<Transaction>): List<Transaction> =
    transactions.filter { it.recurringId != null || (it.repeat.isNotBlank() && it.repeat != "Не повторять") }
        .groupBy { it.recurringId ?: it.id }.values.mapNotNull { entries ->
            entries.maxWithOrNull(compareBy<Transaction> { it.timestamp }.thenBy { it.id })
                ?.takeIf { it.operationType != "transfer" && it.repeat.isNotBlank() && it.repeat != "Не повторять" &&
                    it.splitTotal == null && it.reimbursementDebtId == null }
        }

/** Subscription amounts are not interchangeable between currencies; if no account
 * was selected, use a matching visible account rather than another currency. */
internal fun subscriptionChargeAccount(subscription: Subscription, accounts: List<Account>): Account? =
    if (subscription.accountName.isNotBlank())
        accounts.singleOrNull { it.name == subscription.accountName && it.currency == subscription.currency }
    else accounts.firstOrNull { !it.hidden && it.currency == subscription.currency }

/** Pausing controls forecasts, not an explicit owner's manual charge. Only the exact
 * current subscription can advance; the caller commits this draft together with the debit. */
internal fun advanceManualSubscription(subscriptions: List<Subscription>, selected: Subscription, now: Long): List<Subscription>? {
    val current = subscriptions.singleOrNull { it.id == selected.id && it == selected } ?: return null
    val advanced = subscriptionAfterCharge(current, now)
    if (advanced.nextDate == current.nextDate) return null
    return subscriptions.map { if (it.id == current.id) advanced else it }
}
