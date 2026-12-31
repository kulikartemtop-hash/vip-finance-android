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
    @Test fun customIntervalsAndAnchorSurviveRecordingCharge() {
        val quarterly = Subscription(name="Quarter",amount=300.0,nextDate="31.01.2027",intervalCount=3)
        assertEquals(listOf("31.01.2027","30.04.2027","31.07.2027","31.10.2027"), dates(quarterly,"01.01.2027","31.12.2027"))
        assertEquals(100.0,subscriptionMonthlyEquivalent(quarterly,300.0),0.001)
        assertEquals("Каждые 3 мес.", subscriptionPeriodLabel(quarterly))
        val after=subscriptionAfterCharge(quarterly,date("25.01.2027"))
        assertEquals("30.04.2027",after.nextDate)
        assertEquals(31,after.anchorDay)
        assertEquals(listOf("30.04.2027","31.07.2027"),dates(after,"01.04.2027","31.07.2027"))
        assertEquals("31.07.2027", subscriptionAfterCharge(after,date("01.05.2027")).nextDate)
        val days=quarterly.copy(nextDate="01.01.2027",period="День",intervalCount=10)
        assertEquals(listOf("01.01.2027","11.01.2027","21.01.2027","31.01.2027"),dates(days,"01.01.2027","31.01.2027"))
        assertEquals(listOf("01.01.2027","15.01.2027","29.01.2027"),dates(days.copy(period="Неделя",intervalCount=2),"01.01.2027","31.01.2027"))
        assertEquals(listOf("01.01.2027","01.01.2029"),dates(days.copy(period="Год",intervalCount=2),"01.01.2027","31.12.2029"))
    }
    @Test fun pickerDatePreservesCivilDayAcrossTimeZones() {
        val old = java.util.TimeZone.getDefault()
        try {
            for (zone in listOf("America/Los_Angeles", "Pacific/Kiritimati", "Europe/Moscow")) {
                java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(zone))
                val selected = requireNotNull(subscriptionPickerMillis("31.03.2027"))
                assertEquals(1806451200000L, selected)
                assertEquals("31.03.2027", subscriptionPickerDate(selected))
                assertEquals("31.03.2027", SimpleDateFormat("dd.MM.yyyy",Locale.ROOT).format(Date(date("31.03.2027"))))
            }
        } finally { java.util.TimeZone.setDefault(old) }
        assertNull(subscriptionPickerMillis("31.02.2027"))
    }
    @Test fun editPreservesIdentityPauseAndArtworkAndResetsChangedAnchor() {
        val old = Subscription(id=44,name="Old",amount=100.0,category="Custom",accountName="A",
            period="Месяц",nextDate="28.02.2027",active=false,icon="star",color="#112233",intervalCount=1,anchorDay=31)
        val edited = subscriptionWithEdits(old," New ",200.0,"USD","B","Месяц","15.03.2027",3)
        assertEquals(44L,edited.id)
        assertFalse(edited.active)
        assertEquals("Custom",edited.category)
        assertEquals("star",edited.icon)
        assertEquals("#112233",edited.color)
        assertEquals("New",edited.name)
        assertEquals(200.0,edited.amount,0.001)
        assertEquals("USD",edited.currency)
        assertEquals("B",edited.accountName)
        assertEquals(3,edited.intervalCount)
        assertEquals(0,edited.anchorDay)
        assertEquals(listOf("15.03.2027","15.06.2027"),dates(edited.copy(active=true),"01.03.2027","30.06.2027"))
        assertEquals(31,subscriptionWithEdits(old,"Renamed",100.0,"RUB","A","Месяц","28.02.2027",3).anchorDay)
    }
}
