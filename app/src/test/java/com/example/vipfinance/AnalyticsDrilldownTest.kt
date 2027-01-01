package com.example.vipfinance

import org.junit.Assert.*
import com.example.vipfinance.ui.components.DonutSlice
import com.example.vipfinance.ui.components.donutSliceAt
import androidx.compose.ui.graphics.Color
import org.junit.Test
import java.util.Calendar

class AnalyticsDrilldownTest {
    private fun date(d: Int) = Calendar.getInstance().apply { clear(); set(2027, Calendar.JANUARY, d, 12, 0, 0) }.timeInMillis
    private fun row(id: Long, amount: Double, label: String, timestamp: Long = date(3), account: String = "A",
        income: Boolean = false, applied: Boolean = true, type: String = if (income) "income" else "expense", currency: String = "RUB") =
        Transaction(id = id, title = "row$id", amount = amount, income = income, accountName = account,
            category = label, timestamp = timestamp, currency = currency, operationType = type, balanceApplied = applied)
    private val accounts = listOf(Account("A", 5000.0), Account("Hidden", 100.0, hidden = true))
    @Test fun visualDonutHitMatchesClockwiseSlice() {
        val slices = listOf(DonutSlice("A", 75.0, Color.Red), DonutSlice("B", 25.0, Color.Blue))
        assertEquals("A", donutSliceAt(slices, 0.0)?.label)
        assertEquals("A", donutSliceAt(slices, 269.9)?.label)
        assertEquals("B", donutSliceAt(slices, 280.0)?.label)
        assertEquals("B", donutSliceAt(slices, -1.0)?.label)
        assertNull(donutSliceAt(emptyList(), 90.0))
    }
    @Test fun exactGroupMembershipDoesNotUseLiteralOtherCategory() {
        val categories = (0..7).map { ChartCategory(if (it == 0) "Прочее" else "Cat$it", 100.0 - it, setOf(it.toLong())) }
        val grouped = groupChartTail(categories)
        assertEquals(7, grouped.size)
        assertEquals(setOf(0L), grouped.first().ids)
        assertEquals("Прочее (2)", grouped.last().label)
        assertEquals(setOf(6L, 7L), grouped.last().ids)
        assertEquals(categories.sumOf { it.amount }, grouped.sumOf { it.amount }, 0.0001)
        assertEquals("Прочее (3)", groupedChartLabel(listOf("Прочее", "Прочее (2)"), "Прочее"))
    }
    @Test fun factualAndCurrencyFiltersMatchDayCategoryMonthAndHomeMembership() {
        val base = row(1, 100.0, "Прочее")
        val rows = listOf(base, base, row(2, 200.0, "Прочее", income = true), row(3, 10.0, "Прочее", currency = "USD"),
            row(4, 800.0, "Прочее", account = "Hidden"), row(5, 800.0, "Прочее", applied = false),
            row(6, 800.0, "Прочее", type = "transfer"), row(7, 800.0, "Прочее", timestamp = date(20)),
            row(8, Double.NaN, "Прочее"))
        val actual = factualAnalyticsTransactions(rows, accounts, date(10))
        assertEquals(setOf(1L,2L,3L), actual.map { it.id }.toSet())
        val day = chartDay("03.01", actual, "RUB", false, emptyMap())
        assertEquals(setOf(1L), day.expenseIds); assertEquals(setOf(2L), day.incomeIds)
        assertEquals(100.0, day.expense, 0.0001)
        val categories = chartCategories(actual, "RUB", false, emptyMap())
        assertEquals(setOf(1L), categories.single().ids)
        assertEquals(100.0, categories.single().amount, 0.0001)
        val report = calculateMonthlyReport(rows, accounts, "RUB", false, emptyMap(), emptySet(), 0, date(10))
        assertEquals(setOf(1L), report.categories.single().ids)
        assertEquals(setOf(1L,2L), report.weeks.first().operationIds)
        assertEquals(setOf(1L), report.expenseIds)
        assertEquals(1, report.totals.excluded)
        val home = monthMoney(actual, null, "RUB", false, emptyMap(), date(10))
        assertEquals(1, home.omitted); assertEquals(setOf(1L), home.expenseIds)
        assertEquals(setOf(1L), home.categoryIds["Прочее"])
        assertEquals(day.operationIds, home.operationIds)
        val converted = chartDay("03.01", actual, "RUB", true, mapOf("USD" to 1.0, "RUB" to 100.0))
        assertEquals(setOf(1L,3L), converted.expenseIds); assertEquals(1100.0, converted.expense, 0.0001)
    }
}
