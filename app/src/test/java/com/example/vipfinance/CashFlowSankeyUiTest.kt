package com.example.vipfinance

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.vipfinance.ui.components.CashFlowSankeyCard
import com.example.vipfinance.ui.theme.VIPFinanceTheme
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class CashFlowSankeyUiTest {
    @get:Rule val compose=createComposeRule()
    @Test fun selectingLegendDrillsExactIdsAcrossFinishesAndPrivacyRemovesDrawable() {
        val style=mutableStateOf(VipStyles.GOLD)
        val hidden=mutableStateOf(false)
        val tx=listOf(
            Transaction(id=1,title="Salary",amount=1000.0,income=true,category="Зарплата"),
            Transaction(id=2,title="Market",amount=200.0,income=false,category="Продукты"),
            Transaction(id=3,title="Other Market",amount=150.0,income=false,category="Продукты"),
            Transaction(id=4,title="Bus",amount=50.0,income=false,category="Транспорт")
        )
        var opened:Pair<String,Set<Long>>?=null
        compose.setContent {
            VIPFinanceTheme(theme="dark",style=style.value) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    CashFlowSankeyCard(tx,"RUB",false,emptyMap(),hidden.value) { label,ids -> opened=label to ids }
                }
            }
        }
        VipStyles.all.forEach { key ->
            compose.runOnIdle { style.value=key }
            compose.onNodeWithText("Денежные потоки").assertExists()
            compose.onNodeWithContentDescription("Диаграмма Sankey: денежные потоки, выберите также поток в легенде").assertExists()
            compose.onNodeWithText("Продукты").performScrollTo().performClick()
            compose.onNodeWithText("Выбрано: Продукты").performScrollTo().assertExists()
            compose.onNodeWithText("Открыть операции").performScrollTo().performClick()
            compose.runOnIdle { assertEquals("Sankey • Расходы: Продукты" to setOf(2L,3L),opened) }
        }
        compose.runOnIdle { hidden.value=true }
        compose.onNodeWithText("Суммы скрыты").assertExists()
        compose.onNodeWithContentDescription("Диаграмма Sankey: денежные потоки, выберите также поток в легенде").assertDoesNotExist()
        compose.onNodeWithText("Продукты").assertDoesNotExist()
        compose.onNodeWithText("Открыть операции").assertDoesNotExist()
    }
}
