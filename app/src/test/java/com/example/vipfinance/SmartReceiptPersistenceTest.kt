package com.example.vipfinance
import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35], manifest=Config.NONE)
class SmartReceiptPersistenceTest {
    @Test fun receiptLinkDoesNotRewriteLegacyFinancialRows() {
        val ctx=RuntimeEnvironment.getApplication()
        val store=FinanceStore(ctx)
        store.resetAllData()
        val at=System.currentTimeMillis()-86400000L
        val prefs=ctx.getSharedPreferences("vip_finance", Context.MODE_PRIVATE)
        val rawAccounts="""[{"name":"QACard","balance":820.2,"currency":"RUB"}]"""
        val rawTx="""[{"id":101,"title":"QABankPurchase","amount":179.8,"income":false,"accountName":"QACard","currency":"RUB","category":"Продукты","timestamp":$at,"balanceApplied":true}]"""
        prefs.edit().putString("accounts",rawAccounts).putString("transactions",rawTx).commit()
        val accounts=store.loadAccounts()
        val beforeTx=store.loadTransactions()
        assertEquals(820.2,accounts.single().balance,0.001)
        assertEquals(179.8,beforeTx.single().amount,0.001)
        val beforeA=prefs.getString("accounts",null)
        val beforeT=prefs.getString("transactions",null)
        val receipt=SavedReceipt(1,"QAStore",at,"RUB",179.8,listOf(ReceiptItem("QAMilk",2.0,89.9,179.8,"Продукты")),101)
        assertTrue(store.saveReceiptOnly(listOf(receipt)))
        assertEquals(beforeA,prefs.getString("accounts",null))
        assertEquals(beforeT,prefs.getString("transactions",null))
        val reopened=FinanceStore(ctx)
        assertEquals(accounts,reopened.loadAccounts())
        assertEquals(beforeTx,reopened.loadTransactions())
        assertEquals(listOf(receipt),reopened.loadSmartReceipts())
        store.resetAllData()
    }
}
