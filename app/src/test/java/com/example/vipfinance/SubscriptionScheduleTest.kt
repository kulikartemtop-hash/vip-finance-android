package com.example.vipfinance

import org.junit.Assert.*
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SubscriptionScheduleTest {
    private fun date(s: String) = requireNotNull(subscriptionDate(s))
    private fun dates(sub: Subscription, from: String, to: String) =
        subscriptionDates(sub, date(from), date(to)).map { SimpleDateFormat("dd.MM.yyyy", Locale.ROOT).format(Date(it)) }

    @Test fun monthlyChargesOnExactDayAndMonthEnd() {
        val sub = Subscription(name="Test", amount=125.0, nextDate="31.01.2028")
        assertEquals(listOf("31.01.2028","29.02.2028","31.03.2028"), dates(sub,"01.01.2028","31.03.2028"))
        assertEquals(listOf("31.03.2028"), dates(sub,"01.03.2028","31.03.2028"))
    }
    @Test fun weeklyAndYearlyAnchorAndNoPastCharges() {
        val weekly = Subscription(name="Weekly", amount=10.0, period="Неделя", nextDate="02.01.2027")
        assertEquals(listOf("09.01.2027","16.01.2027"), dates(weekly,"05.01.2027","20.01.2027"))
        val yearly = weekly.copy(period="Год", nextDate="29.02.2024")
        assertEquals(listOf("28.02.2027","29.02.2028"), dates(yearly,"01.01.2027","31.12.2028"))
    }
    @Test fun pausedInvalidAndPaidChargesDoNotForecast() {
        val sub = Subscription(name="Test", amount=125.0, nextDate="05.01.2027",accountName="QA")
        val from=date("01.01.2027"); val through=date("31.01.2027")
        assertTrue(subscriptionDates(sub.copy(active=false),from,through).isEmpty())
        assertNull(subscriptionDate("31.02.2027"))
        assertNull(subscriptionDate("05.01.2027xyz"))
        val tx = Transaction(title="Test",amount=125.0,income=false,accountName="QA",timestamp=date("05.01.2027"))
        assertTrue(subscriptionPayments(listOf(sub),listOf(tx),from,through,through).isEmpty())
        assertEquals(1,subscriptionPayments(listOf(sub),listOf(tx.copy(balanceApplied=false)),from,through,through).size)
        assertEquals(1,subscriptionPayments(listOf(sub),listOf(tx.copy(timestamp=date("06.01.2027"))),from,through,through).size)
        assertEquals(1,subscriptionPayments(listOf(sub,sub.copy(id=2)),listOf(tx),from,through,through).size)
    }
}
