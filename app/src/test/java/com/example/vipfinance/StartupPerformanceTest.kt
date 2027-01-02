package com.example.vipfinance

import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Locale
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35], manifest=Config.NONE)
class StartupPerformanceTest {
    @Test fun startupSnapshotPreservesCanonicalDataAndRepairsLegacyWithoutSecondLedgerRewrite() {
        val ctx = RuntimeEnvironment.getApplication()
        val store = FinanceStore(ctx)
        store.resetAllData()
        try {
            store.saveAutoBackupEnabled(false)
            val at = System.currentTimeMillis() - 86400000L
            val prefs = ctx.getSharedPreferences("vip_finance", Context.MODE_PRIVATE)
            val accounts = """[{"name":"QACard","balance":12345.67,"currency":"RUB"}]"""
            val transactions = """[{"id":11,"title":"QABankPurchase","amount":179.8,"income":false,"accountName":"QACard","currency":"RUB","category":"Продукты","timestamp":$at,"balanceApplied":true}]"""
            prefs.edit().putString("accounts",accounts).putString("transactions",transactions).commit()
            store.saveCategories(listOf(Category(1,"Продукты","expense","#123456","#000000")))
            val snapshot = loadFinanceStartup(store,ctx,true)
            assertEquals(12345.67,snapshot.accounts.single().balance,0.0001)
            assertEquals(179.8,snapshot.transactions.single().amount,0.0001)
            assertEquals("category",snapshot.categories.single().icon)
            assertEquals("#123456",snapshot.categories.single().color)
            assertEquals(accounts,prefs.getString("accounts",null))
            assertEquals(transactions,prefs.getString("transactions",null))
            val reopened = loadFinanceStartup(FinanceStore(ctx),ctx,true)
            assertEquals(snapshot,reopened)
            assertEquals(accounts,prefs.getString("accounts",null))
            assertEquals(transactions,prefs.getString("transactions",null))
        } finally { store.resetAllData() }
    }

    @Test fun historyFilterCanReuseUnfilteredListAndPreservesOrderedExactMatching() {
        val day = parseDateStart("15.12.2026")!!
        val a = Transaction(1,"QACoffee",12.5,false,"Card","Продукты",day+1000, note="milk",tags="food, work")
        val b = a.copy(id=2,title="QATransfer",accountName="Cash",operationType="transfer",toAccountName="Card")
        val c = a.copy(id=3,title="Income",income=true,operationType="income",category="Зарплата",timestamp=day+86400000)
        val rows = listOf(c,b,a)
        assertSame(rows,filterFinanceHistory(rows,null,"","","Все","Все","","",null))
        assertEquals(listOf(a),filterFinanceHistory(rows,"Card","MILK"," work ","Расход","Продукты","15.12.2026","15.12.2026",setOf(1L,2L,3L)))
        assertEquals(listOf(b),filterFinanceHistory(rows,null,"","","Перевод","Все","15.12.2026","15.12.2026",null))
        assertEquals(listOf(c),filterFinanceHistory(rows,null,"","","Доход","Все","","",setOf(3L)))
        assertEquals(listOf(c,b),filterFinanceHistory(rows,null,"","","Все","Все","","",setOf(2L,3L)))
        assertSame(rows,filterFinanceHistory(rows,null,"","","Все","Все","nonsense","",null))
    }

    @Test fun cachedFormattingMatchesLegacyAcrossLocalesAndConcurrentThreads() {
        val old = Locale.getDefault()
        try {
            for(locale in listOf(Locale.US, Locale.forLanguageTag("ru-RU"), Locale.forLanguageTag("ar-EG"))) {
                Locale.setDefault(locale)
                val symbols = DecimalFormatSymbols(locale).apply { groupingSeparator = ' '; decimalSeparator = ',' }
                val format = DecimalFormat("#,##0.00", symbols)
                val values = listOf(0.0,12.345,92237.119,-0.00001,-1234567.89)
                fun expected(v:Double) = (if(v < -0.0001) "−" else "") + "₽" + format.format(kotlin.math.abs(v))
                val expected = values.map(::expected)
                assertEquals(expected,values.map { money(it,"RUB") })
                val futures = (1..3).map {
                    java.util.concurrent.FutureTask { List(100) { values.map { v -> money(v,"RUB") } }.all { it == expected } }.also { Thread(it).start() }
                }
                assertTrue(futures.all { it.get() })
            }
        } finally { Locale.setDefault(old) }
    }
}
