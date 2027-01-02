package com.example.vipfinance
import org.junit.Assert.*
import org.junit.Test

class SplitLedgerTest {
    private val base = SplitLedger(listOf(Account("Карта", 10000.0), Account("Наличные", 0.0), Account("USD", 100.0, currency="USD")), emptyList(), emptyList())

    @Test fun grossDebitPersonalExpenseAndRepayments() {
        val split = base.split("Ужин", "Карта", "Кафе", 3000.0, listOf("Оля", "Петя"), null, 1000)!!
        assertEquals(7000.0, split.accounts[0].balance, 0.0)
        assertEquals(1000.0, split.transactions.single().amount, 0.0)
        assertEquals(3000.0, split.transactions.single().splitTotal!!, 0.0)
        assertEquals(2000.0, split.debts.sumOf { it.amount }, 0.0)
        val debt = split.debts.first()
        val part = split.repay(debt.id, "Наличные", 400.0, null, 1001)!!
        assertEquals(400.0, part.accounts[1].balance, 0.0)
        assertEquals(600.0, part.debts.first().outstanding(), 0.0)
        assertEquals("transfer", part.transactions.last().operationType)
        assertNull(part.repay(debt.id, "Наличные", 700.0, null, 1002))
        assertNull(part.remove(split.transactions.single().id))
        assertEquals(split, part.remove(part.transactions.last().id))
        assertEquals(base, split.remove(split.transactions.single().id))
    }

    @Test fun alreadyRecordedBankExpenseAndReimbursementNoDoubleDebitOrCredit() {
        val existing = Transaction(id=1, title="Покупка", amount=3000.0, income=false, accountName="Карта", note="Банковская сверка: 7")
        val bank = base.copy(accounts=base.accounts.map { if(it.name=="Карта") it.copy(balance=7000.0) else it }, transactions=listOf(existing))
        val split = bank.split("Покупка", "Карта", "Кафе", 3000.0, listOf("Друг", "Друг 2"), 1, 2000)!!
        assertEquals(7000.0, split.accounts[0].balance, 0.0)
        assertEquals(1L, split.transactions.single().id)
        assertNull(split.split("Покупка", "Карта", "Кафе", 3000.0, listOf("Друг"), 1, 3000))
        val credit = Transaction(id=3, title="Возврат", amount=1000.0, income=true, accountName="Карта")
        val received = split.copy(accounts=split.accounts.map { if(it.name=="Карта") it.copy(balance=8000.0) else it }, transactions=split.transactions + credit)
        val applied = received.repay(split.debts.first().id, "Карта", 1000.0, 3, 3001)!!
        assertEquals(8000.0, applied.accounts[0].balance, 0.0)
        assertEquals(0.0, applied.debts.first().outstanding(), 0.0)
        assertNull(applied.repay(split.debts.last().id, "Карта", 1000.0, 3, 3002))
    }

    @Test fun exactCurrencyMinorUnits() {
        val split = base.split("USD", "USD", "Кафе", 10.00, listOf("A", "B"), null, 1000)!!
        assertEquals(90.0, split.accounts[2].balance, 0.0)
        assertEquals(3.34, split.transactions.single().amount, 0.0)
        assertEquals(listOf(3.33,3.33), split.debts.map { it.amount })
        assertTrue(split.debts.all { it.currency=="USD" })
        assertNull(split.repay(split.debts.first().id, "Карта", 3.33, null, 1001))
        assertNull(splitShares(0.001, "USD", 2))
        assertEquals(listOf(4.0,3.0,3.0), splitShares(10.0, "JPY", 3))
    }
}
