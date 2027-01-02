package com.example.vipfinance
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.json.JSONObject

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35], manifest=Config.NONE)
class SubscriptionPriceTest {
    private val now = subscriptionDate("15.01.2027")!! + 12*3600000L
    private val sub = Subscription(id=10,name="QAPlus",amount=100.0,accountName="Card",nextDate="15.01.2027",intervalCount=3)
    private val paid = Transaction(id=20,title="QAPlus",amount=150.0,income=false,accountName="Card",currency="RUB",category="Подписки",timestamp=now-3600000)
    @Test fun onlyExactBookedPaymentAndCadence() {
        val alert = subscriptionIncreases(listOf(sub),listOf(paid),now).single()
        assertEquals(200.0,alert.yearlyExtra,0.001)
        for (t in listOf(paid.copy(accountName="Other"),paid.copy(currency="EUR"),paid.copy(title="QAPlus extra"),paid.copy(timestamp=now-86400000),paid.copy(balanceApplied=false),paid.copy(timestamp=now+1000),paid.copy(income=true),paid.copy(splitTotal=200.0))) {
            assertTrue(subscriptionIncreases(listOf(sub),listOf(t),now).isEmpty())
        }
        assertTrue(subscriptionIncreases(listOf(sub),listOf(paid,paid.copy(id=21)),now).isEmpty())
        assertTrue(subscriptionIncreases(listOf(sub,sub.copy(id=11)),listOf(paid),now).isEmpty())
        assertTrue(subscriptionIncreases(listOf(sub.copy(accountName="")),listOf(paid),now).isEmpty())
    }

    @Test fun confirmedOrRejectedOnlyOnceAndManualPriceHistory() {
        val alert=subscriptionIncreases(listOf(sub),listOf(paid),now).single()
        val accepted=resolveSubscriptionIncrease(sub,alert,true,now)
        assertEquals(150.0,accepted.amount,0.001)
        assertEquals("15.04.2027",accepted.nextDate)
        assertEquals(20L,subscriptionPriceHistory(accepted).single().paymentId)
        assertTrue(subscriptionIncreases(listOf(accepted),listOf(paid),now).isEmpty())
        val rejected=resolveSubscriptionIncrease(sub,alert,false,now)
        assertEquals(sub.amount,rejected.amount,0.001)
        assertTrue(subscriptionPriceHistory(rejected).isEmpty())
        assertTrue(subscriptionIncreases(listOf(rejected),listOf(paid),now).isEmpty())
        val edited=subscriptionEditedPrice(accepted,accepted.copy(amount=175.0),now+1000)
        assertEquals(2,subscriptionPriceHistory(edited).size)
        assertNull(subscriptionPriceHistory(edited).first().paymentId)
        val store=FinanceStore(RuntimeEnvironment.getApplication())
        store.resetAllData()
        store.saveSubscriptions(listOf(edited))
        assertEquals(edited,store.loadSubscriptions().single())
        val saved=store.exportBackupJson()
        store.saveSubscriptions(emptyList())
        assertTrue(store.importBackupJson(saved))
        assertEquals(edited,store.loadSubscriptions().single())
        val old=JSONObject(saved)
        val node=old.getJSONArray("subscriptions").getJSONObject(0)
        listOf("priceHistory","priceReviewed","priceNotified","priceObservedAfter").forEach { node.remove(it) }
        assertTrue(store.importBackupJson(old.toString()))
        assertTrue(subscriptionPriceHistory(store.loadSubscriptions().single()).isEmpty())
        store.resetAllData()
    }
}
