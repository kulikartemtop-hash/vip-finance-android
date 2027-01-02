package com.example.vipfinance
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class BudgetAllocationTest {
    private fun date(month: Int, day: Int = 1): Long = Calendar.getInstance().apply { clear(); set(2027, month - 1, day, 12, 0, 0) }.timeInMillis
    private fun budget(id: Long, name: String, limit: Double = 1000.0) =
        Budget(id = id, name = name, category = name, limit = limit, matchingMode = BUDGET_MATCH_CATEGORY)
    private fun expense(id: Long, month: Int, amount: Double, cat: String = "Food", currency: String = "RUB") =
        Transaction(id, cat, amount, false, category = cat, currency = currency, timestamp = date(month, 2))
    @Test fun carryStartsAtOptInAndIsIdempotent() {
        val b = configureBudgetAllocation(null, budget(1,"Food"), true, date(2, 5))
        val tx = listOf(expense(1,1,100.0),expense(2,2,400.0),expense(3,3,200.0))
        assertEquals(1000.0, budgetEffectiveLimit(b,tx,false,emptyMap(),date(2,20)),.001)
        assertEquals(1600.0, budgetEffectiveLimit(b,tx,false,emptyMap(),date(3,20)),.001)
        assertEquals(2400.0, budgetEffectiveLimit(b,tx,false,emptyMap(),date(4,20)),.001)
        assertEquals(2400.0, budgetEffectiveLimit(b,tx,false,emptyMap(),date(4,20)),.001)
    }
    @Test fun overspendDoesNotCreateCarryAndEditsKeepOriginalBase() {
        val b=configureBudgetAllocation(null,budget(1,"Food"),true,date(1))
        val edited=configureBudgetAllocation(b,b.copy(limit=1500.0),true,date(2))
        assertEquals(2100.0,budgetEffectiveLimit(edited,listOf(expense(1,1,400.0)),false,emptyMap(),date(2,3)),.001)
        assertEquals(1500.0,budgetEffectiveLimit(edited,listOf(expense(1,1,1200.0)),false,emptyMap(),date(2,3)),.001)
        assertEquals(1000.0,budgetEffectiveLimit(b,listOf(expense(1,1,1200.0)),false,emptyMap(),date(2,3)),.001)
    }
    @Test fun redistributionConservesCurrentAllocationNotLedgerAndCarryAppliesOnce() {
        val a=configureBudgetAllocation(null,budget(1,"Food"),true,date(1))
        val b=configureBudgetAllocation(null,budget(2,"Fuel"),true,date(1))
        val tx=listOf(expense(1,1,300.0))
        val moved=redistributeBudget(listOf(a,b),1,2,250.0,tx,false,emptyMap(),date(1,5))!!
        assertEquals(750.0,budgetEffectiveLimit(moved[0],tx,false,emptyMap(),date(1,5)),.001)
        assertEquals(1250.0,budgetEffectiveLimit(moved[1],tx,false,emptyMap(),date(1,5)),.001)
        assertEquals(1450.0,budgetEffectiveLimit(moved[0],tx,false,emptyMap(),date(2,5)),.001)
        assertEquals(2250.0,budgetEffectiveLimit(moved[1],tx,false,emptyMap(),date(2,5)),.001)
        assertEquals(1000.0,moved[0].limit,.001)
        assertEquals(300.0,tx.single().amount,.001)
        assertNull(redistributeBudget(moved,1,2,451.0,tx,false,emptyMap(),date(1,5)))
        assertNull(redistributeBudget(moved,1,2,2.001,tx,false,emptyMap(),date(1,5)))
        assertNull(redistributeBudget(moved,1,1,5.0,tx,false,emptyMap(),date(1,5)))
        assertNull(redistributeBudget(listOf(a,b.copy(currency="USD")),1,2,5.0,tx,false,emptyMap(),date(1,5)))
    }
    @Test fun fullTransferAndLateEditsAreNotInventedPercentages() {
        val a=configureBudgetAllocation(null,budget(1,"Food"),true,date(1))
        val b=budget(2,"Fuel")
        val moved=redistributeBudget(listOf(a,b),1,2,1000.0,emptyList(),false,emptyMap(),date(1))!!
        assertEquals(0.0,budgetEffectiveLimit(moved[0],emptyList(),false,emptyMap(),date(1)),.001)
        assertEquals(BudgetLevel.EXHAUSTED,allocationUsage(moved[0],0.0,0.0).level)
        assertEquals(BudgetLevel.EXCEEDED,allocationUsage(moved[0],10.0,0.0).level)
        assertEquals(BudgetLevel.INVALID,allocationUsage(a.copy(limit=0.0),0.0,0.0).level)
        val later=redistributeBudget(listOf(a,b),1,2,1500.0,emptyList(),false,emptyMap(),date(2))!!
        val late=listOf(expense(3,1,1000.0))
        assertEquals(-500.0,budgetEffectiveLimit(later[0],late,false,emptyMap(),date(2)),.001)
        assertEquals(BudgetLevel.EXCEEDED,allocationUsage(later[0],0.0,-500.0).level)
    }
    @Test fun missingRateNeverCreatesCarryAndLegacyBudgetRemainsUnchanged() {
        val initial=budget(1,"Food")
        val b=configureBudgetAllocation(null,initial,true,date(1))
        val tx=listOf(expense(1,1,20.0,currency="USD"))
        assertTrue(budgetEffectiveLimit(b,tx,true,emptyMap(),date(2)).isNaN())
        assertEquals(1000.0,budgetEffectiveLimit(initial,tx,false,emptyMap(),date(2)),.001)
    }
}
