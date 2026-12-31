package com.example.vipfinance

import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class FinancialPulseTest {
    private fun at(day: Int, month: Int = Calendar.JANUARY, year: Int = 2027, hour: Int = 12): Long =
        Calendar.getInstance().apply { clear(); set(year, month, day, hour, 0) }.timeInMillis
    private val now = at(10)
    private fun spend(id: Long, day: Int, amount: Double, name: String = "Карта", title: String = "Продукты",
                      applied: Boolean = true, repeat: String = "Не повторять", recurring: Long? = null,
                      currency: String = "RUB", category: String = "Продукты") =
        Transaction(id, title, amount, false, name, category, at(day), currency, repeat = repeat, recurringId = recurring, balanceApplied = applied)
    private fun calculate(accounts: List<Account> = listOf(Account("Карта",10000.0)),
        tx: List<Transaction> = emptyList(), budgets: List<Budget> = emptyList(), reminders: List<Reminder> = emptyList(),
        debts: List<Debt> = emptyList(), subs: List<Subscription> = emptyList(), auto: Boolean = true, rates: Map<String,Double> = emptyMap()) =
        calculateFinancialPulse(accounts,tx,budgets,reminders,debts,subs,"RUB",auto,rates,now)

    @Test fun salaryHorizonReservesPaymentsAndDoesNotDoubleSubtractToday() {
        val history = (3..9).map { spend(it.toLong(),it,100.0) }
        val salary = Transaction(90,"Зарплата",50000.0,true,"Карта","Зарплата",at(20),"RUB",balanceApplied=false)
        val result = calculate(tx=history+spend(91,10,200.0)+salary, reminders=listOf(Reminder(1,"Квартплата",2000.0,"15.01.2027")))
        assertEquals("Зарплата",result.incomeTitle)
        assertEquals(11,result.days)
        assertEquals(2000.0,result.reserved!!,0.001)
        assertEquals(200.0,result.spentToday!!,0.001)
        assertEquals(8200.0/11-200.0,result.availableToday!!,0.001)
        assertEquals(100.0,result.averageDailyExpense!!,0.001)
        assertEquals(7000.0,result.projectedBalance!!,0.001)
    }
    @Test fun unknownIncomeFallsBackToMonthAndEmptyHistoryDoesNotInventTrend() {
        val p=calculate()
        assertNull(p.incomeTitle); assertEquals(22,p.days); assertNull(p.averageDailyExpense)
        assertEquals(10000.0,p.projectedBalance!!,0.001)
        assertEquals(10000.0/22,p.availableToday!!,0.001)
        val empty=calculate(accounts=emptyList())
        assertNull(empty.availableToday);assertNull(empty.projectedBalance)
    }
    @Test fun hiddenAccountsAndTransfersDoNotInflateSpendingOrCapital() {
        val hidden=Account("Скрытый",99999.0,true)
        val transfer=spend(2,10,1000.0).copy(operationType="transfer",toAccountName="Скрытый")
        val p=calculate(accounts=listOf(Account("Карта",10000.0),hidden),
            tx=listOf(spend(1,10,120.0),transfer,spend(3,10,800.0,"Скрытый"),spend(4,12,300.0,applied=false)))
        assertEquals(10000.0,p.balance!!,0.001)
        assertEquals(120.0,p.spentToday!!,0.001)
        assertEquals(300.0,p.reserved!!,0.001)
    }
    @Test fun recurringSeriesDoesNotMultiplyOldOccurrencesAndExactReminderIsNotDuplicated() {
        val earlier=spend(1,3,500.0,title="Интернет",repeat="Еженедельно",recurring=200)
        val latest=spend(2,10,500.0,title="Интернет",repeat="Еженедельно",recurring=200)
        val p=calculate(tx=listOf(earlier,latest),reminders=listOf(Reminder(2,"Интернет",500.0,"17.01.2027")))
        assertEquals(1500.0,p.reserved!!,0.001) // Jan 17,24,31
        assertEquals(500.0,p.spentToday!!,0.001)
        assertEquals(0.0,p.variableToday!!,0.001)
    }
    @Test fun missingCurrencyRateNeverMixesNominalMoney() {
        val accounts=listOf(Account("Карта",10000.0),Account("USD",100.0,currency="USD"))
        val missing=calculate(accounts=accounts)
        assertTrue(missing.incomplete); assertNull(missing.availableToday)
        val noAuto=calculate(accounts=accounts,auto=false,rates=mapOf("RUB" to 90.0,"USD" to 1.0))
        assertTrue(noAuto.incomplete); assertNull(noAuto.availableToday)
        val known=calculate(accounts=accounts,rates=mapOf("RUB" to 90.0,"USD" to 1.0))
        assertEquals(19000.0,known.balance!!,0.001);assertFalse(known.incomplete)
    }
    @Test fun budgetRiskUsesActualAndPendingOperationsWithoutSummingOverlappingLimits() {
        val b=Budget(1,"Продукты","Продукты",limit=1000.0)
        val b2=Budget(2,"Всё",limit=2000.0)
        val result=calculate(tx=listOf(spend(1,8,600.0),spend(2,12,300.0,applied=false)),budgets=listOf(b,b2))
        val risk=result.budgetRisk!!
        assertEquals("Продукты",risk.name)
        assertEquals(.6,risk.usedRatio,.001)
        assertTrue(risk.expectedRatio>1)
        assertEquals(300.0,result.reserved!!,.001)
    }
    @Test fun obligationsCanExceedBalanceAndDoNotPromiseSpendableMoney() {
        val p=calculate(accounts=listOf(Account("Карта",100.0)),reminders=listOf(Reminder(1,"Счёт",200.0,"10.01.2027")))
        assertEquals(0.0,p.availableToday!!,.001)
        assertEquals(-100.0,p.projectedBalance!!,.001)
    }
    @Test fun subscriptionIntervalsReserveOnlyScheduledCycles() {
        val daily = Subscription(name="Daily",amount=100.0,accountName="Карта",period="День",intervalCount=10,nextDate="10.01.2027")
        val quarterly = Subscription(name="Quarterly",amount=300.0,accountName="Карта",intervalCount=3,nextDate="10.12.2026")
        assertEquals(600.0, calculate(subs=listOf(daily,quarterly)).reserved!!,0.001) // 3 daily + one overdue quarter, no invented Jan charge
    }
}
