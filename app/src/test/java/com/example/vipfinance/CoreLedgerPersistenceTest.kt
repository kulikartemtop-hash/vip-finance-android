package com.example.vipfinance

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class CoreLedgerPersistenceTest {
    private val context = RuntimeEnvironment.getApplication()
    private val accounts = listOf(Account("QA card", 1000.0), Account("QA USD", 10.0, currency = "USD"))
    private val goals = listOf(Goal(id = 10L, name = "QA goal", target = 200.0))
    private val transaction = Transaction(id = 101L, title = "Synthetic purchase", amount = 100.0,
        income = false, accountName = "QA card", category = "QA", timestamp = 5L)

    @Test fun failedBackupRestoreRollsBackCanonicalSqliteAndPreferenceMirror() {
        val store = FinanceStore(context)
        store.resetAllData()
        assertTrue(store.saveCoreLedger(accounts, listOf(transaction), goals))
        store.saveCashbackRules(listOf(CashbackRule(77L, "QA card", "QA", 5.0, 100.0, 100L, 200L)))
        store.saveCompactHistory(true)
        val before = store.exportBackupJson()
        val p = context.getSharedPreferences("vip_finance", Context.MODE_PRIVATE)
        val beforePrefs = p.all.toMap()
        // Fail late: accounts and transactions are already written when a malformed goal is parsed.
        val incoming = JSONObject(before).apply {
            getJSONArray("accounts").getJSONObject(0).put("name", "Other ledger").put("balance", 99999.0)
            getJSONArray("transactions").getJSONObject(0).put("title", "Wrong ledger")
            put("goals", JSONArray().put("invalid goal object"))
        }
        assertFalse(store.importBackupJson(incoming.toString()))
        assertEquals(beforePrefs, p.all)
        val reopened = FinanceStore(context)
        assertEquals(accounts, reopened.loadAccounts())
        assertEquals(listOf(transaction), reopened.loadTransactions())
        assertEquals(goals, reopened.loadGoals())
        assertEquals(100.0, reopened.loadCashbackRules().single().monthlyCap!!, 0.0001)
        assertEquals(before, reopened.exportBackupJson())
        // Truncated backup wrapper must not erase the user's ledger.
        assertFalse(reopened.importBackupJson("""{"format":"VIP Finance backup"}"""))
        assertEquals(before, reopened.exportBackupJson())
        // Duplicate primary IDs must fail instead of silently replacing earlier operations.
        val duplicate = JSONObject(before).apply { getJSONArray("transactions").put(getJSONArray("transactions").getJSONObject(0)) }
        assertFalse(reopened.importBackupJson(duplicate.toString()))
        assertEquals(before, reopened.exportBackupJson())
        store.resetAllData()
    }

    @Test fun coreLedgerFailureLeavesAllEntitiesUnchangedAndCanBeReopened() {
        val store = FinanceStore(context)
        store.resetAllData()
        assertTrue(store.saveCoreLedger(accounts, listOf(transaction), goals))
        val nextAccounts = accounts.map { if (it.name == "QA card") it.copy(balance = 900.0) else it }
        val nextGoals = goals.map { it.copy(saved = 100.0) }
        val p = context.getSharedPreferences("vip_finance", Context.MODE_PRIVATE)
        val snapshot = p.all.toMap()
        assertFalse(store.saveCoreLedger(nextAccounts, listOf(transaction, transaction.copy(title = "Duplicate")), nextGoals))
        assertEquals(snapshot, p.all)
        val reread = FinanceStore(context)
        assertEquals(accounts, reread.loadAccounts())
        assertEquals(listOf(transaction), reread.loadTransactions())
        assertEquals(goals, reread.loadGoals())
        assertTrue(reread.saveCoreLedger(nextAccounts, listOf(transaction), nextGoals))
        val final = FinanceStore(context)
        assertEquals(nextAccounts, final.loadAccounts())
        assertEquals(listOf(transaction), final.loadTransactions())
        assertEquals(nextGoals, final.loadGoals())
        store.resetAllData()
    }

    @Test fun localBackupRetainsCashbackCapsDatesAndExactGoalContribution() {
        val store = FinanceStore(context)
        store.resetAllData()
        val rule = CashbackRule(78L, "QA card", "QA", 10.0, 50.0, 1000L, 3000L)
        val deposit = transaction.copy(title = "Goal deposit", category = "Цели", roundUpGoalId = 10L, roundUpDebit = 0.0, roundUpCredit = 100.0)
        val funded = goals.map { it.copy(saved = 100.0) }
        assertTrue(store.saveCoreLedger(accounts, listOf(deposit), funded))
        store.saveCashbackRules(listOf(rule))
        val backup = store.exportBackupJson()
        store.resetAllData()
        assertTrue(store.importBackupJson(backup))
        assertEquals(rule, store.loadCashbackRules().single())
        assertEquals(deposit, store.loadTransactions().single())
        assertEquals(funded, store.loadGoals())
        store.resetAllData()
    }
}
