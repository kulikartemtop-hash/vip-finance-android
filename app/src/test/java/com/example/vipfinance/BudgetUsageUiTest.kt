package com.example.vipfinance

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.vipfinance.ui.components.BudgetProgressIndicator
import com.example.vipfinance.ui.components.BudgetStatusBadge
import com.example.vipfinance.ui.theme.VIPFinanceTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BudgetUsageUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun accessibleProgressShowsOverflowAndRemovesUsageImmediatelyWhenHidden() {
        val amount = mutableStateOf(750.0)
        val hidden = mutableStateOf(false)
        val style = mutableStateOf(VipStyles.GOLD)
        val theme = mutableStateOf("dark")
        compose.setContent {
            VIPFinanceTheme(theme=theme.value, style=style.value) {
                val usage = budgetUsage(amount.value, 1000.0)
                Column {
                    BudgetStatusBadge(usage, hidden.value)
                    BudgetProgressIndicator(usage, hidden.value)
                }
            }
        }
        compose.onNodeWithText("Приближается к лимиту").assertExists()
        compose.onNodeWithContentDescription("Прогресс бюджета: 75%, Приближается к лимиту")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(.75f, 0f..1f)))
        VipStyles.all.forEach { key ->
            listOf("light","dark").forEach { mode ->
                compose.runOnIdle { style.value=key; theme.value=mode }
                compose.onNodeWithText("Приближается к лимиту").assertExists()
            }
        }
        compose.runOnIdle { amount.value=1250.0 }
        compose.onNodeWithText("Лимит превышен").assertExists()
        compose.onNodeWithContentDescription("Прогресс бюджета: 125%, Лимит превышен")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(1f, 0f..1f)))
        compose.runOnIdle { hidden.value=true }
        compose.onNodeWithText("Лимит превышен").assertDoesNotExist()
        compose.onNodeWithContentDescription("Прогресс бюджета: 125%, Лимит превышен").assertDoesNotExist()
        compose.onNodeWithContentDescription("Прогресс бюджета скрыт").assertExists()
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertCountEquals(0)
        compose.runOnIdle { hidden.value=false }
        compose.onNodeWithText("Лимит превышен").assertExists()
    }
}
