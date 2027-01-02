package com.example.vipfinance
import org.junit.Test
import org.junit.Assert.*
class CashbackSavingsTest {
    private val now=System.currentTimeMillis()
    private val accounts=listOf(Account("A",10000.0),Account("B",10000.0))
    private val rules=listOf(CashbackRule(1,"A","Продукты",10.0,50.0),CashbackRule(2,"B","Продукты",5.0))
    @Test fun remainingCapRanksRealPayout() {
        val q=cashbackQuotes(rules,accounts,"Продукты",2000.0,"RUB",emptyMap(),now,false,emptyMap())
        assertEquals("B",q.first().rule.accountName);assertEquals(100.0,q.first().amount,0.001)
        assertEquals(50.0,q.last().amount,0.001)
        assertEquals(10.0,cashbackQuotes(rules,accounts,"Продукты",2000.0,"RUB",mapOf(1L to 40.0),now,false,emptyMap()).last().amount,0.001)
    }
    @Test fun forecastIsNotEarnedAndMissedCashbackIsEstimated() {
        val month=cashbackMonth(now)
        val t=Transaction(1,"Магнит",2000.0,false,"A","Продукты",month)
        val future=t.copy(id=2,timestamp=now+1000,balanceApplied=false,accountName="B")
        val s=cashbackSummary(rules,accounts,listOf(t,future),"RUB",false,emptyMap(),now)
        assertEquals(50.0,s.earned,0.001);assertEquals(50.0,s.missed,0.001)
        if(cashbackMonth(now+1000)==month) assertEquals(100.0,s.forecast,0.001)
        assertNull(s.byRule[2L])
        assertEquals(listOf("Продукты"),merchantCategories("магнит",listOf(t,future)))
    }
    @Test fun expirationAndOcrEvidence() {
        val q=cashbackQuotes(rules.map{it.copy(validUntil=now-1)},accounts,"Продукты",2000.0,"RUB",emptyMap(),now,false,emptyMap())
        assertTrue(q.isEmpty())
        val parsed=parseCashbackText("Продукты 5% лимит 500 ₽ с 01.01.2027 до 31.01.2027\nЗа всё 20%",listOf("Продукты"))
        assertEquals(1,parsed.size);assertEquals(5.0,parsed.first().percent,0.001);assertEquals(500.0,parsed.first().cap!!,0.001)
        assertNotNull(parsed.first().from);assertNotNull(parsed.first().until)
    }
}
