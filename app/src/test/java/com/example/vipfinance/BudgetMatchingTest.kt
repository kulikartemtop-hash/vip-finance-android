package com.example.vipfinance

import java.util.Calendar
import org.junit.Assert.*
import org.junit.Test

class BudgetMatchingTest {
    private fun date(month: Int, day: Int, hour: Int = 12): Long = Calendar.getInstance().apply {
        clear()
        set(2026, month, day, hour, 0, 0)
    }.timeInMillis

    private val now = date(Calendar.DECEMBER, 29)
    private val yesterday = date(Calendar.DECEMBER, 28)
    private val priorMonth = date(Calendar.NOVEMBER, 28)

    private fun tx(id: Long, title: String, amount: Double, at: Long = yesterday, cat: String = "Другое", account: String = "Карта", note: String = "", tags: String = "") =
        Transaction(id = id, title = title, amount = amount, income = false, accountName = account, category = cat, timestamp = at, note = note, tags = tags)

    @Test fun yesterdayExpenseCountsInBudgetCreatedToday() {
        val budget = Budget(id = now, name = "На сигареты", limit = 3000.0, matchingMode = BUDGET_MATCH_SMART)
        val expenses = listOf(
            tx(1, "Купил сигарет", 3000.0),
            tx(2, "Продукты", 500.0),
            tx(3, "Сигареты", 1000.0, priorMonth)
        )
        assertEquals(listOf(1L), budgetMatchingTransactions(budget, expenses, now).map { it.id })
        assertEquals(3000.0, budgetSpent(budget, expenses, true, emptyMap(), now), 0.001)
        assertEquals(0.0, budget.limit - budgetSpent(budget, expenses, true, emptyMap(), now), 0.001)
    }

    @Test fun editBudgetRecalculatesUsingNewTitleAndPeriod() {
        val original = Budget(id = 99L, name = "Сигареты", limit = 3000.0, matchingMode = BUDGET_MATCH_SMART)
        val expenses = listOf(tx(1, "Сиги", 3000.0), tx(2, "Корм для кота", 800.0), tx(3, "Кошачий корм", 200.0, priorMonth))
        assertEquals(3000.0, budgetSpent(original, expenses, true, emptyMap(), now), 0.001)
        val edited = original.copy(name = "Корм коту")
        assertEquals(800.0, budgetSpent(edited, expenses, true, emptyMap(), now), 0.001)
        assertEquals(1000.0, budgetSpent(edited.copy(period = "3 месяца"), expenses, true, emptyMap(), now), 0.001)
    }

    @Test fun matchDescriptionNoteTagsAndCategoryWithoutCountingTwice() {
        val b = Budget(name = "На корм коту", limit = 1000.0, matchingMode = BUDGET_MATCH_SMART)
        val e = listOf(
            tx(1,"Корм кошке",400.0,note="Корм коту",tags="кот,корм"),
            tx(2,"Корм собаки",500.0),
            tx(3,"Покупка",300.0,note="Кошачий корм"),
            tx(4,"Корм",400.0,tags="кот"),
            tx(5,"Котлеты",100.0)
        )
        assertEquals(3, budgetMatchingTransactions(b,e,now).size)
        assertEquals(1100.0, budgetSpent(b,e,true,emptyMap(),now), 0.001)
        val health = b.copy(name = "Для здоровья")
        assertTrue(matchesBudgetTransaction(health,tx(6,"Осмотр",500.0,cat="Здоровье")))
        assertTrue(matchesBudgetTransaction(health,tx(7,"Аптека",300.0)))
        assertFalse(matchesBudgetTransaction(health,tx(8,"Игрушка",200.0)))
    }

    @Test fun actualExpensesOnlyAndSelectedAccount() {
        val b = Budget(name = "Корм", accountName = "Карта", limit = 1000.0, matchingMode = BUDGET_MATCH_SMART)
        val expense=tx(1,"Корм",100.0)
        val transactions=listOf(
            expense, expense.copy(id=2L, income=true, operationType="income"),
            expense.copy(id=3L, operationType="transfer"),
            expense.copy(id=4L, accountName="Наличные"),
            expense.copy(id=5L, balanceApplied=false),
            expense.copy(id=6L, timestamp=now+1),
            expense.copy(id=7L, timestamp=priorMonth)
        )
        assertEquals(listOf(1L), budgetMatchingTransactions(b,transactions,now).map { it.id })
    }

    @Test fun explicitCategoryAndLegacyBudgetsPreserveTheirBehavior() {
        val old=Budget(name="Специальный лимит",category="Продукты",limit=1000.0)
        val expenses=listOf(tx(1,"Хлеб",200.0,cat="Продукты"),tx(2,"Специальный лимит",800.0,cat="Другое"))
        assertEquals(200.0,budgetSpent(old,expenses,true,emptyMap(),now),0.001)
        assertEquals(200.0,budgetSpent(old.copy(matchingMode=BUDGET_MATCH_CATEGORY),expenses,true,emptyMap(),now),0.001)
        assertEquals(800.0,budgetSpent(old.copy(matchingMode=BUDGET_MATCH_SMART),expenses,true,emptyMap(),now),0.001)
        assertFalse(matchesBudgetTransaction(old.copy(name="Бюджет на месяц",matchingMode=BUDGET_MATCH_SMART),expenses.first()))
    }

    @Test fun historicalAverageAndCalendarRangeUseSameMatcher() {
        val b=Budget(name="Сигареты",limit=3000.0,matchingMode=BUDGET_MATCH_SMART)
        val expenses=listOf(tx(1,"Сигареты",3000.0,priorMonth),tx(2,"Хлеб",1000.0,priorMonth),tx(3,"Сиги",3000.0))
        assertEquals(1000.0,budgetHistoricalAverage(b,expenses,true,emptyMap(),now),0.001)
        val november=budgetPeriodBounds("Месяц",priorMonth)
        assertEquals(listOf(1L),budgetTransactionsInRange(b,expenses,november.start,november.end,now).map { it.id })
    }
}
