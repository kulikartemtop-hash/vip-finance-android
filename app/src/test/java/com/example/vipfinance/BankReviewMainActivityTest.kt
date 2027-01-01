package com.example.vipfinance

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Test
import org.junit.Rule
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class BankReviewMainActivityTest {
    private val compose=createAndroidComposeRule<MainActivity>()
    private val seed=TestRule { base, _ ->
        object:Statement(){
            override fun evaluate(){
                val c=RuntimeEnvironment.getApplication()
                val store=FinanceStore(c)
                store.resetAllData()
                store.saveAccounts(listOf(Account("VTB-4582",1000.0),Account("Сбер 4582",500.0)))
                val alert=BankReview.parse("ВТБ","Покупка карта 4582 250 ₽. Баланс 700 ₽",System.currentTimeMillis(),"Push","mainQA")!!
                BankReviewRepository.ingest(c,listOf(alert))
                base.evaluate()
            }
        }
    }
    @get:Rule val rules:RuleChain=RuleChain.outerRule(seed).around(compose)

    @Test fun startupConfirmationUpdatesActualLedgerSeparatelyFromBalance() {
        val c=RuntimeEnvironment.getApplication()
        val store=FinanceStore(c)
        compose.waitUntil(timeoutMillis=20000){compose.onAllNodesWithText("Добавить операцию?").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Добавить операцию?").assertIsDisplayed()
        // The account card may now also be visible behind the modal.
        compose.onNode(hasText("VTB-4582",substring=false) and hasAnyAncestor(isDialog())).assertExists()
        compose.runOnIdle{
            assertTrue(store.loadTransactions().isEmpty())
            assertEquals(1000.0,store.loadAccounts().single{it.name=="VTB-4582"}.balance,0.001)
        }
        compose.onNode(hasText("Добавить",substring=false) and hasAnyAncestor(isDialog())).assertIsEnabled().performClick()
        compose.onNodeWithText("Сверить баланс?").assertIsDisplayed()
        compose.runOnIdle{
            val t=store.loadTransactions().single()
            assertEquals(250.0,t.amount,0.001);assertEquals("VTB-4582",t.accountName);assertFalse(t.income)
            assertEquals(750.0,store.loadAccounts().single{it.name=="VTB-4582"}.balance,0.001)
        }
        compose.onNodeWithText("Скорректировать",substring=false).assertIsEnabled().performClick()
        compose.runOnIdle{
            assertEquals(1,store.loadTransactions().size)
            assertEquals(700.0,store.loadAccounts().single{it.name=="VTB-4582"}.balance,0.001)
            assertEquals(500.0,store.loadAccounts().single{it.name=="Сбер 4582"}.balance,0.001)
            assertTrue(BankReviewRepository.visible(c).isEmpty())
        }
    }
}
