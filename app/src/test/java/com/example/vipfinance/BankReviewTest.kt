package com.example.vipfinance

import org.junit.Assert.*
import org.junit.Test

class BankReviewTest {
    private val now = 1750000000000L
    private fun parse(text: String, at: Long = now, source: String = "Push", key: String = "a") =
        BankReview.parse("ВТБ", text, at, source, key)
    private val purchase = "Покупка. Карта **4582 750 ₽ в Магнит. Доступно 12 400,50 ₽"

    @Test fun rublesAndActualBalance() {
        val a = parse(purchase)!!
        assertEquals("4582", a.card)
        assertEquals(750.0, a.amount!!, 0.001)
        assertEquals(false, a.income)
        assertEquals(12400.50, a.balance!!, 0.001)
        assertEquals("RUB", a.currency)
        assertEquals(now, a.timestamp)
        assertTrue(a.pending)
    }
    @Test fun merchantTitleAndSingleDecimalTBankPurchase() {
        val a = BankReview.parse("Т-Банк", "Магазин Тест Покупка на 700,5 ₽, счет карты *1234\nДоступно 1 290,00 ₽", now, "Push", "merchant")!!
        assertEquals("1234", a.card)
        assertEquals(700.5, a.amount!!, 0.001)
        assertEquals(1290.0, a.balance!!, 0.001)
        assertEquals(false, a.income)
        assertEquals("RUB", a.currency)
    }
    @Test fun incomeAndRefund() {
        assertEquals(true, parse("Зачисление на карту МИР-4582 +2 000 р. Остаток 3 000 р.")!!.income)
        assertEquals(true, parse("Возврат покупки 50 ₽ Карта 4582")!!.income)
    }
    @Test fun balanceOnlyNotExpense() {
        val a = parse("Карта 4582. Баланс 150 ₽")!!
        assertNull(a.amount)
        assertTrue(a.operationResolved)
        assertEquals(150.0, a.balance!!, 0.001)
    }
    @Test fun noOtpDeclineOrPromo() {
        assertNull(parse("Код 1234. Покупка 900 ₽ Никому не сообщайте"))
        assertNull(parse("Отказ. Покупка 900 ₽ по карте 4582"))
        assertNull(parse("Подтвердите оплату 100 ₽"))
        assertNull(parse("Кредит до 500000 ₽"))
        assertNull(parse("Скидка 30 ₽"))
    }
    @Test fun bankSendersAndReceipt() {
        assertEquals("Сбер", BankReview.smsBank("900"))
        assertEquals("Т-Банк", BankReview.smsBank("T-Bank"))
        assertEquals("Альфа-Банк", BankReview.smsBank("ALFA-BANK"))
        assertEquals("ВТБ", BankReview.smsBank("VTB"))
        assertNull(BankReview.smsBank("+79991234567"))
        val a = BankReview.parse("Электронный чек", "Электронный чек. Чек покупки 350 ₽", now, "SMS", "OFD")!!
        assertEquals(350.0, a.amount!!, 0.001)
        assertNull(a.balance)
    }
    @Test fun accountMustMatchBankCardAndCurrency() {
        val a = parse(purchase)!!
        val good = Account("VTB-4582", 1000.0)
        assertNull(BankReview.suggestedAccount(a, listOf(Account("Сбер 4582", 100.0))))
        assertEquals(good, BankReview.suggestedAccount(a, listOf(Account("Сбер 4582", 100.0), good)))
        assertNull(BankReview.suggestedAccount(a, listOf(good, Account("ВТБ карта 4582", 2.0))))
        assertNull(BankReview.suggestedAccount(a, listOf(good.copy(currency = "USD"))))
        assertNull(BankReview.suggestedAccount(parse("Покупка 750 ₽")!!, listOf(good)))
    }
    @Test fun rescanAndStrongCrossSourceDuplicate() {
        val a = parse(purchase)!!
        val sms = parse(purchase, now+1000, "SMS", "900")!!
        val resolved = a.copy(operationResolved = true)
        val merged = BankReview.merge(listOf(resolved), sms)
        assertEquals(1, merged.size)
        assertTrue(merged.single().operationResolved)
        assertEquals(setOf("Push","SMS"), merged.single().sources)
        assertEquals(merged, BankReview.merge(merged, sms))
        // Two same-value actual alerts from same channel remain distinct.
        assertEquals(2, BankReview.merge(merged, parse(purchase, now+2000, "SMS", "900")!!).size)
    }
    @Test fun identicalPurchasesAndDifferentBanksAreNotCollapsed() {
        val a = parse(purchase)!!
        assertEquals(2, BankReview.merge(listOf(a), parse(purchase, now+1000)!!).size)
        val other = BankReview.parse("Сбер",purchase,now,"SMS","900")!!
        assertEquals(2, BankReview.merge(listOf(a),other).size)
    }
    @Test fun windowsAndLatestBalance() {
        val old = parse(purchase, now-49*BANK_HOUR, key="old")!!
        val middle = parse(purchase, now-25*BANK_HOUR, key="middle")!!
        val recent = parse(purchase, now-2*BANK_HOUR, key="recent")!!
        val alerts = listOf(old,middle,recent)
        assertEquals(1, BankReview.visible(alerts,now,24).size)
        assertEquals(2, BankReview.visible(alerts,now,48).size)
        val list = BankReview.visible(alerts,now,72)
        assertEquals(3,list.size)
        assertTrue(list.first().balanceResolved)
        assertFalse(list.last().balanceResolved)
        assertTrue(BankReview.visible(listOf(recent.copy(operationResolved=true,balanceResolved=true)),now,72).isEmpty())
    }
    @Test fun possibleManualDuplicateOnlyForSelectedAccount() {
        val a = parse(purchase)!!
        val account = Account("VTB-4582", 1000.0)
        val tx = Transaction(title="Продукты",amount=750.0,income=false,accountName=account.name,timestamp=now-60000)
        assertEquals(listOf(tx),BankReview.similarTransactions(a,account,listOf(tx,tx.copy(accountName="Сбер 4582"), tx.copy(timestamp=now-3*BANK_HOUR))))
        assertEquals(emptyList<Transaction>(), BankReview.similarTransactions(a,account,listOf(tx.copy(income=true))))
    }

    @Test fun conflictingBalancesNeverHideSecondSameMerchantPurchase() {
        val first = parse("Покупка карта 4582 100 ₽ в Магнит. Баланс 900 ₽", now, "Push", "first")!!
        val second = parse("Покупка карта 4582 100 ₽ в Магнит. Баланс 800 ₽", now + 60_000, "SMS", "second")!!
        val confirmed = first.copy(operationResolved = true, balanceResolved = true)
        val forward = BankReview.merge(listOf(confirmed), second)
        val backward = BankReview.merge(listOf(second), confirmed)
        for (alerts in listOf(forward, backward)) {
            assertEquals(2, alerts.size)
            val pending = BankReview.visible(alerts, now + 60_000, 24).single()
            assertEquals(second.id, pending.id)
            assertFalse(pending.operationResolved)
            assertFalse(pending.balanceResolved)
            assertEquals(800.0, pending.balance!!, 0.001)
        }
        // Actual duplication through both channels still collapses and keeps decisions.
        val duplicate = parse("Покупка карта 4582 100 ₽ в Магнит. Баланс 900 ₽", now + 30_000, "SMS", "duplicate")!!
        assertEquals(1, BankReview.merge(listOf(confirmed), duplicate).size)
        assertTrue(BankReview.visible(BankReview.merge(listOf(confirmed), duplicate), now + 60_000, 24).isEmpty())
    }

    @Test fun balanceObservationTimeIsNotOperationTimeAndSurvivesReverseIngest() {
        val early = parse("Покупка карта 4582 100 ₽ в Магнит. Баланс 900 ₽", now - 60_000, "Push", "first")!!
        val late = parse("Покупка карта 4582 100 ₽ в Магнит. Баланс 900 ₽", now + 60_000, "SMS", "duplicate")!!
        val between = parse("Покупка карта 4582 200 ₽ в Пятёрочка. Баланс 1100 ₽", now, "Push", "between")!!
        for (pair in listOf(listOf(early, late), listOf(late, early))) {
            val merged = pair.fold(emptyList<BankAlert>(), BankReview::merge).single()
            assertEquals(early.timestamp, merged.timestamp)
            assertEquals(late.timestamp, merged.balanceTime)
            val visible = BankReview.visible(listOf(merged, between), now + 60_000, 24)
            assertFalse(visible.single { it.id == merged.id }.balanceResolved)
            assertTrue(visible.single { it.id == between.id }.balanceResolved)
        }
    }

    @Test fun balanceWindowIsIndependentOfMergedOperationWindow() {
        val cutoff = now - 24 * BANK_HOUR
        val early = parse("Покупка карта 4582 100 ₽ в Магнит. Баланс 900 ₽", cutoff - 1000, "Push", "first")!!
        val late = parse("Покупка карта 4582 100 ₽ в Магнит. Баланс 900 ₽", cutoff + 1000, "SMS", "duplicate")!!
        val merged = BankReview.merge(listOf(early), late)
        val visible = BankReview.visible(merged, now, 24).single()
        assertTrue(visible.operationResolved)
        assertFalse(visible.balanceResolved)
        assertEquals(late.timestamp, visible.balanceTime)
    }
    @Test fun splitCardDebitAndReimbursementMatchTheRealBankAmount() {
        val a = parse(purchase)!!
        val account = Account("VTB-4582", 1000.0)
        val own = Transaction(title="Чек (моя доля)",amount=250.0,income=false,accountName=account.name,timestamp=now-60000,splitTotal=750.0)
        val repayment = Transaction(title="Возврат долга",amount=750.0,income=true,accountName=account.name,timestamp=now-60000,operationType="transfer",reimbursementDebtId=123L)
        assertEquals(listOf(own),BankReview.similarTransactions(a,account,listOf(own,repayment)))
        assertTrue(BankReview.similarTransactions(a.copy(amount=250.0),account,listOf(own)).isEmpty())
        assertEquals(listOf(repayment),BankReview.similarTransactions(a.copy(income=true),account,listOf(own,repayment,repayment.copy(reimbursementDebtId=null))))
    }


    @Test fun ambiguousMoneyAndNonCompletedAlertsNeverCreateAnOperation() {
        for (text in listOf(
            "Покупка 1.234 ₽", "Покупка 1,234 ₽", "Покупка 1 2345 ₽",
            "Покупка 1.234 ₽. Комиссия 20 ₽", "Покупка 1,234 ₽. Комиссия 20 ₽",
            "Оплата 100 рублейОстаток", "Покупка не совершена 100 ₽",
            "Платёж не проведён 100 ₽", "Оплатите картой 100 ₽", "Получите кешбэк 100 ₽",
            "Предстоящий платёж 100 ₽", "Ожидает оплаты 100 ₽"
        )) assertNull(text,parse(text))
        assertEquals(1234.56,parse("Покупка 1 234,56 ₽")!!.amount!!,0.001)
        assertEquals(1234.56,parse("Оплата 1\u202f234.56 руб.")!!.amount!!,0.001)
        // Do not recover a fabricated balance suffix from malformed decimal text.
        val validOperation=parse("Покупка 100 ₽. Баланс 1.234 ₽")!!
        assertEquals(100.0,validOperation.amount!!,0.001)
        assertNull(validOperation.balance)
    }

    @Test fun contradictoryMerchantCannotBeMatchedOnlyByEqualBalance() {
        val first=parse("Покупка карта 4582 100 ₽ в Магнит. Баланс 900 ₽",now,"Push","first")!!
        val second=parse("Покупка карта 4582 100 ₽ в Пятёрочка. Баланс 900 ₽",now+60_000,"SMS","second")!!
        assertEquals(2,BankReview.merge(listOf(first),second).size)
        assertEquals(2,BankReview.merge(listOf(second),first).size)
        // Generic purchase text with the same known balance still matches one clear candidate.
        val generic=parse("Покупка карта 4582 100 ₽. Баланс 900 ₽",now+60_000,"SMS","generic")!!
        assertEquals(1,BankReview.merge(listOf(first),generic).size)
    }

    @Test fun equalTimeContradictoryBalancesAreNeverChosenArbitrarily() {
        val first=parse("Покупка карта 4582 100 ₽ в Магнит. Баланс 900 ₽",now,"SMS","a")!!
        val second=parse("Покупка карта 4582 100 ₽ в Магнит. Баланс 800 ₽",now,"SMS","b")!!
        for (alerts in listOf(listOf(first,second),listOf(second,first))) {
            val recent=BankReview.visible(alerts,now+1L,24)
            assertEquals(2,recent.size)
            assertTrue(recent.all{ it.balanceResolved && !it.operationResolved })
            assertTrue(BankReview.visible(alerts.map{it.copy(operationResolved=true)},now+1L,24).isEmpty())
        }
        // Equal time and genuinely equal balances produce at most one correction.
        val same=second.copy(balance=first.balance)
        assertEquals(1,BankReview.visible(listOf(first,same),now+1L,24).count{!it.balanceResolved})
    }

}
