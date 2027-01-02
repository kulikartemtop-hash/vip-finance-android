package com.example.vipfinance

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Currency

internal fun moneyMinor(amount: Double, currency: String): Long? = runCatching {
    val digits = Currency.getInstance(currency).defaultFractionDigits.coerceIn(0, 3)
    BigDecimal.valueOf(amount).movePointRight(digits).setScale(0, RoundingMode.UNNECESSARY).longValueExact()
}.getOrNull()

internal fun fromMinor(amount: Long, currency: String): Double =
    BigDecimal.valueOf(amount).movePointLeft(Currency.getInstance(currency).defaultFractionDigits.coerceIn(0, 3)).toDouble()

internal fun splitShares(total: Double, currency: String, participants: Int): List<Double>? {
    val minor = moneyMinor(total, currency) ?: return null
    if (participants < 2 || minor < participants) return null
    return List(participants) { index -> fromMinor(minor / participants + if (index.toLong() < minor % participants) 1 else 0, currency) }
}

internal data class SplitLedger(val accounts: List<Account>, val transactions: List<Transaction>, val debts: List<Debt>) {
    private fun nextId(now: Long): Long = maxOf(now, (transactions.maxOfOrNull { it.id } ?: 0L) + 1, (debts.maxOfOrNull { it.id } ?: 0L) + 1)
    fun split(title: String, accountName: String, category: String, total: Double, friends: List<String>, existingId: Long?, now: Long): SplitLedger? {
        val account = accounts.singleOrNull { it.name == accountName } ?: return null
        val shares = splitShares(total, account.currency, friends.size + 1) ?: return null
        if (title.isBlank() || friends.isEmpty() || friends.any { it.isBlank() } || friends.map { it.trim().lowercase() }.distinct().size != friends.size) return null
        val existing = existingId?.let { id ->
            transactions.singleOrNull { it.id == id && it.balanceApplied && !it.income && it.operationType == "expense" &&
                it.accountName == account.name && it.currency == account.currency && moneyMinor(it.amount, it.currency) == moneyMinor(total, account.currency) &&
                it.splitTotal == null && it.reimbursementDebtId == null && it.roundUpDebit == null && it.repeat == "Не повторять" && it.recurringId == null } ?: return null
        }
        val id = existing?.id ?: nextId(now)
        val base = existing ?: Transaction(id = id, title = title.trim(), amount = total, income = false, accountName = account.name,
            category = category, currency = account.currency, timestamp = now)
        val personal = base.copy(title = title.trim() + " (моя доля)", amount = shares.first(), splitTotal = total,
            category = category, note = listOf(base.note, "Разделённый чек: всего ${money(total, account.currency)}").filter { it.isNotBlank() }.joinToString("\n"))
        val firstDebt = nextId(now) + 1
        val additions = friends.mapIndexed { index, friend -> Debt(id = firstDebt + index, person = friend.trim(), amount = shares[index + 1],
            mine = false, note = "Доля за «${title.trim()}»", currency = account.currency, splitTransactionId = id) }
        return SplitLedger(if (existing == null) accounts.map { if (it.name == account.name) it.copy(balance = it.balance - total) else it } else accounts,
            transactions.filterNot { it.id == id } + personal, debts + additions)
    }
    fun repay(debtId: Long, accountName: String, amount: Double, existingId: Long?, now: Long): SplitLedger? {
        val debt = debts.singleOrNull { it.id == debtId && it.splitTransactionId != null && !it.mine } ?: return null
        val account = accounts.singleOrNull { it.name == accountName && it.currency == debt.currency } ?: return null
        val minor = moneyMinor(amount, debt.currency) ?: return null
        val balance = moneyMinor(debt.amount, debt.currency) ?: return null
        val paid = moneyMinor(debt.paid, debt.currency) ?: return null
        if (minor <= 0 || minor > balance - paid) return null
        val existing = existingId?.let { id ->
            transactions.singleOrNull { it.id == id && it.income && it.operationType == "income" && it.balanceApplied &&
                it.accountName == account.name && it.currency == debt.currency && moneyMinor(it.amount, it.currency) == minor &&
                it.reimbursementDebtId == null && it.repeat == "Не повторять" && it.recurringId == null } ?: return null
        }
        val id = existing?.id ?: nextId(now)
        val reimbursement = (existing ?: Transaction(id = id, title = "Возврат долга: ${debt.person}", amount = amount, income = true, accountName = account.name,
            category = "Возврат долга", timestamp = now, currency = debt.currency)).copy(operationType = "transfer", reimbursementDebtId = debt.id)
        return SplitLedger(if (existing == null) accounts.map { if (it.name == account.name) it.copy(balance = it.balance + amount) else it } else accounts,
            transactions.filterNot { it.id == id } + reimbursement, debts.map { if (it.id == debtId) it.copy(paid = fromMinor(paid + minor, debt.currency)) else it })
    }
    fun remove(transactionId: Long): SplitLedger? {
        val t = transactions.singleOrNull { it.id == transactionId } ?: return null
        val account = accounts.singleOrNull { it.name == t.accountName } ?: return null
        if (t.reimbursementDebtId != null) {
            val d = debts.singleOrNull { it.id == t.reimbursementDebtId } ?: return null
            val paid = moneyMinor(d.paid, d.currency) ?: return null
            val amount = moneyMinor(t.amount, d.currency) ?: return null
            if (paid < amount) return null
            return SplitLedger(accounts.map { if (it.name == account.name) it.copy(balance = it.balance - t.amount) else it },
                transactions.filterNot { it.id == transactionId }, debts.map { if (it.id == d.id) it.copy(paid = fromMinor(paid - amount, d.currency)) else it })
        }
        val total = t.splitTotal ?: return null
        val linked = debts.filter { it.splitTransactionId == t.id }
        if (linked.isEmpty() || linked.any { it.paid > 0 } || t.roundUpDebit != null) return null
        return SplitLedger(accounts.map { if (it.name == account.name) it.copy(balance = it.balance + total) else it },
            transactions.filterNot { it.id == transactionId }, debts.filterNot { it.splitTransactionId == t.id })
    }
}
