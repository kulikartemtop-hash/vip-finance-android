package com.example.vipfinance

import java.text.Normalizer
import java.util.Locale

/** Legacy budgets stay category-based until the owner edits the matching mode. */
internal const val BUDGET_MATCH_SMART = "smart"
internal const val BUDGET_MATCH_CATEGORY = "category"
internal const val BUDGET_MATCH_LEGACY = "legacy"

private val budgetWord = Regex("""[\p{L}]+""")
private val noiseWords = setOf(
    "на", "для", "по", "в", "во", "из", "от", "до", "к", "ко", "с", "со", "и", "или",
    "бюджет", "лимит", "трата", "траты", "расход", "расходы", "покупка", "покупки",
    "купил", "купила", "купить", "потратил", "потратила", "мой", "моя", "мои",
    "месяц", "месяца", "месяцев", "неделя", "неделю", "недели", "год", "года",
    "сегодня", "вчера", "ежемесячный", "еженедельный", "расходный",
    "budget", "monthly", "weekly", "for", "the", "a", "an", "on", "and"
)
private val russianEndings = listOf(
    "иями", "ями", "ами", "ого", "ему", "ому", "ыми", "ими", "иях",
    "ев", "ов", "ей", "ам", "ям", "ах", "ях", "ом", "ем", "ою", "ею",
    "ий", "ый", "ой", "ая", "яя", "ое", "ее", "ые", "ие", "ую", "юю",
    "а", "я", "у", "ю", "ы", "и", "е", "о", "ь"
)

private fun rawWords(value: String): List<String> =
    budgetWord.findAll(Normalizer.normalize(value, Normalizer.Form.NFKC).lowercase(Locale.ROOT).replace('ё', 'е'))
        .map { it.value }.filterNot { it in noiseWords }.toList()

private fun keyWord(word: String): String = when {
    word in setOf("сиги", "сигу", "сиг", "сигарета", "сигареты", "сигарет", "сигарету", "сигаретой", "сигаретами", "cigarette", "cigarettes") -> "сигарет"
    word in setOf("кот", "кота", "коту", "котом", "коте", "коты", "котов", "кошка", "кошки", "кошке", "кошку", "кошек", "кошкой", "кошками", "кошачий", "кошачья", "кошачье", "кошачьего") -> "кот"
    word in setOf("здоровье", "здоровья", "здоровью", "здоровьем", "здоровии") -> "здоровье"
    word.all { it in 'а'..'я' } -> {
        val ending = russianEndings.firstOrNull { word.endsWith(it) && word.length - it.length >= 3 }
        if (ending != null) word.dropLast(ending.length) else word
    }
    else -> word
}

/** Numbers, punctuation, generic budget words and grammatical endings don't determine the match. */
internal fun budgetKeywords(name: String): Set<String> = rawWords(name).mapTo(linkedSetOf(), ::keyWord)

private fun expenseKeywords(transaction: Transaction): Set<String> {
    val words = rawWords(listOf(transaction.title, transaction.note, transaction.tags, transaction.category).joinToString(" "))
    val result = words.mapTo(mutableSetOf(), ::keyWord)
    // Health is a broad subject. A pharmacy/medication/medical description can count
    // toward it even if the transaction was categorized under something else.
    if (words.any {
        it in setOf("аптека","аптеке","аптеку","аптеки","лекарство","лекарства","лекарств","медицина","медицинский","медицинская","медицинские","врач","врачу","врача","стоматолог","стоматология","таблетки")
    }) result.add("здоровье")
    return result
}

/** Match one actual expense once, conservatively requiring every meaningful word of a specific budget title. */
internal fun matchesBudgetTransaction(budget: Budget, transaction: Transaction): Boolean {
    if (transaction.income || transaction.operationType == "transfer" || !transaction.balanceApplied ||
        !transaction.amount.isFinite() || transaction.amount <= 0.0) return false
    if (budget.accountName.isNotBlank() && transaction.accountName != budget.accountName) return false
    if (budget.matchingMode != BUDGET_MATCH_SMART) {
        return budget.category.isBlank() || transaction.category == budget.category
    }
    val terms = budgetKeywords(budget.name)
    if (terms.isEmpty()) return false
    return expenseKeywords(transaction).containsAll(terms)
}

internal fun budgetTransactionsInRange(budget: Budget, transactions: List<Transaction>, start: Long, endExclusive: Long, now: Long): List<Transaction> =
    transactions.asSequence()
        .filter { it.timestamp >= start && it.timestamp < endExclusive && it.timestamp <= now }
        .filter { matchesBudgetTransaction(budget, it) }
        .distinctBy { it.id }
        .sortedByDescending { it.timestamp }
        .toList()

internal fun budgetMatchingTransactions(budget: Budget, transactions: List<Transaction>, now: Long = System.currentTimeMillis()): List<Transaction> {
    val bounds = budgetPeriodBounds(budget.period, now)
    return budgetTransactionsInRange(budget, transactions, bounds.start, bounds.end, now)
}
