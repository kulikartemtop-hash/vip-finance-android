package com.example.vipfinance

import java.security.MessageDigest
import java.util.Locale

internal data class CategoryChange(
    val txId: Long,
    val from: String,
    val to: String,
    val ruleId: Long,
    val keyword: String,
    val fingerprint: String,
    val appliedAt: Long
)

private fun categoryKey(text: String): String =
    text.trim().lowercase(Locale.ROOT).replace('ё', 'е')

internal fun matchingCategoryRule(title: String, income: Boolean,
    rules: List<AutoCategoryRule>, categories: List<Category>): AutoCategoryRule? {
    val low = categoryKey(title)
    if (low.isBlank()) return null
    return rules.asSequence().filter { it.income == income && categoryKey(it.keyword).isNotBlank() &&
        low.contains(categoryKey(it.keyword)) }
        .mapNotNull { rule ->
            val category = categories.firstOrNull { it.kind == (if (income) "income" else "expense") &&
                categoryKey(it.name) == categoryKey(rule.category) } ?: return@mapNotNull null
            rule.copy(category = category.name)
        }.firstOrNull()
}

internal fun autoCategorySuggestion(t: Transaction, rules: List<AutoCategoryRule>, categories: List<Category>): AutoCategoryRule? =
    matchingCategoryRule(t.title, t.income, rules, categories)
        ?.takeIf { t.operationType in setOf("income", "expense") &&
            t.category in setOf("Без категории", "Другое", "Покупки", "Продукты", "Прочие доходы") &&
            t.category != it.category && it.category != "Цели" }

internal fun categoryFingerprint(t: Transaction): String {
    // Includes the complete operation so a stale change can never overwrite a later edit.
    // Posting a scheduled transaction and assigning a recurrence ID are automatic metadata updates.
    val stable = t.copy(balanceApplied = true, recurringId = null)
    val bytes = MessageDigest.getInstance("SHA-256").digest(stable.toString().toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it.toInt() and 255) }
}

internal fun categoryChange(before: Transaction, after: Transaction, rule: AutoCategoryRule, now: Long = System.currentTimeMillis()): CategoryChange =
    CategoryChange(after.id, before.category, after.category, rule.id, rule.keyword, categoryFingerprint(after), now)

internal data class CategoryPreview(val operation: Transaction, val rule: AutoCategoryRule)

internal fun previewCategoryChanges(transactions: List<Transaction>, rules: List<AutoCategoryRule>,
    categories: List<Category>, onlyRule: Long? = null): List<CategoryPreview> =
    transactions.mapNotNull { t ->
        autoCategorySuggestion(t, rules, categories)?.takeIf { onlyRule == null || it.id == onlyRule }?.let { CategoryPreview(t, it) }
    }.sortedByDescending { it.operation.timestamp }

internal fun canUndoCategoryChange(t: Transaction?, change: CategoryChange, categories: List<Category>): Boolean =
    t != null && t.id == change.txId && t.category == change.to && categoryFingerprint(t) == change.fingerprint &&
        (change.from == "Без категории" || categories.any { it.name == change.from && it.kind == (if (t.income) "income" else "expense") })
