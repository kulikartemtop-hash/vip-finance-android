package com.example.vipfinance

import com.example.vipfinance.ui.screens.historyAmount
import org.junit.Assert.*
import org.junit.Test

class CompactHistoryTest {
    @Test fun amountsRemainExactlyFormattedForIncomeExpenseAndTransfer() {
        val n = 123456789.07
        for (c in listOf("RUB", "USD", "EUR")) {
            for (prefix in listOf("+ ", "− ", "⇄ ", "")) {
                assertEquals(prefix + money(n, c), historyAmount(n, c, prefix, false))
            }
        }
    }

    @Test fun hiddenHistoryDoesNotLeakAmountCurrencyOrSign() {
        for (n in listOf(0.0, -42.1, 123456789.07)) {
            for (prefix in listOf("+ ", "− ", "⇄ ", "")) {
                assertEquals("••••••", historyAmount(n, "RUB", prefix, true))
                assertEquals("••••••", historyAmount(n, "USD", prefix, true))
            }
        }
    }
}
