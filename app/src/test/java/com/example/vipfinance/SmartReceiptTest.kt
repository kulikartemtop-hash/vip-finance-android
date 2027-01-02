package com.example.vipfinance
import org.junit.Test
import org.junit.Assert.*
class SmartReceiptTest {
    @Test fun fiscalQrNoInventedItems() {
        val x=parseFiscalReceipt("t=20270102T1200&s=179.80&fn=123&i=15&fp=12345&n=1")!!
        assertEquals(179.8,x.total,0.001)
        assertEquals("123:15:12345",x.key)
        assertNull(parseFiscalReceipt("t=20270102T1200&s=179.80&fn=123&i=15&fp=12345&n=2"))
        assertNull(parseFiscalReceipt("t=20270231T1200&s=179.80&fn=123&i=15&fp=12345&n=1"))
    }
    @Test fun parsesItemsAndIgnoresSummaries() {
        val items=parseReceiptItems("Молоко 2 х 89.90 179.80\nХлеб 30.00\nИтого 209.80\nНДС 12.30",listOf(Category(name="Продукты")))
        assertEquals(2,items.size)
        assertEquals("Молоко",items[0].name)
        assertEquals(2.0,items[0].quantity,0.001)
        assertEquals(89.90,items[0].unitPrice,0.001)
        assertEquals("Продукты",items[0].category)
    }
    @Test fun matchingDoesNotDuplicateOrLinkWrongAccount() {
        val at=receiptDate("31.12.2026 12:00")!!
        val r=SavedReceipt(1,"Shop",at,"RUB",300.0,emptyList())
        val t=Transaction(id=29,title="Shop",amount=100.0,income=false,accountName="Card",timestamp=at,splitTotal=300.0)
        val a=Account("Card",700.0)
        assertEquals(listOf(t),receiptMatches(r,a,listOf(t,t.copy(id=30,accountName="Other"),t.copy(id=31,currency="USD")),emptyList()))
        assertTrue(receiptMatches(r,a,listOf(t),listOf(r.copy(transactionId=29))).isEmpty())
        val future=System.currentTimeMillis()+86400000L
        assertTrue(receiptMatches(r.copy(timestamp=future),a,listOf(t.copy(timestamp=future)),emptyList()).isEmpty())
        assertFalse(receiptValid(r.copy(timestamp=future)))
    }
}
