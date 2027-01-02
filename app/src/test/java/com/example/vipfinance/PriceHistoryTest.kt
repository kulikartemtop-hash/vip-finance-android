package com.example.vipfinance

import org.junit.Assert.*
import org.junit.Test

class PriceHistoryTest {
    private fun observation(id:Long, index:Int = 0, store:String = "Store A", time:Long = id * 1000,
                            name:String = "Молоко 3.2%", currency:String = "RUB",
                            quantity:Double = 1.0, unit:String = "л", total:Double = 100.0): PriceObservation? =
        PriceObservation.fromReceipt(id,index,store,time,currency,name,quantity,unit,total)

    @Test fun equivalentUnitsAndCurrencyComparableButVariantsSeparate() {
        val lines = listOfNotNull(
            observation(1, quantity = 500.0, unit = "мл", total = 45.0),
            observation(2, name = "  МОЛОКО   3.2% ", total = 100.0),
            observation(3, name = "Молоко 2.5%", total = 80.0),
            observation(4, currency = "USD", total = 2.0),
            observation(5, unit = "шт", total = 95.0),
            observation(6, unit = "неизвестно", total = 30.0)
        )
        val data = itemPriceHistory(lines, 7000)
        assertEquals(4, data.size)
        val milk = data.single { it.key == PriceKey("молоко 3.2%", "л", "RUB") }
        assertEquals(100.0,milk.evidence[0].price,1e-8)
        assertEquals(90.0,milk.evidence[1].price,1e-8)
        assertEquals(11.111111,milk.stores.single().changePercent!!,1e-5)
    }

    @Test fun weightedReceiptLinesAndExactDuplicatesDoNotSkewPrice() {
        val a = observation(1, quantity = 500.0, unit = "г", name = "Яблоки", total = 60.0)!!
        val b = observation(1, index = 1, quantity = 1.5, unit = "кг", name = "Яблоки", total = 150.0)!!
        val data = itemPriceHistory(listOf(a,a,b), 10000).single()
        assertEquals(1,data.evidence.size)
        assertEquals(105.0,data.evidence.single().price,1e-8)
        assertEquals(2.0,data.evidence.single().quantity,1e-8)
        assertNull(data.stores.single().changePercent)
        assertNull(data.observedDifference)
    }

    @Test fun storeRankingUsesMostRecentSavedObservationNotHistoricalMinimum() {
        val data = itemPriceHistory(listOfNotNull(
            observation(1, total = 10.0),
            observation(2, total = 120.0),
            observation(3, store = "Store B", total = 95.0),
            observation(4, store = "Store B", time = 9000L, total = 1.0)
        ), 5000L).single()
        assertEquals("Store B",data.cheapest!!.latest.merchant)
        assertEquals(95.0,data.cheapest!!.latest.price,1e-9)
        assertEquals(25.0,data.observedDifference!!,1e-9)
        assertEquals(2,data.stores.size)
    }

    @Test fun invalidInputsAndFutureReceiptExcluded() {
        assertNull(observation(1, quantity = 0.0))
        assertNull(observation(1, total = Double.NaN))
        assertNull(observation(1, quantity = Double.POSITIVE_INFINITY))
        assertNull(observation(1, currency = "ABC"))
        assertNull(observation(1, store = ""))
        assertNull(observation(1, name = " "))
        assertNull(observation(1, total = -5.0))
        assertTrue(itemPriceHistory(listOf(observation(2)!!),1000L).isEmpty())
    }

    @Test fun sameTimestampCannotEstablishTrend() {
        val history = itemPriceHistory(listOf(observation(1,time=500L)!!,
            observation(2,time=500L,total=110.0)!!),1000L).single()
        assertNull(history.stores.single().previous)
    }
}
