package com.example.vipfinance

import org.junit.Assert.*
import org.junit.Test

class AutoCategoryReviewTest {
    private val categories = listOf(Category(name = "Продукты"), Category(name = "Другое"),
        Category(name = "Кафе"), Category(name = "Зарплата", kind = "income"))
    private val rule = AutoCategoryRule(1, "кофё", "Кафе", false)
    private val original = Transaction(id = 3, title = "Кофе 100", amount = 100.0,
        income = false, accountName = "Карта", category = "Продукты", timestamp = 100L)

    @Test fun matchingHonorsDirectionAndExistingCategory() {
        assertEquals(rule, matchingCategoryRule(original.title, false, listOf(rule), categories))
        assertNull(matchingCategoryRule(original.title, true, listOf(rule), categories))
        assertNull(matchingCategoryRule(original.title, false, listOf(rule.copy(category = "Зарплата")), categories))
        assertNull(matchingCategoryRule(original.title, false, listOf(rule.copy(category = "Удалена")), categories))
        assertNull(matchingCategoryRule(original.title, false, listOf(rule.copy(keyword = " ")), categories))
    }

    @Test fun previewIsReadOnlyAndNeverIncludesTransferOrExplicitProtectedCategory() {
        val protected = original.copy(id = 4, category = "Кафе")
        val transfer = original.copy(id = 5, operationType = "transfer")
        val preview = previewCategoryChanges(listOf(original,protected,transfer), listOf(rule), categories)
        assertEquals(1, preview.size)
        assertEquals(original, preview.single().operation)
        assertEquals("Продукты", original.category)
        assertTrue(previewCategoryChanges(listOf(original), listOf(rule), categories, onlyRule = 99L).isEmpty())
    }

    @Test fun undoRequiresExactUnchangedTransactionAndExistingOldCategory() {
        val after = original.copy(category = "Кафе")
        val change = categoryChange(original, after, rule, 200L)
        assertTrue(canUndoCategoryChange(after, change, categories))
        assertTrue(canUndoCategoryChange(after.copy(balanceApplied = false, recurringId = 99L), change, categories))
        assertFalse(canUndoCategoryChange(after.copy(operationType = "transfer"), change, categories))
        assertFalse(canUndoCategoryChange(after.copy(category = "Другое"), change, categories))
        assertFalse(canUndoCategoryChange(after.copy(title = "Ручное изменение"), change, categories))
        assertFalse(canUndoCategoryChange(after.copy(amount = 200.0), change, categories))
        assertFalse(canUndoCategoryChange(null, change, categories))
        assertFalse(canUndoCategoryChange(after, change, categories.filterNot { it.name == "Продукты" }))
        assertEquals(original, after.copy(category = change.from))
    }
}
