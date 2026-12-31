package com.example.vipfinance

import org.junit.Assert.*
import org.junit.Test

class FinanceIntegrityTest {
    private val a = Account("A", 1000.0)
    private val b = Account("B", 500.0)
    private val transfer = Transaction(
        title = "Transfer", amount = 200.0, income = false,
        accountName = "A", toAccountName = "B", operationType = "transfer"
    )

    @Test fun transferMustUseTwoExistingDistinctAccounts() {
        assertNull(transactionValidationError(transfer, listOf(a,b), emptyMap()))
        assertNotNull(transactionValidationError(transfer.copy(accountName = "B"), listOf(a,b), emptyMap()))
        assertNotNull(transactionValidationError(transfer.copy(toAccountName = ""), listOf(a,b), emptyMap()))
        assertNotNull(transactionValidationError(transfer.copy(toAccountName = "Missing"), listOf(a,b), emptyMap()))
        assertNotNull(transactionValidationError(transfer.copy(amount = Double.POSITIVE_INFINITY), listOf(a,b), emptyMap()))
    }

    @Test fun crossCurrencyTransferRequiresKnownPositiveRate() {
        val foreign = b.copy(currency = "USD")
        assertNotNull(transactionValidationError(transfer, listOf(a, foreign), emptyMap()))
        assertNull(transactionValidationError(transfer, listOf(a, foreign), mapOf("RUB" to 100.0,"USD" to 1.0)))
        assertNotNull(transactionValidationError(transfer, listOf(a, foreign), mapOf("RUB" to 0.0,"USD" to 1.0)))
    }

    @Test fun duplicateNamesBlockedIgnoringCaseAndSpace() {
        assertTrue(isDuplicateAccountName(" a ", listOf("A")))
        assertFalse(isDuplicateAccountName("B", listOf("A")))
    }

    @Test fun repairPreservesAllBalancesAndExistingNames() {
        val accounts = listOf(a, a.copy(balance = 100.0), b, a.copy(name = "A (2)", balance = 20.0))
        val fixed = uniqueAccountNames(accounts)
        assertEquals(listOf("A","A (3)","B","A (2)"), fixed.map { it.name })
        assertEquals(accounts.map { it.balance }, fixed.map { it.balance })
        assertEquals(fixed, uniqueAccountNames(fixed))
    }

    @Test fun roundUpClampsDebitToRemainingGoal() {
        val goal = Goal(id = 1L, name = "Test", target = 100.0, saved = 98.0)
        val result = calculateRoundUp(93.0, 100, 500.0, "RUB", goal, emptyMap())
        assertNotNull(result)
        assertEquals(2.0, result!!.debit, 0.000001)
        assertEquals(2.0, result.credit, 0.000001)
    }

    @Test fun roundUpHandlesForeignCurrencyWithoutLosingFunds() {
        val goal = Goal(id = 1, name = "Test", target = 10.0, saved = 9.0, currency = "USD")
        val rates = mapOf("RUB" to 100.0, "USD" to 1.0)
        val cap = calculateRoundUp(1.0, 500, 1000.0, "RUB", goal, rates)!!
        assertEquals(100.0, cap.debit, 0.000001)
        assertEquals(1.0, cap.credit, 0.000001)
        assertNull(calculateRoundUp(1.0, 500, 1000.0, "RUB", goal, emptyMap()))
        assertNull(calculateRoundUp(1.0, 500, 1.0, "RUB", goal, rates))
        assertNull(calculateRoundUp(100.0, 100, 1000.0, "RUB", goal, rates))
    }

    @Test fun deletionProtectsAllPersistedAccountReferences() {
        assertTrue(accountHasLinks("A", listOf(transfer)))
        assertTrue(accountHasLinks("B", listOf(transfer)))
        assertTrue(accountHasLinks("A", emptyList(), budgets=listOf(Budget(name="Test",limit=10.0,accountName="A"))))
        assertTrue(accountHasLinks("A", emptyList(), templates=listOf(QuickTemplate(title="Test",amount=10.0,accountName="A"))))
        assertTrue(accountHasLinks("A", emptyList(), subscriptions=listOf(Subscription(name="Test",amount=10.0,accountName="A",active=false))))
        assertTrue(accountHasLinks("A", emptyList(), cashbackRules=listOf(CashbackRule(accountName="A",category="Test",percent=1.0))))
        assertFalse(accountHasLinks("Empty", listOf(transfer)))
    }
}
