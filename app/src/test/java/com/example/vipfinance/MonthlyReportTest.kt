package com.example.vipfinance

import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class MonthlyReportTest {
    private fun date(y: Int, m: Int, d: Int, hour: Int = 12): Long =
        Calendar.getInstance().apply { clear(); set(y, m - 1, d, hour, 0, 0) }.timeInMillis
    private fun tx(id: Long, day: Long, amount: Double, income: Boolean = false,
                   category: String = "Рестораны и кафе", account: String = "Карта", currency: String = "RUB",
                   applied: Boolean = true, type: String = if (income) "income" else "expense") =
        Transaction(id=id, title=category, amount=amount, income=income, accountName=account, category=category,
            timestamp=day, currency=currency, balanceApplied=applied, operationType=type)
    private val accounts = listOf(Account("Карта",1000.0), Account("Резерв",2000.0,hidden=true))
    private val wants = setOf("Рестораны и кафе","Развлечения")
    private fun report(t: List<Transaction>, offset: Int = 0, now: Long = date(2026,12,15), auto: Boolean = true,
                       rates: Map<String, Double> = emptyMap()) =
        calculateMonthlyReport(t, accounts, "RUB",auto,rates,wants,offset,now)

    @Test fun elapsedWindowMatchesDayAndTimeAndClampsPreviousMonth() {
        val t = listOf(
            tx(1,date(2026,12,3),100.0), tx(2,date(2026,12,15,11),50.0),
            tx(3,date(2026,12,15,13),900.0), tx(4,date(2026,11,15,11),70.0),
            tx(5,date(2026,11,15,13),999.0),tx(6,date(2026,11,30),10.0)
        )
        val r = report(t)
        assertEquals(150.0,r.totals.expense,0.0001)
        assertEquals(70.0,r.previous.expense,0.0001)
        assertEquals(15,r.window.days)
        assertEquals(15,r.previousWindow.days)
        assertTrue(r.comparable)
        assertEquals(80.0,r.categories.single().amount-r.categories.single().previous,0.0001)
        val end = report(t,now=date(2026,12,31))
        assertEquals(30,end.previousWindow.days)
        assertEquals(1079.0,end.previous.expense,0.0001)
    }
    @Test fun historicalMonthUsesWholeMonthsAcrossYearBoundary() {
        val t = listOf(tx(1,date(2026,12,31,23),100.0),tx(2,date(2026,11,30,23),30.0),
            tx(3,date(2027,1,1),800.0))
        val r = report(t,offset=1,now=date(2027,1,2))
        assertEquals(100.0,r.totals.expense,0.0001)
        assertEquals(30.0,r.previous.expense,0.0001)
        assertEquals(31,r.window.days)
        assertEquals(30,r.previousWindow.days)
    }
    @Test fun leapYearAndMonthLengthHandled() {
        val r = report(emptyList(),now=date(2028,3,31))
        assertEquals(29,r.previousWindow.days)
        assertEquals(date(2028,2,1,0),r.previousWindow.start)
        assertEquals(date(2028,3,1,0),r.previousWindow.endExclusive)
    }
    @Test fun excludesFutureUnappliedTransfersHiddenAndDuplicateIds() {
        val base=tx(1,date(2026,12,10),100.0)
        val r=report(listOf(base,base,tx(2,date(2026,12,10),700.0,type="transfer"),
            tx(3,date(2026,12,10),600.0,account="Резерв"),tx(4,date(2026,12,10),500.0,applied=false),
            tx(5,date(2026,12,20),300.0),tx(6,date(2026,12,10),200.0,income=true)))
        assertEquals(200.0,r.totals.income,0.0001)
        assertEquals(100.0,r.totals.expense,0.0001)
        assertEquals(2,r.totals.count)
        assertEquals(50.0,r.totals.savingsRate!!,0.0001)
        assertEquals(r.totals.expense,r.weeks.sumOf { it.expense },0.0001)
    }
    @Test fun incompleteConversionSuppressesComparisonAndSavingsAdvice() {
        val t=listOf(tx(1,date(2026,12,10),10.0,currency="USD"), tx(2,date(2026,11,10),100.0))
        val missing=report(t)
        assertTrue(missing.partial); assertFalse(missing.comparable); assertEquals(1,missing.totals.excluded)
        assertNull(missing.tips.single().scenario)
        val known=report(t,rates=mapOf("USD" to 1.25,"RUB" to 100.0))
        assertTrue(known.comparable)
        assertEquals(800.0,known.totals.expense,0.0001)
        assertTrue(report(t,auto=false,rates=mapOf("USD" to 1.25,"RUB" to 100.0)).partial)
    }
    @Test fun noPriorDataOrIncomeDoesNotInventPercent() {
        val r=report(listOf(tx(1,date(2026,12,4),30.0)))
        assertFalse(r.comparable)
        assertNull(r.totals.savingsRate)
        assertNull(monthPercentChange(10.0,0.0))
        assertEquals(-50.0,monthPercentChange(5.0,10.0)!!,0.0001)
        assertTrue(report(emptyList()).tips.single().title.contains("учёта"))
    }
    @Test fun adviceUsesDiscretionaryCategoriesAndExplicitHypotheticalScenario() {
        val r=report(listOf(tx(1,date(2026,12,3),1000.0,income=true),tx(2,date(2026,12,4),150.0),
            tx(3,date(2026,12,5),350.0,category="Здоровье"),tx(4,date(2026,11,5),100.0)))
        assertEquals(2,r.categories.size)
        val scenario=r.tips.first { it.scenario != null }
        assertTrue(scenario.title.contains("Рестораны"))
        assertEquals(15.0,scenario.scenario!!,0.0001)
        assertFalse(r.tips.any { it.title.contains("Здоровье") })
    }
    @Test fun allWeeksAndCategoriesReconcileWithTotals() {
        val t=(1..31).map { day -> tx(day.toLong(),date(2026,12,day,8),day.toDouble(),category=if(day%2==0)"Покупки" else "Продукты") }
        val r=report(t,now=date(2026,12,31,20))
        assertEquals(496.0,r.totals.expense,0.0001)
        assertEquals(r.totals.expense,r.categories.sumOf { it.amount },0.0001)
        assertEquals(r.totals.expense,r.weeks.sumOf { it.expense },0.0001)
        assertEquals("29–31",r.weeks.last().label)
    }
}
