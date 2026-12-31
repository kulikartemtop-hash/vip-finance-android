package com.example.vipfinance

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.vipfinance.ui.dialogs.BankReviewDialog
import com.example.vipfinance.ui.theme.VIPFinanceTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class BankReviewUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun expenseThenIndependentBalanceConfirmation() {
        val at=System.currentTimeMillis()
        val a=BankReview.parse("ВТБ","Покупка карта 4582 250 ₽. Баланс 700 ₽",at,"Push","qa")!!
        val alerts=mutableStateOf(listOf(a))
        val accounts=mutableStateOf(listOf(Account("VTB-4582",1000.0),Account("Сбер 4582",500.0)))
        var records=0
        var adjustments=0
        compose.setContent {
            VIPFinanceTheme(theme="dark",style="graphite_gold") {
                BankReviewDialog(alerts.value,accounts.value,emptyList(),listOf(Category(name="Покупки")),
                    suggestCategory={"Покупки"},
                    onRecord={ alert,account,_ ->
                        records++
                        accounts.value=accounts.value.map{if(it.name==account.name)it.copy(balance=it.balance-alert.amount!!) else it}
                        alerts.value=listOf(alert.copy(operationResolved=true))
                    },
                    onResolve={ alert,operation ->
                        alerts.value=listOf(if(operation) alert.copy(operationResolved=true) else alert.copy(balanceResolved=true)).filter{it.pending}
                    },
                    onBalance={ alert,account ->
                        adjustments++
                        accounts.value=accounts.value.map{if(it.name==account.name) it.copy(balance=alert.balance!!) else it}
                        alerts.value=emptyList()
                    },onDismiss={})
            }
        }
        compose.onNodeWithText("Добавить операцию?").assertIsDisplayed()
        compose.onNodeWithText("VTB-4582").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { assertEquals(0,records); assertEquals(0,adjustments) }
        compose.onNodeWithText("Добавить",substring=false).assertIsEnabled().performClick()
        compose.onNodeWithText("Сверить баланс?").assertIsDisplayed()
        compose.onNodeWithText("₽750,00",substring=true).assertExists()
        compose.onNodeWithText("₽700,00",substring=true).assertExists()
        compose.runOnIdle { assertEquals(1,records); assertEquals(0,adjustments);assertEquals(750.0,accounts.value.first().balance,0.001) }
        compose.onNodeWithText("Скорректировать").assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(1,adjustments);assertEquals(700.0,accounts.value.first().balance,0.001);assertEquals(500.0,accounts.value.last().balance,0.001) }
    }
    @Test fun unknownCardCannotConfirmWithoutSelection() {
        val a=BankReview.parse("ВТБ","Покупка карта 9999 20 ₽",System.currentTimeMillis(),"Push","qa2")!!
        var recorded=false
        compose.setContent {
            VIPFinanceTheme(theme="dark",style="graphite_gold") {
                BankReviewDialog(listOf(a),listOf(Account("VTB-4582",1000.0)),emptyList(),listOf(Category(name="Покупки")),suggestCategory={"Покупки"},onRecord={_,_,_-> recorded=true},onResolve={_,_->},onBalance={_,_->},onDismiss={})
            }
        }
        compose.onNodeWithText("Выберите счёт или карту").assertExists()
        compose.onNodeWithText("Добавить",substring=false).assertIsNotEnabled()
        compose.runOnIdle{assertFalse(recorded)}
        compose.onNodeWithText("Выберите счёт или карту").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText("VTB-4582",substring=false).performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText("Добавить",substring=false).assertIsEnabled().performClick()
        compose.runOnIdle{assertTrue(recorded)}
    }
}
