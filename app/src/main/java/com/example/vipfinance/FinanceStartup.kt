package com.example.vipfinance

import android.content.Context
import com.example.vipfinance.core.*

/**
 * A complete authenticated snapshot, assembled before the mutable UI ledger is
 * exposed. Startup migration runs once instead of reading/migrating the table
 * during composition and then reading the entire table again.
 */
internal data class FinanceStartupSnapshot(
    val accounts: List<Account>,
    val transactions: List<Transaction>,
    val debts: List<Debt>,
    val goals: List<Goal>,
    val reminders: List<Reminder>,
    val budgets: List<Budget>,
    val templates: List<QuickTemplate>,
    val cashbackRules: List<CashbackRule>,
    val subscriptions: List<Subscription>,
    val receipts: List<SavedReceipt>,
    val autoRules: List<AutoCategoryRule>,
    val categoryChanges: List<CategoryChange>,
    val shoppingItems: List<ShoppingItem>,
    val projects: List<FinanceProject>,
    val envelopeConfig: EnvelopeConfig,
    val categories: List<Category>
)

private val ownerStartupLock = Any()

internal fun loadFinanceStartup(store: FinanceStore, context: Context, owner: Boolean): FinanceStartupSnapshot {
    fun load(): FinanceStartupSnapshot {
        val accounts = store.loadAccounts()
        val rawTransactions = store.loadTransactions()
        val normalizedTransactions = normalizeTransactionIds(rawTransactions)
        val rawCategories = store.loadCategories()
        val normalizedCategories = if (rawCategories.isEmpty()) normalizeCategoryIds(defaultCategories)
        else normalizeCategoryIds(rawCategories.map { category ->
            val legacyBrokenIcon = category.icon.startsWith("#")
            val normalizedKind = when (category.kind) {
                "income", "expense" -> category.kind
                else -> if (category.name in incomeCategoryNames) "income" else "expense"
            }
            category.copy(
                kind = if (category.name in incomeCategoryNames) "income" else normalizedKind,
                icon = if (legacyBrokenIcon) "category" else category.icon,
                color = if (legacyBrokenIcon) category.icon else category.color
            )
        })
        val snapshot = FinanceStartupSnapshot(accounts, normalizedTransactions,
            store.loadDebts(), store.loadGoals(), store.loadReminders(), store.loadBudgets(),
            store.loadTemplates(), store.loadCashbackRules(), store.loadSubscriptions(),
            store.loadSmartReceipts(), store.loadAutoCategoryRules(), store.loadCategoryChanges(),
            store.loadShoppingItems(), store.loadProjects(), store.loadEnvelopeConfig(), normalizedCategories)
        // The weekly local auto-backup remains serialized before edits become
        // possible. Never export private data as part of a disposable guest load.
        if (owner) AutoBackupManager.runIfDue(context, store)
        if (rawTransactions != normalizedTransactions) store.saveTransactions(normalizedTransactions)
        if (rawCategories != normalizedCategories) store.saveCategories(normalizedCategories)
        return snapshot
    }
    return if (owner) synchronized(ownerStartupLock) { load() } else load()
}

/** Stable ordering, matching and date semantics; unfiltered history can reuse its input. */
internal fun filterFinanceHistory(
    transactions: List<Transaction>, account: String?, search: String, tagSearch: String,
    typeFilter: String, categoryFilter: String, fromDate: String, toDate: String, ids: Set<Long>?
): List<Transaction> {
    val fromMillis = if (fromDate.isBlank()) null else parseDateStart(fromDate)
    val toMillis = if (toDate.isBlank()) null else parseDateEnd(toDate)
    val searchBlank = search.isBlank()
    val tagBlank = tagSearch.isBlank()
    val trimmedTag = tagSearch.trim()
    if (account == null && searchBlank && tagBlank && typeFilter == "Все" &&
        categoryFilter == "Все" && fromMillis == null && toMillis == null && ids == null) return transactions
    return transactions.filter { t ->
        if (account != null && t.accountName != account || ids != null && t.id !in ids) return@filter false
        if (!searchBlank && !t.title.contains(search, true) && !t.category.contains(search, true) &&
            !t.accountName.contains(search, true) && !t.note.contains(search, true)) return@filter false
        if (!tagBlank && !t.tags.split(",").any { it.trim().contains(trimmedTag, true) }) return@filter false
        val typeMatch = when (typeFilter) {
            "Доход" -> t.income && t.operationType != "transfer"
            "Расход" -> !t.income && t.operationType != "transfer"
            "Перевод" -> t.operationType == "transfer"
            else -> true
        }
        typeMatch && (categoryFilter == "Все" || t.category == categoryFilter) &&
            (fromMillis == null || t.timestamp >= fromMillis) && (toMillis == null || t.timestamp <= toMillis)
    }
}
