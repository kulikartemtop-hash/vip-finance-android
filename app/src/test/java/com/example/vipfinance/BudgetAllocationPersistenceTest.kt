package com.example.vipfinance
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class BudgetAllocationPersistenceTest {
    @Test fun oldBackupDefaultsAndNewBackupRoundTrip() {
        val store = FinanceStore(RuntimeEnvironment.getApplication())
        store.resetAllData()
        val now = System.currentTimeMillis()
        val from = configureBudgetAllocation(null, Budget(1,"Food",limit=1000.0),true,now)
        val to = Budget(2,"Fuel",limit=1000.0)
        val moved = redistributeBudget(listOf(from,to),1,2,250.0,emptyList(),false,emptyMap(),now)!!
        store.saveBudgets(moved)
        assertEquals(moved,FinanceStore(RuntimeEnvironment.getApplication()).loadBudgets())
        val backup=store.exportBackupJson()
        store.saveBudgets(emptyList())
        assertTrue(store.importBackupJson(backup))
        assertEquals(moved,store.loadBudgets())
        val old=JSONObject(backup)
        val b=old.getJSONArray("budgets")
        for(i in 0 until b.length()) {
            b.getJSONObject(i).remove("rolloverStartMonth")
            b.getJSONObject(i).remove("rolloverLimits")
            b.getJSONObject(i).remove("monthlyAllocationChanges")
        }
        assertTrue(store.importBackupJson(old.toString()))
        assertTrue(store.loadBudgets().all { it.rolloverStartMonth == 0 && it.rolloverLimits.isEmpty() && it.monthlyAllocationChanges.isEmpty() })
        store.resetAllData()
    }
}
