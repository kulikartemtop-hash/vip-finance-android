package com.example.vipfinance

import org.junit.Assert.*
import org.junit.Test

class CoreLedgerTest {
    private val a = Account("A", 1000.0)
    private val b = Account("B", 50.0, currency = "USD")
    private val goal = Goal(id = 1L, name = "Goal", target = 500.0, saved = 100.0)
    private val base = Transaction(id = 1L, title = "Test", amount = 100.0, income = false, accountName = "A",
        currency = "RUB", timestamp = 10L)

    @Test fun scheduledTransferFreezesCreditAndIsIdempotentAcrossRates() {
        val due = base.copy(operationType = "transfer", toAccountName = "B", balanceApplied = false, transferTargetAmount = null)
        val ledger = CoreLedger(listOf(a,b), listOf(due), emptyList())
        val rates = mapOf("RUB" to 100.0, "USD" to 1.0)
        assertNull(postDueCoreTransactions(ledger, rates, 9L))
        assertNull(postDueCoreTransactions(ledger, emptyMap(), 11L))
        val posted = postDueCoreTransactions(ledger, rates, 11L)!!
        assertEquals(900.0, posted.accounts[0].balance, 0.0001)
        assertEquals(51.0, posted.accounts[1].balance, 0.0001)
        assertTrue(posted.transactions.single().balanceApplied)
        assertEquals(1.0, posted.transactions.single().transferTargetAmount!!, 0.0001)
        val updatedRates = mapOf("RUB" to 50.0, "USD" to 1.0)
        assertNull(postDueCoreTransactions(posted, updatedRates, 11L))
        val reversed = reverseCoreTransaction(posted, due.id, updatedRates)!!
        assertEquals(ledger.accounts, reversed.accounts)
        assertTrue(reversed.transactions.isEmpty())
    }

    @Test fun goalContributionReversalRefundsOnceAndPreservesSavedBalance() {
        val deposit = base.copy(category = "Цели", roundUpGoalId = 1L, roundUpDebit = 0.0, roundUpCredit = 100.0)
        val ledger = CoreLedger(listOf(a.copy(balance = 900.0)), listOf(deposit), listOf(goal))
        val removed = reverseCoreTransaction(ledger, deposit.id, emptyMap())!!
        assertEquals(1000.0, removed.accounts.single().balance, 0.0001)
        assertEquals(0.0, removed.goals.single().saved, 0.0001)
        assertNull(reverseCoreTransaction(removed, deposit.id, emptyMap()))
        assertNull(reverseCoreTransaction(ledger.copy(goals = listOf(goal.copy(saved = 50.0))), deposit.id, emptyMap()))
    }

    @Test fun roundupReversalRefundsExpenseAndExactExtraDebit() {
        val t = base.copy(amount = 97.0, roundUpGoalId = 1L, roundUpDebit = 3.0, roundUpCredit = 3.0)
        val ledger = CoreLedger(listOf(a.copy(balance = 900.0)), listOf(t), listOf(goal.copy(saved = 103.0)))
        val removed = reverseCoreTransaction(ledger, t.id, emptyMap())!!
        assertEquals(a, removed.accounts.single())
        assertEquals(goal, removed.goals.single())
    }

    @Test fun invalidForeignCurrencyDebitAndOrphanedLegacyTransferAreNeverPostedOrReversed() {
        assertNotNull(transactionValidationError(base.copy(currency = "USD"), listOf(a,b), emptyMap()))
        val tx = base.copy(operationType = "transfer", toAccountName = "B")
        assertNull(reverseCoreTransaction(CoreLedger(listOf(a,b), listOf(tx), emptyList()), tx.id, emptyMap()))
        val mismatch = base.copy(currency = "USD", balanceApplied = false)
        assertNull(postDueCoreTransactions(CoreLedger(listOf(a,b), listOf(mismatch), emptyList()), emptyMap(), 11L))
        val hiddenSplit = base.copy(splitTotal = 300.0, balanceApplied = false)
        assertNull(postDueCoreTransactions(CoreLedger(listOf(a,b), listOf(hiddenSplit), emptyList()), emptyMap(), 11L))
    }
}
