package com.example.vipfinance

import com.example.vipfinance.ui.screens.homeDisplayBlocks
import org.junit.Assert.*
import org.junit.Test

class HomeLayoutTest {
    @Test fun defaultHomeStartsWithBalanceActionsAndAccountsWithoutDuplicateDailyBlock() {
        val shown = homeDisplayBlocks(emptyList())
        assertEquals(listOf("hero", "quick_actions", "accounts", "push_inbox", "money_flow", "pulse"), shown.take(6))
        assertEquals(shown, homeDisplayBlocks(FinanceStore.DEFAULT_HOME_BLOCKS))
        assertFalse("safe_to_spend" in shown)
        assertEquals(shown.distinct(), shown)
        assertEquals(FinanceStore.DEFAULT_HOME_BLOCKS.filterNot { it == "safe_to_spend" }.toSet(), shown.filterNot { it == "money_flow" }.toSet())
    }

    @Test fun customOrderAndHiddenBlocksStayUnchanged() {
        assertEquals(listOf("recent", "hero", "money_flow", "quick_actions"), homeDisplayBlocks(listOf("recent", "hero", "quick_actions")))
        assertEquals(listOf("pulse", "recent"), homeDisplayBlocks(listOf("pulse", "safe_to_spend", "recent")))
        assertEquals(listOf("safe_to_spend"), homeDisplayBlocks(listOf("safe_to_spend")))
    }
}
