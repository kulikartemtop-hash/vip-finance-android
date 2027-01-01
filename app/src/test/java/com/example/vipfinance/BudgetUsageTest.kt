package com.example.vipfinance

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.vipfinance.ui.components.budgetStatusColor
import org.junit.Assert.*
import org.junit.Test

class BudgetUsageTest {
    @Test fun exactBoundariesAndPercentagesStayConsistent() {
        val cases = listOf(
            Triple(0.0, BudgetLevel.NORMAL, "0%"),
            Triple(749.99, BudgetLevel.NORMAL, "74,9%"),
            Triple(750.0, BudgetLevel.CAUTION, "75%"),
            Triple(899.99, BudgetLevel.CAUTION, "89,9%"),
            Triple(900.0, BudgetLevel.URGENT, "90%"),
            Triple(999.99, BudgetLevel.URGENT, "99,9%"),
            Triple(1000.0, BudgetLevel.EXHAUSTED, "100%"),
            Triple(1000.001, BudgetLevel.EXCEEDED, ">100%"),
            Triple(1250.0, BudgetLevel.EXCEEDED, "125%")
        )
        for ((spent, level, label) in cases) {
            val value = budgetUsage(spent, 1000.0)
            assertEquals(level, value.level)
            assertEquals(label, value.percentLabel)
            assertEquals((spent / 1000.0).coerceIn(0.0, 1.0).toFloat(), value.progress, .000001f)
        }
        // Currency sums can accumulate harmless Double representation differences.
        assertEquals(BudgetLevel.EXHAUSTED, budgetUsage(.1 + .2, .3).level)
        assertEquals("100%", budgetUsage(.1 + .2, .3).percentLabel)
    }

    @Test fun invalidLimitsAndLargeOverflowNeverPretendAValidPercentage() {
        for (limit in listOf(0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            val v = budgetUsage(100.0, limit)
            assertEquals(BudgetLevel.INVALID, v.level)
            assertEquals("—", v.percentLabel)
            assertEquals(0f, v.progress, 0f)
            assertTrue(v.statusLabel.contains("Лимит"))
        }
        assertFalse(budgetUsage(Double.NaN, 100.0).valid)
        assertFalse(budgetUsage(-1.0, 100.0).valid)
        assertEquals("10000000000%", budgetUsage(100000000.0, 1.0).percentLabel)
        val extreme = budgetUsage(Double.MAX_VALUE, Double.MIN_VALUE)
        assertEquals(BudgetLevel.EXCEEDED, extreme.level)
        assertEquals(1f, extreme.progress, 0f)
        assertTrue(extreme.percentLabel.startsWith("≥"))
        assertFalse(extreme.percentLabel.contains("Infinity"))
    }

    @Test fun semanticPaletteDistinguishesThresholdsWithContrastInAllFinishes() {
        val darkSurfaces = listOf(Color(0xFF13121B), Color(0xFF0D203C), Color(0xFF171F26))
        val lightSurfaces = listOf(Color(0xFFFFFEFA), Color.White, Color.White)
        fun contrast(a: Color, b: Color): Float {
            val x = a.luminance()
            val y = b.luminance()
            return (maxOf(x, y) + .05f) / (minOf(x, y) + .05f)
        }
        listOf(true to darkSurfaces, false to lightSurfaces).forEach { (dark, surfaces) ->
            val tints = listOf(BudgetLevel.NORMAL, BudgetLevel.CAUTION, BudgetLevel.URGENT, BudgetLevel.EXCEEDED)
                .map { budgetStatusColor(it, dark) }
            assertEquals(4, tints.distinct().size)
            assertEquals(budgetStatusColor(BudgetLevel.EXHAUSTED, dark), budgetStatusColor(BudgetLevel.EXCEEDED, dark))
            BudgetLevel.entries.forEach { level ->
                surfaces.forEach { surface ->
                    assertTrue("$level on $surface", contrast(budgetStatusColor(level, dark), surface) >= 4.5f)
                }
            }
        }
    }

    @Test fun indicatorsAreReadOnlyAndUseExistingCurrencyAndMatchingResults() {
        val budget = Budget(id = 1, name = "QA", category = "Продукты", accountName = "Карта", limit = 1000.0, currency = "RUB",
            matchingMode = BUDGET_MATCH_CATEGORY)
        val now = System.currentTimeMillis()
        val actual = Transaction(id = 1, title = "Продукты", amount = 7.5, currency = "USD", category = "Продукты", accountName = "Карта",
            timestamp = now, income = false, operationType = "expense", balanceApplied = true)
        val ledger = listOf(actual, actual.copy(id=2, operationType="transfer"), actual.copy(id=3, balanceApplied=false),
            actual.copy(id=4, category="Транспорт"), actual.copy(id=5, income=true))
        val rates = mapOf("USD" to 1.0, "RUB" to 100.0)
        val spent = budgetSpent(budget, ledger, true, rates, now)
        assertEquals(750.0, spent, .001)
        assertEquals(BudgetLevel.CAUTION, budgetUsage(spent, budget.limit).level)
        assertEquals(listOf(1L), budgetMatchingTransactions(budget.copy(id=2), ledger, now).map { it.id })
        assertEquals(5, ledger.size)
        assertEquals(7.5, ledger.first().amount, 0.0)
    }
}
